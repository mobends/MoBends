package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static goblinbob.mobends.lab.PlayerRuns.run;
import static goblinbob.mobends.lab.scenarios.Scripts.between;
import static org.junit.jupiter.api.Assertions.*;

/** How the items a player uses and attacks with are held ({@code main}'s test of the same name, for the items 1.12.2 has). */
class ItemPosesTest
{

    private static final List<String> AXE_MOVES = Arrays.asList("axe_chop", "axe_diagonal", "axe_sweep");
    private static final int USE_FROM = 40, USE_TICKS = 100;

    /** A standing player using {@code item} from {@link #USE_FROM} on. */
    private static Run aiming(Item item, Scenario.InputScript and) throws Exception
    {
        return run(USE_TICKS, (tick, in) -> {
            in.mainHand = new ItemStack(item);
            if (tick >= USE_FROM)
            {
                in.itemUseCount = 72000 - (tick - USE_FROM);
                in.itemUseMaxCount = tick - USE_FROM;
            }
            and.fill(tick, in);
        });
    }

    private static float[] times(float[] a, float[] b)
    {
        return new float[] {
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2] };
    }

    /** How the last frame draws an arm, turned with the body it hangs from. */
    private static float[] drawnArm(Run run, String arm)
    {
        FramePose last = run.frames.get(run.frames.size() - 1);
        return times(last.bones.get("body").r, last.bones.get(arm).r);
    }

    private static float[] about(int axis, double degrees)
    {
        float[] q = {0, 0, 0, (float) Math.cos(Math.toRadians(degrees) / 2)};
        q[axis] = (float) Math.sin(Math.toRadians(degrees) / 2);
        return q;
    }

    /** How the last frame draws what a hand holds, turned with the body and the arm. */
    private static float[] drawnItem(Run run, String side)
    {
        FramePose last = run.frames.get(run.frames.size() - 1);
        return times(times(drawnArm(run, side + "Arm"), last.bones.get(side + "ForeArm").r), last.bones.get(side + "HeldItem").r);
    }

    private static List<String> combo(Run run, List<String> names)
    {
        List<String> moves = new ArrayList<>();
        for (String node : run.actionNodes)
        {
            if (names.contains(node) && (moves.isEmpty() || !moves.get(moves.size() - 1).equals(node))) moves.add(node);
        }
        return moves;
    }

    @Test
    void theAxeComboChopsThreeWaysInTurn() throws Exception
    {
        Run run = run(100, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_AXE);
            if (tick == 20 || tick == 35 || tick == 50 || tick == 65) in.attack = true;
        });
        List<String> moves = new ArrayList<>();
        for (String node : run.actionNodes)
        {
            if (AXE_MOVES.contains(node) && (moves.isEmpty() || !moves.get(moves.size() - 1).equals(node))) moves.add(node);
        }
        assertEquals(Arrays.asList("axe_chop", "axe_diagonal", "axe_sweep", "axe_chop"), moves);
    }

    @Test
    void aSprintJumpAfterASlashKeepsTheSwordHeldOut() throws Exception
    {
        Run run = run(60, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_SWORD);
            in.forwardSpeed = 0.28;
            in.sprinting = true;
            if (tick == 5) in.attack = true;
            if (tick == 25) in.jump = true;
        });
        List<String> inAir = run.actionNodes.subList(28, 34);
        assertTrue(inAir.stream().allMatch("stance_sprint"::equals), "the stance dropped in the jump: " + run.actionNodes);
    }

    @Test
    void miningWithAnAxeSwingsItAsATool() throws Exception
    {
        Run run = run(120, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_AXE);
            in.attack = between(tick, 20, 60) || tick == 90;
        });
        assertEquals("axe_chop", run.actionNodes.get(21), "the first swing could be an attack");
        for (int f = 26; f < 88; f++) assertEquals("tool", run.actionNodes.get(f), "mining, frame " + f);
        assertEquals("axe_chop", run.actionNodes.get(92), "the attack after mining");
    }

    @Test
    void miningWithFatigueSwingsAsATool() throws Exception
    {
        Run run = run(80, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_AXE);
            in.swingDuration = 12;
            in.attack = between(tick, 20, 70);
        });
        for (int f = 29; f < 70; f++) assertEquals("tool", run.actionNodes.get(f), "frame " + f);
    }

    @Test
    void onlyTheBowInUseCountsAsDrawingIt() throws Exception
    {
        for (EnumHand used : EnumHand.values())
        {
            Scenario scenario = new Scenario(EntityKind.PLAYER, "drawing", PlayerRuns.FPS, 20, (tick, in) -> {
                in.mainHand = new ItemStack(Items.BOW);
                in.offHand = new ItemStack(Items.SHIELD);
                in.activeHand = used;
                in.itemUseCount = 72000 - tick;
                in.itemUseMaxCount = tick;
            });
            KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)));
            for (int f = 0; f < scenario.frameCount(); f++) session.step();
            assertEquals(used == EnumHand.MAIN_HAND, session.data.isDrawingBow(), "using the " + used);
        }
    }

    @Test
    void aShieldInTheOffHandStaysClearOfTheHeadWhileDrawing() throws Exception
    {
        for (boolean left : new boolean[] {false, true})
        {
            Run standing = aiming(Items.BOW, (tick, in) -> {
                in.leftHanded = left;
                in.offHand = new ItemStack(Items.SHIELD);
            });
            // vanilla's off arm points ahead, turned 0.5 radians towards the bow, and holds the shield straight
            float[] vanilla = times(about(1, Math.toDegrees(left ? -0.5 : 0.5)), about(0, -90));
            double off = angleBetween(vanilla, drawnItem(standing, left ? "right" : "left"));
            assertTrue(off < 5, "the shield is " + off + " degrees off vanilla's, left-handed: " + left);
        }
    }

    /** The other hand's item used to say how the one in use is: a potion was raised as the shield. */
    @Test
    void aPotionIsDrunkTheSameWithAShieldInTheOtherHand() throws Exception
    {
        Run alone = aiming(Items.POTIONITEM, (tick, in) -> {});
        Run withShield = aiming(Items.POTIONITEM, (tick, in) -> in.offHand = new ItemStack(Items.SHIELD));
        assertEquals(alone.actionNodes, withShield.actionNodes);
        double off = angleBetween(drawnArm(alone, "rightArm"), drawnArm(withShield, "rightArm"));
        assertTrue(off < 0.5, "the drinking arm is " + off + " degrees off");
        Run held = run(USE_TICKS, (tick, in) -> in.mainHand = new ItemStack(Items.POTIONITEM));
        double raised = angleBetween(drawnArm(held, "rightArm"), drawnArm(alone, "rightArm"));
        assertTrue(raised > 20, "the arm is raised only " + raised + " degrees");
    }

    @Test
    void glidingDropsTheSwordsStance() throws Exception
    {
        Run run = run(50, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_SWORD);
            in.forwardSpeed = 0.28;
            in.sprinting = true;
            in.attack = tick == 5;
            in.jump = tick == 20;
            if (tick < 24) return;
            in.elytraTicks = tick - 23;
            in.noGravity = true;
        });
        assertEquals("stance_sprint", run.actionNodes.get(22));
        assertEquals("sword_idle", run.actionNodes.get(34), run.actionNodes.toString());
    }

    @Test
    void sprintingIntoWaterDropsTheSwordsStance() throws Exception
    {
        Run run = run(40, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_SWORD);
            in.forwardSpeed = 0.28;
            in.sprinting = true;
            in.attack = tick == 5;
            if (tick < 20) return;
            in.inWater = true;
            in.noGravity = true;
            in.verticalSpeed = tick < 25 ? 0.3 : 0;
        });
        assertEquals("stance_sprint", run.actionNodes.get(18));
        assertEquals("sword_idle", run.actionNodes.get(28), run.actionNodes.toString());
    }
}
