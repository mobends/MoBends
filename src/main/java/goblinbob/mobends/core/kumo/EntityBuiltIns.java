package goblinbob.mobends.core.kumo;

import goblinbob.mobends.core.kumo.expr.Expression;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The built-ins every animated entity has, which {@code EntityData} and {@code LivingEntityData}
 * provide under these names: the time, and the {@code entity…} values that hold for every living
 * entity (see docs/guide/kumo/reference/built-ins.md on main). The position in the world is in doubles:
 * a float rounds it far from the origin.
 */
public final class EntityBuiltIns
{

    public static final List<String> NUMBERS = Collections.unmodifiableList(Arrays.asList(
            "ticks", "partialTicks", "ticksPerFrame", "random",
            "entityId", "entityTicksExisted", "entityDistanceMoved",
            "entityLimbSwing", "entityLimbSwingAmount", "entitySwingProgress", "entityHeadYaw", "entityHeadPitch",
            "entityHealth", "entityItemUseTicks", "entityItemUseTicksLeft", "entityTicksElytraFlying",
            "entityTicksInAir", "entityTicksAfterTouchdown", "entityTicksFalling", "entityTicksAfterAttack",
            "entityLedgeHeight", "entityClimbingRotation", "entityClimbingCycle",
            "entityClimbingRenderYaw", "entityClimbingBodyYaw", "entityClimbingHeadYaw",
            "entityMotionX", "entityMotionY", "entityMotionZ", "entityTickMotionX", "entityTickMotionY", "entityTickMotionZ",
            "entityPrevTickMotionX", "entityPrevTickMotionY", "entityPrevTickMotionZ", "entitySpeed", "entityXZSpeed",
            "entityForwardMomentum", "entitySidewaysMomentum",
            "entityBodyYaw", "entityRidingRelativeHeadYaw", "entityRidingRelativeYaw", "entityRidingHeight", "entityHeight",
            "centerPivotX", "centerPivotY", "centerPivotZ"));

    public static final List<String> DOUBLES = Collections.unmodifiableList(Arrays.asList(
            "entityWorldX", "entityWorldY", "entityWorldZ"));

    public static final List<String> BOOLEANS = Collections.unmodifiableList(Arrays.asList(
            "entityIsOnGround", "entityIsStandingStill", "entityIsSprinting", "entityIsSneaking", "entityIsStrafing",
            "entityIsInWater", "entityIsCrawling", "entityIsUnderwater", "entityIsRiding", "entityIsRidingLiving", "entityIsAlive",
            "entityIsChild", "entityIsLeftHanded", "entityIsSwinging", "entityIsSleeping", "entityIsElytraFlying",
            "entityIsClimbing", "entityIsDrawingBow"));

    private EntityBuiltIns()
    {
    }

    static void register()
    {
        for (String name : NUMBERS)
        {
            Expression.registerSubjectBuiltIn(name, Expression.Type.NUMBER);
        }
        for (String name : DOUBLES)
        {
            Expression.registerSubjectBuiltIn(name, Expression.Type.DOUBLE);
        }
        for (String name : BOOLEANS)
        {
            Expression.registerSubjectBuiltIn(name, Expression.Type.BOOLEAN);
        }
    }

}
