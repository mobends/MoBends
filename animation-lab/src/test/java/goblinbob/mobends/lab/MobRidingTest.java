package goblinbob.mobends.lab;

import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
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
}
