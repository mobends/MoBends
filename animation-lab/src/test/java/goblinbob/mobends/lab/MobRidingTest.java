package goblinbob.mobends.lab;

import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import org.junit.jupiter.api.Test;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static org.junit.jupiter.api.Assertions.*;

/** Mobs that ride sit, and villagers sit on the seat, wherever vanilla puts their feet. */
class MobRidingTest
{

    private static final EntityKind[] RIDERS = {EntityKind.ZOMBIE, EntityKind.ZOMBIE_VILLAGER, EntityKind.SKELETON, EntityKind.PIG_ZOMBIE, EntityKind.VILLAGER};

    private static final float[] REST = {0, 0, 0, 1};

    private static FramePose seated(EntityKind kind, boolean living) throws Exception
    {
        Scenario scenario = new Scenario(kind, "riding", PlayerRuns.FPS, 40, (tick, in) -> {
            in.noGravity = true;
            in.riding = true;
            in.ridingLiving = living;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(kind)));
        FramePose pose = null;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            pose = session.step();
        }
        return pose;
    }

    @Test
    void ridingMobsSitWithTheirLegsForward() throws Exception
    {
        for (EntityKind kind : RIDERS)
        {
            for (boolean living : new boolean[] {true, false})
            {
                FramePose pose = seated(kind, living);
                for (String leg : new String[] {"rightLeg", "leftLeg"})
                {
                    double raised = angleBetween(REST, pose.bones.get(leg).r);
                    assertTrue(raised > 60, kind + (living ? " on a mount" : " in a boat") + " raised its " + leg + " only " + raised + " degrees");
                }
                if (kind == EntityKind.VILLAGER)
                {
                    float drop = pose.vectors.get("root").v[1];
                    assertTrue(drop < -6, "the villager sits only " + drop + " lower, standing on its seat");
                }
            }
        }
    }

    @Test
    void villagersSitOnTheirSeatWhereverVanillaPutsTheirFeet() throws Exception
    {
        // How far vanilla puts a villager's feet above the vehicle's.
        for (boolean child : new boolean[] {false, true})
        {
            assertHips(0.2, -0.1F, child, "in a boat");
            assertHips(0.3, 0, child, "in a minecart");
        }
    }

    private static void assertHips(double expected, float ridingHeight, boolean child, String where) throws Exception
    {
        Scenario scenario = new Scenario(EntityKind.VILLAGER, "seat", PlayerRuns.FPS, 40, (tick, in) -> {
            in.noGravity = true;
            in.riding = true;
            in.ridingLiving = false;
            in.ridingHeight = ridingHeight;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.VILLAGER)));
        session.data.getEntity().child = child;
        FramePose pose = null;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            pose = session.step();
        }
        // The renderer draws the villager's parts at 0.9375 of their size, not the root's position,
        // and all of a baby at half of it.
        double hips = ridingHeight + (12 * 0.9375 + pose.vectors.get("root").v[1]) / 16 * (child ? 0.5 : 1);
        assertEquals(expected, hips, 0.02, "the hips of a " + (child ? "baby " : "") + "villager " + where);
    }

    @Test
    void villagersGetUpWithTheirFeetOnTheGround() throws Exception
    {
        int off = 30;
        Scenario scenario = new Scenario(EntityKind.VILLAGER, "get-up", 60, 60, (tick, in) -> {
            in.riding = tick < off;
            in.ridingLiving = false;
            in.noGravity = in.riding;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.VILLAGER)));
        FramePose pose = null;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            pose = session.step();
            // The body comes up as the legs straighten: it used to stand at once, on legs held out in front.
            if (f > off * 3 + 3)
            {
                assertEquals(0, sole(pose, "rightLeg", "foreRightLeg"), 1.6, "the right foot is off the ground at frame " + f);
                assertEquals(0, sole(pose, "leftLeg", "foreLeftLeg"), 1.6, "the left foot is off the ground at frame " + f);
            }
            if (f == (off + 10) * 3)
            {
                assertTrue(angleBetween(REST, pose.bones.get("rightLeg").r) < 10, "still sitting 10 ticks after getting off");
            }
        }
        assertEquals(0, pose.vectors.get("root").v[1], 0.1);
    }

    /** The height of the lower edge of the leg's sole, in model units. */
    private static double sole(FramePose pose, String upper, String lower)
    {
        double height = Double.MAX_VALUE;
        for (float z : new float[] {0, 4})
        {
            double[] point = rotate(pose.bones.get(lower).r, 0, 6, z);
            point = rotate(pose.bones.get(upper).r, point[0], point[1] + 6, point[2] - 2);
            height = Math.min(height, 12 + pose.vectors.get("root").v[1] - point[1]);
        }
        return height;
    }

    /** The point turned by {@code q} (x, y, z, w). */
    private static double[] rotate(float[] q, double x, double y, double z)
    {
        double tx = 2 * (q[1] * z - q[2] * y), ty = 2 * (q[2] * x - q[0] * z), tz = 2 * (q[0] * y - q[1] * x);
        return new double[] {
                x + q[3] * tx + q[1] * tz - q[2] * ty,
                y + q[3] * ty + q[2] * tx - q[0] * tz,
                z + q[3] * tz + q[0] * ty - q[1] * tx};
    }
}
