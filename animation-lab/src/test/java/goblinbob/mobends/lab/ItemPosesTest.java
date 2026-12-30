package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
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

    private static final int USE_FROM = 40, USE_TICKS = 100;

    /** A standing player using {@code item}, or holding it loaded if it's a crossbow, from {@link #USE_FROM} on. */
    private static Run aiming(Item item, Scenario.InputScript and) throws Exception
    {
        return run(USE_TICKS, (tick, in) -> {
            in.mainHand = new ItemStack(item);
            if (item == Items.CROSSBOW)
            {
                in.mainHand.charged = tick >= USE_FROM;
            }
            else if (tick >= USE_FROM)
            {
                in.useItemRemaining = 72000 - (tick - USE_FROM);
                in.ticksUsingItem = tick - USE_FROM;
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

    private static List<String> combo(Run run, List<String> names)
    {
        List<String> moves = new ArrayList<>();
        for (String node : run.actionNodes)
        {
            if (names.contains(node) && (moves.isEmpty() || !moves.get(moves.size() - 1).equals(node))) moves.add(node);
        }
        return moves;
    }

    private static ItemStack loadedCrossbow()
    {
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.charged = true;
        return crossbow;
    }

    @Test
    void aShieldOrABowInTheOtherHandDoesNotChangeHowAnItemIsUsed() throws Exception
    {
        Item[] items = {Items.TRIDENT, Items.CROSSBOW, Items.SPYGLASS, Items.GOAT_HORN, Items.BRUSH};
        String[] nodes = {"trident_right", "crossbow_right", "spyglass_right", "horn_right", "brush_right"};
        for (Item other : new Item[] {Items.SHIELD, Items.BOW})
        {
            for (int i = 0; i < items.length; i++)
            {
                Item item = items[i];
                Run run = run(40, (tick, in) -> {
                    in.mainHand = new ItemStack(item);
                    in.offHand = new ItemStack(other);
                    if (tick < 10) return;
                    in.useItemRemaining = 72000 - (tick - 10);
                    in.ticksUsingItem = tick - 10;
                });
                assertEquals(nodes[i], run.actionNodes.get(30), item + " with " + other + " in the other hand");
            }
        }
    }

    @Test
    void miningWithAnAxeOrATridentSwingsItAsATool() throws Exception
    {
        for (Item item : new Item[] {Items.IRON_AXE, Items.TRIDENT})
        {
            Run run = run(120, (tick, in) -> {
                in.mainHand = new ItemStack(item);
                in.attack = between(tick, 20, 60) || tick == 90;
            });
            String attack = item == Items.IRON_AXE ? "axe_chop" : "stab";
            assertEquals(attack, run.actionNodes.get(21), "the first swing could be an attack");
            for (int f = 26; f < 88; f++) assertEquals("tool", run.actionNodes.get(f), "mining with " + item + ", frame " + f);
            assertEquals(attack, run.actionNodes.get(92), "the attack after mining with " + item);
        }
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

    /** On 26.x a spear can stab again two ticks before its last stab's swing ends. */
    @Test
    void aStabThatFollowsOneStillGoingIsNotMining() throws Exception
    {
        for (int apart : new int[] {13, 14, 15, 16})
        {
            Run run = run(100, (tick, in) -> {
                in.mainHand = new ItemStack(Items.TRIDENT);
                in.swingDuration = 15;
                in.attack = tick >= 20 && tick < 20 + 4 * apart && (tick - 20) % apart == 0;
            });
            assertFalse(run.actionNodes.contains("tool"), "stabs " + apart + " ticks apart: " + run.actionNodes);
            assertEquals("stab", run.actionNodes.get(22 + 3 * apart), "the last of the stabs " + apart + " ticks apart");
        }
    }

    @Test
    void anItemUsedInTheOffHandIsHeldUpByIt() throws Exception
    {
        for (boolean left : new boolean[] {false, true})
        {
            Run run = aiming(Items.BOW, (tick, in) -> {
                in.leftHanded = left;
                in.offHand = new ItemStack(Items.SPYGLASS);
                in.usedItemHand = InteractionHand.OFF_HAND;
            });
            assertEquals(left ? "spyglass_right" : "spyglass_left", run.actionNodes.get(USE_TICKS - 1));
        }
    }

    @Test
    void onlyTheBowInUseCountsAsDrawingIt() throws Exception
    {
        for (InteractionHand used : InteractionHand.values())
        {
            Scenario scenario = new Scenario(EntityKind.PLAYER, "drawing", PlayerRuns.FPS, 20, (tick, in) -> {
                in.mainHand = new ItemStack(Items.BOW);
                in.offHand = new ItemStack(Items.SHIELD);
                in.usedItemHand = used;
                in.useItemRemaining = 72000 - tick;
                in.ticksUsingItem = tick;
            });
            KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)));
            for (int f = 0; f < scenario.frameCount(); f++) session.step();
            assertEquals(used == InteractionHand.MAIN_HAND, session.data.isDrawingBow(), "using the " + used);
        }
    }

    @Test
    void aLoadedCrossbowInTheOtherHandLeavesTheCombosAlone() throws Exception
    {
        for (boolean left : new boolean[] {false, true})
        for (Item item : new Item[] {Items.IRON_SWORD, Items.IRON_AXE})
        {
            String aimed = left ? "crossbow_aim_right" : "crossbow_aim_left";
            Scenario.InputScript attacks = (tick, in) -> {
                in.leftHanded = left;
                in.mainHand = new ItemStack(item);
                in.attack = tick == 30 || tick == 45 || tick == 60;
            };
            List<String> names = item == Items.IRON_AXE ? AXE_MOVES : List.of("slash_up", "slash_down", "slash_inward", "slash_outward");
            Run with = run(120, (tick, in) -> {
                attacks.fill(tick, in);
                in.offHand = loadedCrossbow();
            });
            assertEquals(names.subList(0, 3), combo(with, names), item + " with a loaded crossbow in the other hand");
            assertEquals(aimed, with.actionNodes.get(25), "before the attacks");
            assertEquals(aimed, with.actionNodes.get(119), "after the combo");
        }
    }

    @Test
    void aLoadedCrossbowIsAimedByTheMainHandFirst() throws Exception
    {
        for (boolean left : new boolean[] {false, true})
        {
            Run run = run(30, (tick, in) -> {
                in.leftHanded = left;
                in.mainHand = loadedCrossbow();
                in.offHand = loadedCrossbow();
            });
            assertEquals(left ? "crossbow_aim_left" : "crossbow_aim_right", run.actionNodes.get(29));
        }
    }

    @Test
    void aRowingPlayerKeepsALoadedCrossbowDown() throws Exception
    {
        Run run = run(30, (tick, in) -> {
            in.mainHand = loadedCrossbow();
            in.riding = in.rowing = in.paddling = true;
            in.ridingLiving = false;
        });
        assertEquals("idle", run.actionNodes.get(29));
    }

    @Test
    void aimingFollowsTheHeadAfterTurningOnTheSpot() throws Exception
    {
        for (Item item : new Item[] {Items.TRIDENT, Items.CROSSBOW, Items.SPYGLASS, Items.GOAT_HORN, Items.BRUSH})
        {
            // Turned by 30 degrees while aiming: less than it takes the planted feet to step after it.
            Run turned = aiming(item, (tick, in) -> in.bodyYaw = tick >= 70 ? 30 : 0);
            FramePose last = turned.frames.get(turned.frames.size() - 1);
            FramePose before = turned.frames.get(65);
            double root = angleBetween(before.bones.get("root").r, last.bones.get("root").r);
            assertTrue(root < 1, "the body stays " + root + " degrees behind, aiming " + item);
        }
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

    @Test
    void aShieldInTheOffHandStaysClearOfTheHeadWhileDrawing() throws Exception
    {
        for (boolean left : new boolean[] {false, true})
        {
            String offSide = left ? "right" : "left";
            Run standing = aiming(Items.BOW, (tick, in) -> {
                in.leftHanded = left;
                in.offHand = new ItemStack(Items.SHIELD);
            });
            // vanilla's off arm points ahead, turned 0.5 radians towards the bow, and holds the shield straight
            float[] vanilla = times(about(1, Math.toDegrees(left ? -0.5 : 0.5)), about(0, -90));
            double off = angleBetween(vanilla, drawnItem(standing, offSide));
            assertTrue(off < 5, "standing, the shield is " + off + " degrees off vanilla's, left-handed: " + left);

            for (Item item : new Item[] {Items.BOW, Items.CROSSBOW})
            {
                Run crawling = aiming(Items.BOW, (tick, in) -> {
                    in.leftHanded = left;
                    in.mainHand = new ItemStack(item);
                    in.offHand = new ItemStack(Items.SHIELD);
                    in.crawling = true;
                });
                // lying down, it's held as a lowered arm holds it standing: on its side, along the flank
                off = angleBetween(about(0, -100), drawnItem(crawling, offSide));
                assertTrue(off < 5, "crawling with " + item + ", the shield is " + off + " degrees off the flank, left-handed: " + left);
            }
        }
    }

    @Test
    void sneakingKeepsTheAim() throws Exception
    {
        for (Item item : new Item[] {Items.TRIDENT, Items.CROSSBOW, Items.SPYGLASS, Items.GOAT_HORN, Items.BRUSH})
        {
            for (float pitch : new float[] {-30, 0, 30})
            {
                Run standing = aiming(item, (tick, in) -> in.headPitch = pitch);
                Run sneaking = aiming(item, (tick, in) -> {
                    in.headPitch = pitch;
                    in.sneaking = true;
                });
                double off = angleBetween(drawnArm(standing, "rightArm"), drawnArm(sneaking, "rightArm"));
                assertTrue(off < 3, "sneaking turns the arm " + off + " degrees off the aim of " + item + ", looking at pitch " + pitch);
            }
        }
    }

    @Test
    void theCrossbowStaysDrawnPastItsUseDuration() throws Exception
    {
        Run run = run(60, (tick, in) -> {
            in.mainHand = new ItemStack(Items.CROSSBOW);
            if (tick < 10) return;
            // up to 1.21.1 its use duration is 3 ticks more than the 25 it takes to load
            in.usingItem = true;
            in.useItemRemaining = 28 - (tick - 10);
            in.ticksUsingItem = tick - 10;
        });
        for (int f = 37; f < 60; f++)
        {
            assertEquals("crossbow_right", run.actionNodes.get(f), "frame " + f);
            double moved = armTurn(run, 36, run, f, "leftArm");
            assertTrue(moved < 5, "the pulling arm let go by " + moved + " degrees, frame " + f);
        }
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
