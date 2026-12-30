package goblinbob.mobends.lab;

import goblinbob.mobends.lab.PlayerRuns.Run;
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
import static org.junit.jupiter.api.Assertions.*;

class CrawlingTest
{

    private static final float[] REST = {0, 0, 0, 1};

    private static double sweep(List<FramePose> poses, String bone)
    {
        double widest = 0;
        for (int a = 0; a < poses.size(); a++)
        {
            for (int b = a + 1; b < poses.size(); b++)
            {
                widest = Math.max(widest, angleBetween(poses.get(a).bones.get(bone).r, poses.get(b).bones.get(bone).r));
            }
        }
        return widest;
    }

    private static Run crawl(int ticks, Scenario.InputScript script) throws Exception
    {
        return run(ticks, (tick, in) -> {
            in.crawling = true;
            script.fill(tick, in);
        });
    }

    private static Run crawlWith(Item item, boolean using, boolean attacking) throws Exception
    {
        return crawl(40, (tick, in) -> {
            in.mainHand = new ItemStack(item);
            if (using && tick >= 20)
            {
                in.usedItemHand = InteractionHand.MAIN_HAND;
                in.useItemRemaining = 72000 - (tick - 20);
                in.ticksUsingItem = tick - 20;
            }
            in.attack = attacking && tick == 20;
        });
    }

    @Test
    void aCrawlingPlayerReachesAheadAndPullsItself() throws Exception
    {
        Run still = crawl(60, (tick, in) -> {
        });
        for (String arm : new String[] {"rightArm", "leftArm"})
        {
            double reach = angleBetween(REST, still.frames.get(still.frames.size() - 1).bones.get(arm).r);
            assertTrue(reach > 110, "lying still, the " + arm + " reaches only " + reach + " degrees");
        }

        Run moving = crawl(60, (tick, in) -> in.forwardSpeed = 0.065);
        List<FramePose> cycle = moving.frames.subList(20, 60);
        for (String bone : new String[] {"rightArm", "leftArm", "rightForeArm"})
        {
            double swept = sweep(cycle, bone);
            assertTrue(swept > 40, "crawling, the " + bone + " sweeps only " + swept + " degrees");
        }
        for (String leg : new String[] {"rightLeg", "leftLeg"})
        {
            double swept = sweep(cycle, leg);
            assertTrue(swept > 15 && swept < 40, "crawling, the " + leg + " sweeps " + swept + " degrees");
            double bent = sweep(cycle, leg.replace("Leg", "ForeLeg"));
            assertTrue(bent < 25, "crawling, the " + leg + " lifts its shin " + bent + " degrees");
        }
    }

    @Test
    void aCrawlingPlayerStrikesWithItsArm() throws Exception
    {
        Run run = crawl(60, (tick, in) -> in.attack = tick == 30);
        List<FramePose> strike = run.frames.subList(28, 44);
        double struck = sweep(strike, "rightArm");
        assertTrue(struck > 40, "the strike swings the arm only " + struck + " degrees");
        double jab = sweep(strike, "rightForeArm");
        assertTrue(jab > 60, "the strike straightens the forearm only " + jab + " degrees");
        double still = sweep(strike, "leftArm");
        assertTrue(still < 5, "the strike swings the left arm " + still + " degrees");
    }

    private static double twist(List<FramePose> poses, String bone)
    {
        float[] a = poses.get(0).bones.get(bone).r;
        double widest = 0;
        for (FramePose pose : poses)
        {
            float[] b = pose.bones.get(bone).r;
            double w = a[3] * b[3] + a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
            double y = a[3] * b[1] + a[0] * b[2] - a[1] * b[3] - a[2] * b[0];
            widest = Math.max(widest, Math.toDegrees(2 * Math.atan2(Math.abs(y), Math.abs(w))));
        }
        return widest;
    }

    @Test
    void aCrawlingPunchDoesNotTwistTheArm() throws Exception
    {
        Run run = crawl(60, (tick, in) -> in.attack = tick == 20 || tick == 35);
        double right = twist(run.frames.subList(18, 32), "rightArm");
        assertTrue(right < 20, "the right punch twists the arm " + right + " degrees");
        double left = twist(run.frames.subList(33, 47), "leftArm");
        assertTrue(left < 20, "the left punch twists the arm " + left + " degrees");
    }

