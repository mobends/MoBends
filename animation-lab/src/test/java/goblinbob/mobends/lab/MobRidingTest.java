package goblinbob.mobends.lab;

import goblinbob.mobends.MoBends;
import goblinbob.mobends.core.kumo.MinecraftVersion;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.LabBootstrap;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static goblinbob.mobends.lab.PlayerRuns.angleBetween;
import static org.junit.jupiter.api.Assertions.*;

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
                    assertTrue(drop < -10, "the villager sits only " + drop + " lower, standing on its seat");
                }
            }
        }
    }

    @AfterEach
    void restoreVersion()
    {
        MinecraftVersion.set(MoBends.MINECRAFT);
    }

    @Test
    void villagersSitOnTheirSeatWhereverVanillaPutsTheirFeet() throws Exception
    {
        // How far vanilla puts a villager's feet above the vehicle's: a boat's floor is at 0.1875, so
        // is a minecart's, a raft's deck at 0.5.
        for (boolean child : new boolean[] {false, true})
        {
            assertHips(0.203, "1.21.1", 0.1875F, child, "in a boat");
            assertHips(0.203, "1.21.1", 0, child, "in a minecart");
            assertHips(0.516, "1.21.1", 0.5F, child, "on a raft");
            assertHips(0.153, "1.20.1", -0.1F, child, "in a boat");
            assertHips(0.253, "1.20.1", 0, child, "in a minecart");
            assertHips(0.503, "1.20.1", 0.25F, child, "on a raft");
        }
    }

    private static void assertHips(double expected, String version, float ridingHeight, boolean child, String where) throws Exception
    {
        LabBootstrap.ensure();
        MinecraftVersion.set(version);
        Scenario scenario = new Scenario(EntityKind.VILLAGER, "seat", PlayerRuns.FPS, 40, (tick, in) -> {
            in.noGravity = true;
            in.riding = true;
            in.ridingLiving = false;
            in.ridingHeight = ridingHeight;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.VILLAGER)));
        session.data.getEntity().setBaby(child);
        FramePose pose = null;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            pose = session.step();
        }
        // The renderer draws the villager's parts at 0.9375 of their size, not the root's position,
        // and all of a baby at half of it.
        double hips = ridingHeight + (12 * 0.9375 + pose.vectors.get("root").v[1]) / 16 * (child ? 0.5 : 1);
        assertEquals(expected, hips, 0.02, "the hips of a " + (child ? "baby " : "") + "villager " + where + " on " + version);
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
            Vector3f point = rotation(pose, lower).transform(new Vector3f(0, 6, z)).add(0, 6, -2);
            rotation(pose, upper).transform(point);
            height = Math.min(height, 12 + pose.vectors.get("root").v[1] - point.y);
        }
        return height;
    }

    private static Quaternionf rotation(FramePose pose, String bone)
    {
        float[] r = pose.bones.get(bone).r;
        return new Quaternionf(r[0], r[1], r[2], r[3]);
    }
}
