package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static goblinbob.mobends.lab.PlayerRuns.run;
import static goblinbob.mobends.lab.scenarios.Scripts.between;
import static org.junit.jupiter.api.Assertions.*;

class ItemPosesTest
{

    private static final List<String> AXE_MOVES = List.of("axe_chop", "axe_diagonal", "axe_sweep");

    private static Run using(Item item, int ticks, int from) throws Exception
    {
        return run(ticks, (tick, in) -> {
            in.mainHand = new ItemStack(item);
            if (between(tick, from, ticks))
            {
                in.usedItemHand = InteractionHand.MAIN_HAND;
                in.useItemRemaining = 72000 - (tick - from);
                in.ticksUsingItem = tick - from;
            }
        });
    }

    private static double armTurn(Run a, int frameA, Run b, int frameB, String bone)
    {
        return angleBetween(a.frames.get(frameA).bones.get(bone).r, b.frames.get(frameB).bones.get(bone).r);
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
        assertEquals(List.of("axe_chop", "axe_diagonal", "axe_sweep", "axe_chop"), moves);
    }

    @Test
    void aTridentStabsThenIsRaisedToBeThrown() throws Exception
    {
        Run held = run(80, (tick, in) -> in.mainHand = new ItemStack(Items.TRIDENT));
        Run stab = run(40, (tick, in) -> {
            in.mainHand = new ItemStack(Items.TRIDENT);
            if (tick == 10) in.attack = true;
        });
        Run thrown = using(Items.TRIDENT, 80, 40);
        assertTrue(stab.actionNodes.contains("stab"), "the stab didn't play: " + stab.actionNodes);
        double turned = armTurn(held, 15, stab, 15, "rightHeldItem");
        assertTrue(turned > 50, "the trident turned only " + turned + " degrees to point ahead");
        assertTrue(thrown.actionNodes.contains("trident_right"), "the throw didn't play: " + thrown.actionNodes);
        int last = held.frames.size() - 1;
        double raised = armTurn(held, last, thrown, last, "rightArm");
        assertTrue(raised > 120, "the arm is raised only " + raised + " degrees");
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

    private static float[] zombieRightArm(Scenario.InputScript script) throws Exception
    {
        Scenario scenario = new Scenario(EntityKind.ZOMBIE, "drowned", PlayerRuns.FPS, 60, script);
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.ZOMBIE)));
        float[] arm = null;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            arm = session.step().bones.get("rightArm").r;
        }
        return arm;
    }

    @Test
    void aDrownedRaisesItsTridentToThrowIt() throws Exception
    {
        float[] held = zombieRightArm((tick, in) -> in.mainHand = new ItemStack(Items.TRIDENT));
        float[] raised = zombieRightArm((tick, in) -> {
            in.mainHand = new ItemStack(Items.TRIDENT);
            if (tick >= 20)
            {
                in.useItemRemaining = 72000 - (tick - 20);
                in.ticksUsingItem = tick - 20;
            }
        });
        double angle = angleBetween(held, raised);
        assertTrue(angle > 45, "the arm is raised only " + angle + " degrees");
    }

    @Test
    void loadingACrossbowPullsTheStringBackOverTheChargeTime() throws Exception
    {
        Run run = using(Items.CROSSBOW, 60, 10);
        assertTrue(run.actionNodes.contains("crossbow_right"), "the loading pose didn't play: " + run.actionNodes);
        double pulled = armTurn(run, 14, run, 40, "leftArm");
        assertTrue(pulled > 20, "the pulling arm moved only " + pulled + " degrees");
    }
}
