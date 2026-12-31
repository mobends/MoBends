package goblinbob.mobends.lab;

import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.sim.EntityKind;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.FramePose;
import goblinbob.mobends.standard.kumo.Rowing;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.world.World;
import org.junit.jupiter.api.Test;

import static goblinbob.mobends.lab.GolemHands.add;
import static goblinbob.mobends.lab.GolemHands.distance;
import static goblinbob.mobends.lab.GolemHands.rotate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who rows a boat holds its oars, where they are drawn. */
class RowingTest
{
    private static double[] hand(DefinedEntityData<?> data, boolean right)
    {
        double s = right ? -1 : 1;
        Quaternion body = data.getPart("body").rotation.getSmooth();
        Quaternion arm = data.getPart(right ? "rightArm" : "leftArm").rotation.getSmooth();
        Quaternion fore = data.getPart(right ? "rightForeArm" : "leftForeArm").rotation.getSmooth();
        double[] lower = add(new double[] {0, 4, 2}, rotate(fore, s, 5.5, -2));
        double[] upper = add(new double[] {5 * s, -10, 0}, rotate(arm, lower[0], lower[1], lower[2]));
        double[] model = add(new double[] {0, 12, 0}, rotate(body, upper[0], upper[1], upper[2]));
        return GolemHands.toWorld(data, model, 0.9375);
    }

    private static double worstMiss(boolean paddling, float yaw, int attackTick) throws Exception
    {
        Scenario scenario = new Scenario(EntityKind.PLAYER, "rowing", PlayerRuns.FPS, 60, (tick, in) -> {
            in.noGravity = true;
            in.riding = true;
            in.ridingLiving = false;
            in.rowing = true;
            in.paddling = paddling;
            in.bodyYaw = yaw;
            in.attack = tick == attackTick;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)));
        DefinedEntityData<?> data = (DefinedEntityData<?>) session.data;
        double worst = 0;
        boolean punched = false;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            session.step();
            String action = session.animator.getCurrentNodes().get(PlayerRuns.ACTION_LAYER);
            punched |= action.startsWith("punch_");
            assertTrue(!action.equals("fist_guard"), "a rower doesn't raise its fists");
            if (f < Math.max(20, attackTick + 20))
            {
                continue;
            }
            assertEquals("rowing", session.animator.getCurrentNodes().get(1));
            double[][] grips = new double[2][];
            for (int side = 0; side < 2; side++)
            {
                grips[side] = new double[] {Rowing.grip(session.scripted.entity, side, 0), Rowing.grip(session.scripted.entity, side, 1), Rowing.grip(session.scripted.entity, side, 2)};
                worst = Math.max(worst, distance(grips[side], hand(data, side == 1)));
            }
            double yawRad = Math.toRadians(yaw);
            assertTrue((grips[0][0] - grips[1][0]) * Math.cos(yawRad) + (grips[0][2] - grips[1][2]) * Math.sin(yawRad) > 0.5, "the left oar is on the rower's left");
        }
        assertEquals(attackTick >= 0, punched);
        return worst;
    }

    @Test
    void theRowerHoldsTheOars() throws Exception
    {
        for (boolean paddling : new boolean[] {false, true})
        {
            double miss = worstMiss(paddling, 30, -1);
            assertTrue(miss < 1 / 32.0, (paddling ? "paddling" : "still") + ": a hand " + miss + " blocks off its oar");
        }
    }

    @Test
    void onlyTheOneWhoSteersRows() throws Exception
    {
        World world = new World();
        EntityBoat boat = new EntityBoat(world);
        EntityLivingBase rower = EntityKind.PLAYER.createEntity(world);
        EntityLivingBase passenger = EntityKind.PLAYER.createEntity(world);
        boat.row(rower, true, 0);
        boat.getPassengers().add(passenger);
        rower.ridingEntity = boat;
        passenger.ridingEntity = boat;
        assertTrue(Rowing.isRowing(rower, null));
        assertTrue(Rowing.isRowing(rower, false));
        assertFalse(Rowing.isRowing(rower, true), "there are no rafts here");
        assertFalse(Rowing.isRowing(passenger, null));
        assertFalse(Rowing.holdsOars(boat), "no animator asked for the oars");
        Rowing.grip(rower, 0, 0);
        assertTrue(Rowing.holdsOars(boat));
        boat.ticksExisted += 3;
        assertFalse(Rowing.holdsOars(boat), "the oars go back to vanilla's place");
    }

    @Test
    void aRowerPunchesThenTakesTheOarsAgain() throws Exception
    {
        double miss = worstMiss(true, 0, 20);
        assertTrue(miss < 1 / 32.0, "a hand " + miss + " blocks off its oar after the punch");
    }

    @Test
    void aRowersPunchEasesInAndBack() throws Exception
    {
        Scenario scenario = new Scenario(EntityKind.PLAYER, "rowing", 60, 50, (tick, in) -> {
            in.noGravity = true;
            in.riding = true;
            in.ridingLiving = false;
            in.rowing = true;
            in.paddling = true;
            in.attack = tick == 20;
        });
        KumoSession session = new KumoSession(scenario, KumoSession.loadAnimator(Animators.forKind(EntityKind.PLAYER)));
        FramePose previous = null;
        double worst = 0;
        for (int f = 0; f < scenario.frameCount(); f++)
        {
            FramePose pose = session.step();
            if (f > 40 && previous != null)
            {
                for (String bone : new String[] {"rightArm", "leftArm", "rightForeArm", "leftForeArm"})
                {
                    worst = Math.max(worst, PlayerRuns.angleBetween(pose.bones.get(bone).r, previous.bones.get(bone).r));
                }
            }
            previous = pose;
        }
        assertTrue(worst < 30, "an arm jumps " + worst + " degrees in one frame");
    }
}
