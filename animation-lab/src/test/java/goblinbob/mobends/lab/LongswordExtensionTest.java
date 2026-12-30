package goblinbob.mobends.lab;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import goblinbob.mobends.core.animation.keyframe.KeyframeAnimation;
import goblinbob.mobends.core.kumo.KumoSerializer;
import goblinbob.mobends.core.kumo.state.template.AnimatorTemplate;
import goblinbob.mobends.core.types.ExtensionDefinition;
import goblinbob.mobends.lab.PlayerRuns.Run;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.LabBootstrap;
import goblinbob.mobends.lab.sim.Scenario;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static org.junit.jupiter.api.Assertions.*;

/** The longsword example pack (misc/examples/longsword-extension) on the player's own animator. */
class LongswordExtensionTest
{

    private static final Path PACK = LabPaths.root().resolve("../misc/examples/longsword-extension/assets/mobends_longsword/bends");
    private static final float[] STRAIGHT = {0, 0, 0, 1};
    private static final List<String> LEGS = List.of("leftLeg", "leftForeLeg", "rightLeg", "rightForeLeg");

    @BeforeAll
    static void registerClips() throws Exception
    {
        for (String clip : List.of("longsword_swing", "longsword_swing_moving"))
        {
            String json = Files.readString(PACK.resolve("animations/" + clip + ".json"));
            KumoSession.registerClip("mobends_longsword:bends/animations/" + clip + ".json", new Gson().fromJson(json, KeyframeAnimation.class));
        }
    }

    @AfterAll
    static void clearClips()
    {
        KumoSession.clearRegisteredClips();
    }

    /** Runs a player with the pack on. The run's nodes are the pack's layer's, the last one. */
    private static Run longsword(int ticks, Scenario.InputScript script) throws Exception
    {
        LabBootstrap.ensure();
        AnimatorTemplate extension;
        try (Reader reader = Files.newBufferedReader(PACK.resolve("animators/longsword.json")))
        {
            extension = KumoSerializer.INSTANCE.gson.fromJson(reader, AnimatorTemplate.class);
        }
        Scenario scenario = new Scenario(EntityKind.PLAYER, "issue", PlayerRuns.FPS, ticks, script);
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)), List.of(extension));
        assertEquals(Map.of(), session.animator.getSkippedExtensions());
        Run run = new Run();
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            run.frames.add(session.step());
            List<String> nodes = session.animator.getCurrentNodes();
            run.actionNodes.add(nodes.get(nodes.size() - 1));
        }
        return run;
    }

    /** Attacks with {@code item} on each of {@code attacks}, moving ahead at {@code speed}. */
    private static Scenario.InputScript attacking(Item item, double speed, Integer... attacks)
    {
        return (tick, in) -> {
            in.mainHand = new ItemStack(item);
            in.forwardSpeed = speed;
            in.attack = List.of(attacks).contains(tick);
        };
    }

    private static double turn(Run run, int frame, String bone)
    {
        return angleBetween(run.frames.get(frame).bones.get(bone).r, STRAIGHT);
    }

    @Test
    void theExtensionTargetsThePlayer() throws Exception
    {
        ExtensionDefinition extension = ExtensionDefinition.parse(JsonParser.parseString(Files.readString(PACK.resolve("extensions/longsword.json"))));
        assertEquals("mobends:player", extension.type);
        assertEquals("mobends_longsword:bends/animators/longsword.json", extension.animator);
    }

    @Test
    void anAttackSwingsThenStaysOnGuardForAWhile() throws Exception
    {
        Run run = longsword(110, attacking(Items.DIAMOND_SWORD, 0, 20));
        assertEquals("through", run.actionNodes.get(15));
        assertEquals("swing", run.actionNodes.get(25));
        assertEquals("guard", run.actionNodes.get(40));
        assertEquals("through", run.actionNodes.get(100));
    }

    @Test
    void anAttackDuringASwingStartsItOver() throws Exception
    {
        Run once = longsword(50, attacking(Items.DIAMOND_SWORD, 0, 20));
        Run twice = longsword(50, attacking(Items.DIAMOND_SWORD, 0, 20, 27));
        assertEquals("guard", once.actionNodes.get(35));
        assertEquals("swing", twice.actionNodes.get(35));
    }

    @Test
    void otherSwordsAreLeftAlone() throws Exception
    {
        Scenario.InputScript script = attacking(Items.IRON_SWORD, 0, 20, 32, 44, 56, 68);
        Run with = longsword(100, script), without = PlayerRuns.run(100, script);
        for (String bone : with.frames.get(0).bones.keySet())
        {
            assertEquals(0, with.worstAngle(without, bone), 0.1, bone + " moved");
        }
    }

    @Test
    void theFifthHitsSpinStaysUnderneath() throws Exception
    {
        Integer[] hits = {20, 32, 44, 56, 68};
        for (double speed : new double[]{0, 0.2})
        {
            Run iron = PlayerRuns.run(90, attacking(Items.IRON_SWORD, speed, hits));
            Run diamond = longsword(90, attacking(Items.DIAMOND_SWORD, speed, hits));
            double spun = 0, turned = 0;
            for (int f = 66; f < 90; f++)
            {
                spun = Math.max(spun, turn(iron, f, "root"));
                turned = Math.max(turned, turn(diamond, f, "root"));
            }
            assertTrue(spun > 90, "the iron sword's fifth hit turned only " + spun + " degrees at speed " + speed);
            assertTrue(turned < 60, "the longsword turned " + turned + " degrees at speed " + speed);
        }
    }

    @Test
    void theLegsKeepWalkingThroughASwing() throws Exception
    {
        Run iron = PlayerRuns.run(60, attacking(Items.IRON_SWORD, 0.2, 20));
        Run diamond = longsword(60, attacking(Items.DIAMOND_SWORD, 0.2, 20));
        assertTrue(diamond.actionNodes.contains("swing"));
        assertFalse(diamond.actionNodes.contains("guard"), "on guard while walking");
        for (String bone : LEGS)
        {
            assertEquals(0, diamond.worstAngle(iron, bone), 0.1, bone + " moved");
        }
    }

    @Test
    void raisingAShieldLetsGoOfTheGrip() throws Exception
    {
        Run shield = PlayerRuns.run(60, blocking(Items.IRON_SWORD)), longsword = longsword(60, blocking(Items.DIAMOND_SWORD));
        double off = angleBetween(shield.frames.get(59).bones.get("leftArm").r, longsword.frames.get(59).bones.get("leftArm").r);
        assertTrue(off < 1, "the shield arm is " + off + " degrees off");
    }

    /** Attacks, then raises a shield while the sword would still be on guard. */
    private static Scenario.InputScript blocking(Item sword)
    {
        return (tick, in) -> {
            in.mainHand = new ItemStack(sword);
            in.offHand = new ItemStack(Items.SHIELD);
            in.attack = tick == 10;
            if (tick >= 25)
            {
                in.usedItemHand = InteractionHand.OFF_HAND;
                in.useItemRemaining = 72000 - (tick - 25);
                in.ticksUsingItem = tick - 25;
            }
        };
    }

}