    private static List<String> moves(Item item, List<String> names) throws Exception
    {
        Run run = crawl(80, (tick, in) -> {
            in.mainHand = new ItemStack(item);
            in.attack = tick == 20 || tick == 35 || tick == 50;
        });
        List<String> moves = new ArrayList<>();
        for (String node : run.actionNodes)
        {
            if (names.contains(node) && (moves.isEmpty() || !moves.get(moves.size() - 1).equals(node))) moves.add(node);
        }
        return moves;
    }

    @Test
    void crawlingSwordAxeAndFistAttacksTakeTurns() throws Exception
    {
        List<String> slashes = List.of("crawl_slash_in", "crawl_slash_out");
        assertEquals(List.of("crawl_slash_in", "crawl_slash_out", "crawl_slash_in"), moves(Items.IRON_SWORD, slashes));
        List<String> chops = List.of("crawl_chop", "crawl_chop_diagonal");
        assertEquals(List.of("crawl_chop", "crawl_chop_diagonal", "crawl_chop"), moves(Items.IRON_AXE, chops));
        List<String> punches = List.of("crawl_punch_right", "crawl_punch_left");
        assertEquals(List.of("crawl_punch_right", "crawl_punch_left", "crawl_punch_right"), moves(Items.AIR, punches));
    }

    @Test
    void aCrawlingPlayerGoesBackToCrawlingAfterASwing() throws Exception
    {
        for (Item item : new Item[] {Items.IRON_SWORD, Items.IRON_AXE, Items.AIR})
        {
            Run run = crawl(60, (tick, in) -> {
                in.mainHand = new ItemStack(item);
                in.attack = tick == 20;
            });
            String last = run.actionNodes.get(run.actionNodes.size() - 1);
            assertTrue(last.endsWith("_rest"), "after a swing with " + item + " the arm stays in " + last);
        }
    }

    @Test
    void crawlingAttacksAndItemsHaveTheirOwnPoses() throws Exception
    {
        assertTrue(crawlWith(Items.TRIDENT, false, true).actionNodes.contains("crawl_stab"));
        assertTrue(crawlWith(Items.IRON_PICKAXE, false, true).actionNodes.contains("crawl_tool"));
        assertTrue(crawlWith(Items.APPLE, true, false).actionNodes.contains("crawl_eat_right"));
        assertTrue(crawlWith(Items.BOW, true, false).actionNodes.contains("crawl_bow_right"));
        assertTrue(crawlWith(Items.SHIELD, true, false).actionNodes.contains("crawl_shield_right"));
        assertTrue(crawlWith(Items.TRIDENT, true, false).actionNodes.contains("crawl_trident_right"));
        assertTrue(crawlWith(Items.CROSSBOW, true, false).actionNodes.contains("crawl_crossbow_right"));
        assertFalse(crawlWith(Items.IRON_SWORD, false, false).actionNodes.stream().anyMatch((n) -> !n.equals("idle") && !n.endsWith("_rest")));
    }

    private static float[] mirrored(float[] q)
    {
        return new float[] {q[0], -q[1], -q[2], q[3]};
    }

    @Test
    void aLeftHandedPlayersToolSwingIsTheMirrorImage() throws Exception
    {
        Run[] runs = new Run[2];
        for (int i = 0; i < 2; i++)
        {
            boolean left = i == 1;
            runs[i] = crawl(40, (tick, in) -> {
                in.leftHanded = left;
                in.mainHand = new ItemStack(Items.IRON_PICKAXE);
                in.attack = tick == 20;
            });
        }
        for (int f = 20; f < 28; f++)
        {
            double off = angleBetween(mirrored(runs[0].frames.get(f).bones.get("rightArm").r), runs[1].frames.get(f).bones.get("leftArm").r);
            assertTrue(off < 5, "the left arm is " + off + " degrees off the right one's mirror image, frame " + f);
        }
    }

    @Test
    void miningWithAnAxeWhileCrawlingSwingsItAsATool() throws Exception
    {
        Run run = crawl(80, (tick, in) -> {
            in.mainHand = new ItemStack(Items.IRON_AXE);
            in.attack = tick >= 20 && tick < 60;
        });
        for (int f = 26; f < 60; f++) assertEquals("crawl_tool", run.actionNodes.get(f), "frame " + f);
    }
}
