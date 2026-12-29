package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.MoBends;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.kumo.InstalledMods;
import goblinbob.mobends.core.kumo.MinecraftVersion;
import goblinbob.mobends.core.kumo.state.template.AnimatorTemplate;
import goblinbob.mobends.core.types.ExtensionDefinition;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.scenarios.Scripts;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.LabBootstrap;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import goblinbob.mobends.standard.compat.pal.PalOperations;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PalAnimationTest
{
    @BeforeEach
    void withPal()
    {
        LabBootstrap.ensure();
        MinecraftVersion.set("26.3");
        InstalledMods.set(id -> PalOperations.MOD_ID.equals(id) ? "1.0" : null);
    }

    @AfterEach
    void restoreLab()
    {
        MinecraftVersion.set(MoBends.MINECRAFT);
        InstalledMods.set(id -> null);
    }

    private ExtensionDefinition extension() throws Exception
    {
        try (Reader reader = new InputStreamReader(getClass().getResourceAsStream(
                "/assets/mobends_pal/bends/extensions/player.json"), StandardCharsets.UTF_8))
        {
            return ExtensionDefinition.parse(JsonParser.parseReader(reader));
        }
    }

    @Test
    void onlyLoadsWithPalOnSupportedVersions() throws Exception
    {
        assertTrue(extension().applies());
        assertEquals("mobends:player", extension().type);
        MinecraftVersion.set("1.21.1");
        assertFalse(extension().applies());
        MinecraftVersion.set("26.3");
        InstalledMods.set(id -> null);
        assertFalse(extension().applies());
    }

    @Test
    void controlledBonesFadeIndependentlyOverTheWalk() throws Exception
    {
        String[] parts = {"right_arm", "left_arm", "head", "torso", "right_leg", "left_leg"};
        String[][] bones = {{"rightArm", "rightForeArm"}, {"leftArm", "leftForeArm"}, {"head"}, {"body"},
                {"rightLeg", "rightForeLeg"}, {"leftLeg", "leftForeLeg"}};
        // One frame per tick. Overlap neighbouring parts so one can fade out while another stays active.
        Scenario walk = new Scenario(EntityKind.PLAYER, "pal_walk", 20, 50, (tick, in) -> Scripts.walk(in, Scripts.WALK_SPEED));
        AnimatorTemplate player = KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER));
        List<FramePose> own = new KumoSession(walk, player).run().frames;
        KumoSession session = new KumoSession(walk, player, Collections.singletonList(KumoSession.loadAnimator(extension().animator)));
        Player entity = (Player) session.scripted.entity;
        DefinedEntityData<?> data = (DefinedEntityData<?>) session.data;
        // A distinctive vanilla offset on every bone makes any unintended takeover visible.
        data.setVanillaPose((bone, rotation, offset, scale) -> {
            rotation.setIdentity();
            offset.set(0, 3, 0);
            return true;
        });
        float[] rest = {0, 0, 0, 1};
        entity.activePalBones.add("cape");
        for (int frame = 0; frame < walk.frameCount(); frame++)
        {
            for (int i = 0; i < parts.length; i++)
            {
                if (frame == 8 + 5 * i) entity.activePalBones.add(parts[i]);
                if (frame == 16 + 5 * i) entity.activePalBones.remove(parts[i]);
            }
            FramePose pose = session.step();
            assertFalse(session.animator.wantsVanilla());
            assertEquals(0F, data.getEntityFrameVanilla());
            for (int i = 0; i < parts.length; i++)
            {
                int elapsed = frame - (8 + 5 * i);
                float weight = elapsed < 0 || elapsed > 8 ? 0F : elapsed == 0 || elapsed == 8 ? 0.5F : 1F;
                for (String bone : bones[i])
                {
                    String where = bone + " on frame " + frame;
                    float[] walking = own.get(frame).bones.get(bone).rt;
                    float[] target = pose.bones.get(bone).rt;
                    // Rotation targets expose the layer fade before the renderer smooths the result.
                    assertEquals(weight * angleBetween(walking, rest), angleBetween(walking, target), 0.1, where);
                    if (weight == 1F) assertEquals(3F, pose.bones.get(bone).o[1], 1e-4F, where);
                    if (elapsed < 0) assertEquals(own.get(frame).bones.get(bone).o[1], pose.bones.get(bone).o[1], 1e-4F, where);
                }
            }
        }
    }
}
