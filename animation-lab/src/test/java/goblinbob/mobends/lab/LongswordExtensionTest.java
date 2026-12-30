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
import goblinbob.mobends.lab.trace.FramePose;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
        try (DirectoryStream<Path> clips = Files.newDirectoryStream(PACK.resolve("animations")))
        {
            for (Path clip : clips)
            {
                KumoSession.registerClip("mobends_longsword:bends/animations/" + clip.getFileName(), new Gson().fromJson(Files.readString(clip), KeyframeAnimation.class));
            }
        }
    }

    @AfterAll
    static void clearClips()
    {
        KumoSession.clearRegisteredClips();
    }

    private static AnimatorTemplate extension() throws Exception
    {
        LabBootstrap.ensure();
        try (Reader reader = Files.newBufferedReader(PACK.resolve("animators/longsword.json")))
        {
            return KumoSerializer.INSTANCE.gson.fromJson(reader, AnimatorTemplate.class);
        }
    }

    /** Runs a player with the pack on. The run's nodes are those of the pack's layer of swings, the one before its last. */
    private static Run longsword(int ticks, Scenario.InputScript script) throws Exception
    {
        AnimatorTemplate extension = extension();
        Scenario scenario = new Scenario(EntityKind.PLAYER, "issue", PlayerRuns.FPS, ticks, script);
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)), List.of(extension));
        assertEquals(Map.of(), session.animator.getSkippedExtensions());
        Run run = new Run();
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            run.frames.add(session.step());
            List<String> nodes = session.animator.getCurrentNodes();
            run.actionNodes.add(nodes.get(nodes.size() - 2));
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

    /** The nodes the run went through, each once per visit. */
    private static List<String> visited(Run run)
    {
        List<String> visited = new ArrayList<>();
        for (String node : run.actionNodes)
        {
            if (visited.isEmpty() || !visited.get(visited.size() - 1).equals(node)) visited.add(node);
        }
        return visited;
    }

    @Test
    void attacksGoThroughTheComboAndStartItOver() throws Exception
    {
        Run run = longsword(160, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48, 68));
        assertEquals(List.of("through", "swing_1", "guard_swing_1", "swing_2", "guard_swing_2", "lunge", "guard_lunge",
                "swing_1", "guard_swing_1", "through"), visited(run));
    }

    @Test
    void quickAttacksCutTheSwingsShort() throws Exception
    {
        Run run = longsword(50, attacking(Items.DIAMOND_SWORD, 0, 20, 27, 34));
        assertEquals(List.of("through", "swing_1", "swing_2", "lunge", "guard_lunge"), visited(run));
    }

    @Test
    void theComboStartsOverOnceOffGuard() throws Exception
    {
        Run run = longsword(120, attacking(Items.DIAMOND_SWORD, 0, 20, 100));
        assertEquals(List.of("through", "swing_1", "guard_swing_1", "through", "swing_1", "guard_swing_1"), visited(run));
    }

    @Test
    void theLungeStepsAhead() throws Exception
    {
        Run run = longsword(70, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48));
        float ahead = 0;
        for (FramePose frame : run.frames)
        {
            ahead = Math.max(ahead, frame.vectors.get("root").v[2]);
        }
        assertTrue(ahead > 5, "the lunge went only " + ahead + " ahead");
        assertEquals(0, run.frames.get(69).vectors.get("root").v[2], 0.1, "still ahead after the lunge");
    }

    /** Standing with the longsword from tick 0, turning slowly, attacking on each of {@code attacks}. */
    private static PlantedFeetRig swinging(int ticks, int measureFrom, float turn, boolean leftHanded, Integer... attacks) throws Exception
    {
        PlantedFeetRig player = PlayerStepTurnTest.player(extension());
        player.measureFrom = measureFrom;
        player.run(ticks, tick -> {
            player.inputs.mainHand = new ItemStack(Items.DIAMOND_SWORD);
            player.inputs.leftHanded = leftHanded;
            player.inputs.bodyYaw = turn * tick;
            player.inputs.attack = List.of(attacks).contains(tick);
        });
        assertEquals(Map.of(), player.animator.getSkippedExtensions());
        return player;
    }

    /** Into the stance with the first swing, out of it once off guard: the feet step, and don't slide. */
    @Test
    void theFeetStepIntoTheStanceAndOutOfIt() throws Exception
    {
        for (boolean leftHanded : new boolean[]{false, true})
        {
            PlantedFeetRig guard = swinging(150, 60, 0, leftHanded, 100, 113);
            assertEquals(2, guard.steps, "steps into the stance");
            assertTrue(guard.feetApart() > 8, "the feet are only " + guard.feetApart() + " apart on guard");
            PlantedFeetRig after = swinging(220, 60, 0, leftHanded, 100, 113);
            assertEquals(4, after.steps, "steps into the stance and out of it");
            assertTrue(after.feetApart() < 5, "the feet are " + after.feetApart() + " apart off guard");
            assertTrue(after.maxSlide < 0.02, "a planted foot slid " + after.maxSlide + " blocks");
            assertTrue(after.maxFootJump < 1.5, "a foot jumped " + after.maxFootJump + " units in a frame");
        }
    }

    @Test
    void theFeetStayPlantedAsThePlayerTurns() throws Exception
    {
        PlantedFeetRig player = swinging(220, 60, 1, false, 100, 113);
        assertTrue(player.maxSlide < 0.02, "a planted foot slid " + player.maxSlide + " blocks");
    }

    /** The lunge's own step ends in the stance, where the feet are planted from: they stay there. */
    @Test
    void theFeetStayWhereTheLungeEnds() throws Exception
    {
        for (boolean leftHanded : new boolean[]{false, true})
        {
            PlantedFeetRig player = swinging(190, 100 + 26 + 16, 0, leftHanded, 100, 113, 126);
            assertEquals(0, player.steps, "steps after the lunge");
            assertTrue(player.maxSlide < 0.02, "a planted foot slid " + player.maxSlide + " blocks");
            assertTrue(player.maxFootJump < 0.5, "a foot jumped " + player.maxFootJump + " units in a frame");
        }
    }

    /** Only the torso turns with the swings: a turn of the hips would drag the feet. */
    @Test
    void theHipsStayStraight() throws Exception
    {
        Run run = longsword(150, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48));
        for (int f = 0; f < run.frames.size(); f++)
        {
            assertEquals(0, turn(run, f, "root"), 1, "the hips turned on frame " + f);
        }
    }

    @Test
    void theShouldersStayInPlace() throws Exception
    {
        Run run = longsword(110, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48));
        for (int f = 0; f < run.frames.size(); f++)
        {
            for (String arm : List.of("leftArm", "rightArm"))
            {
                for (float offset : run.frames.get(f).bones.get(arm).o)
                {
                    assertEquals(0, offset, 0.1, arm + " is off the shoulder on frame " + f);
                }
            }
        }
    }

    /**
     * An arm reaching across the chest turns inward about its own length, by a right angle or so. Turned
     * outward instead, it holds the grip as well but comes back to rest the wrong way round, elbow first.
     */
    @Test
    void theArmsTurnTheWayShouldersDo() throws Exception
    {
        for (Integer[] hits : new Integer[][]{{20}, {20, 34}, {20, 34, 48}})
        {
            for (boolean leftHanded : new boolean[]{false, true})
            {
                Scenario.InputScript script = attacking(Items.DIAMOND_SWORD, 0, hits);
                Run run = longsword(140, (tick, in) -> {
                    script.fill(tick, in);
                    in.leftHanded = leftHanded;
                });
                for (int f = 0; f < run.frames.size(); f++)
                {
                    for (String arm : List.of("leftArm", "rightArm"))
                    {
                        float[] r = run.frames.get(f).bones.get(arm).r;
                        double inward = Math.IEEEremainder(2 * Math.toDegrees(Math.atan2(r[1], r[3])), 360) * (arm.equals("leftArm") ? 1 : -1);
                        assertTrue(inward > -20 && inward < 100, arm + " is turned " + inward + " degrees inward on frame " + f + " after " + hits.length + " attacks");
                    }
                }
            }
        }
    }

    /** The body turns left with the stab, and back from there without swinging past the middle. */
    @Test
    void theBodyDoesNotSwayAfterTheLunge() throws Exception
    {
        Run run = longsword(140, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48));
        double furthest = 0, last = 0;
        for (int f = 48 + 7; f < run.frames.size(); f++)
        {
            float[] root = run.frames.get(f).bones.get("root").r, body = run.frames.get(f).bones.get("body").r;
            // The root's yaw is the other way round from the parts'.
            double left = 2 * Math.toDegrees(Math.atan2(root[1], root[3]) - Math.atan2(body[1], body[3]));
            furthest = Math.max(furthest, left);
            if (f > 48 + 9) assertTrue(left < last + 1, "the body turned back to the left on frame " + f);
            assertTrue(left > -3, "the body swung " + -left + " degrees to the right on frame " + f);
            last = left;
        }
        assertTrue(furthest > 20, "the stab turned the body only " + furthest + " degrees");
    }

    /** The root turns the entity, the head the model, upside down: straight ahead, they turn by the same angle. */
    @Test
    void theHeadLooksAheadThroughTheCombo() throws Exception
    {
        Run run = longsword(150, attacking(Items.DIAMOND_SWORD, 0, 20, 34, 48));
        for (int f = 0; f < run.frames.size(); f++)
        {
            double off = angleBetween(run.frames.get(f).bones.get("root").r, run.frames.get(f).bones.get("head").r);
            assertTrue(off < 20, "the head is " + off + " degrees off on frame " + f);
        }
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
    void theLegsKeepWalkingThroughTheCombo() throws Exception
    {
        Integer[] hits = {20, 34, 48};
        Run iron = PlayerRuns.run(80, attacking(Items.IRON_SWORD, 0.2, hits));
        Run diamond = longsword(80, attacking(Items.DIAMOND_SWORD, 0.2, hits));
        assertEquals(List.of("through", "swing_1", "swing_2", "lunge", "through"), visited(diamond));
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
