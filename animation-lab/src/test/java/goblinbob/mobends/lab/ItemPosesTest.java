package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static goblinbob.mobends.lab.PlayerRuns.run;
import static goblinbob.mobends.lab.scenarios.Scripts.between;
import static org.junit.jupiter.api.Assertions.*;

/** How the items a player uses and attacks with are held ({@code main}'s test of the same name, for the items 1.8.9 has). */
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

    @Test
    void theAxeComboChopsThreeWaysInTurn() throws Exception
    {
        Run run = run(100, (tick, in) -> {
            in.mainHand = new ItemStack(Items.iron_axe);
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
            in.mainHand = new ItemStack(Items.iron_sword);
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
            in.mainHand = new ItemStack(Items.iron_axe);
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
            in.mainHand = new ItemStack(Items.iron_axe);
            in.swingDuration = 12;
            in.attack = between(tick, 20, 70);
        });
        for (int f = 29; f < 70; f++) assertEquals("tool", run.actionNodes.get(f), "frame " + f);
    }

    @Test
    void sprintingIntoWaterDropsTheSwordsStance() throws Exception
    {
        Run run = run(40, (tick, in) -> {
            in.mainHand = new ItemStack(Items.iron_sword);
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

    @Test
    void aPotionIsRaisedAsFoodAndAnItemWithNoPoseIsnt() throws Exception
    {
        Run held = run(USE_TICKS, (tick, in) -> in.mainHand = new ItemStack(Items.potionitem));
        double drinking = angleBetween(drawnArm(held, "rightArm"), drawnArm(aiming(Items.potionitem, (tick, in) -> {}), "rightArm"));
        assertTrue(drinking > 20, "the arm is raised only " + drinking + " degrees");
        // A mod's wand, used in no way vanilla has.
        double wand = angleBetween(drawnArm(held, "rightArm"), drawnArm(aiming(new Item("wand"), (tick, in) -> {}), "rightArm"));
        assertTrue(wand < 1, "the arm is raised " + wand + " degrees");
    }

    @Test
    void aSwordInUseIsRaisedToBlock() throws Exception
    {
        // The pose 1.12.2 has for the shield (1.8.9 blocks with the sword).
        Run held = run(USE_TICKS, (tick, in) -> in.mainHand = new ItemStack(Items.iron_sword));
        double raised = angleBetween(drawnArm(held, "rightArm"), drawnArm(aiming(Items.iron_sword, (tick, in) -> {}), "rightArm"));
        assertTrue(raised > 20, "the arm is raised only " + raised + " degrees");
    }
}
