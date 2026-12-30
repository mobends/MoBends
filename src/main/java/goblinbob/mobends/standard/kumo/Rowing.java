package goblinbob.mobends.standard.kumo;

import goblinbob.mobends.core.client.event.DataUpdateHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where a boat's oars are, for the hands of the one who rows it, and how the boat is drawn so they
 * meet: its oarlocks move in front of the rower, and the oars swing less far, while an animator asks
 * for them ({@link #grip}). As on {@code main}, but every boat here has a boat's oars, not a raft's.
 */
public final class Rowing
{

    /** Where vanilla has the oarlocks along the boat, in model units towards the back. */
    private static final float VANILLA_OARLOCK = 3.0F;
    private static final float OARLOCK_Y = -5.0F;
    private static final float OARLOCK_SIDE = 9.0F;
    /** How far the oars lean ({@code rotateAngleZ}). */
    private static final float OAR_TILT = 0.19634955F;
    private static final float SHIFT = 2.0F;
    /** How much further to the front the rower sits with a passenger behind. */
    private static final float FRONT_SEAT = 3.2F;
    /** How far the oars swing to either side, vanilla's being 45 degrees. */
    private static final float SWEEP = 0.5235988F;
    private static final float HANDLE_MIDDLE = 1.0F;
    private static final float HANDLE_GRIP = 4.0F;
    private static final float REACH_RANGE = 6.0F;

    /** The boats whose oars an animated rower holds, by when it last did (the boat's age). */
    private static final Map<Entity, Integer> rowed = new WeakHashMap<>();

    private Rowing()
    {
    }

    /** Whether {@code rider} steers a boat; with {@code raft}, one that is a raft (true: there are none here) or isn't. */
    public static boolean isRowing(@Nullable Entity rider, @Nullable Boolean raft)
    {
        return boatRowedBy(rider) != null && (raft == null || !raft);
    }

    @Nullable
    private static EntityBoat boatRowedBy(@Nullable Entity rider)
    {
        Entity boat = rider == null ? null : rider.getRidingEntity();
        return boat instanceof EntityBoat && boat.getControllingPassenger() == rider ? (EntityBoat) boat : null;
    }

    /** Whether an animated rower holds the boat's oars, so they are drawn at {@link #oarlock} and turned by {@link #yaw}. */
    public static boolean holdsOars(EntityBoat boat)
    {
        Integer tick = rowed.get(boat);
        return tick != null && boat.ticksExisted - tick <= 2;
    }

    /** Where the oarlocks are drawn along the boat, in model units towards the back. */
    public static float oarlock(EntityBoat boat)
    {
        return VANILLA_OARLOCK + SHIFT + (boat.getPassengers().size() > 1 ? FRONT_SEAT : 0.0F);
    }

    /** How far an oar is raised, as vanilla has it, in radians. */
    public static float pitch(float rowingTime)
    {
        float stroke = Math.min(Math.max(((float) Math.sin(-rowingTime) + 1.0F) * 0.5F, 0.0F), 1.0F);
        return -1.0471976F + stroke * (1.0471976F - 0.2617994F);
    }

    /** How far an oar is swung, in radians: the left one's, which the right one mirrors. */
    public static float yaw(float rowingTime)
    {
        return SWEEP * (float) Math.sin(1.0F - rowingTime);
    }

    /** Where an oar is held, from its oarlock: towards the back of the boat, down and to the left, in model units. */
    private static float[] handleFromOarlock(float rowingTime, int side)
    {
        float pitch = pitch(rowingTime);
        float yaw = yaw(rowingTime);
        float along = (float) Math.sin(pitch) * HANDLE_MIDDLE - (float) Math.cos(pitch) * HANDLE_GRIP;
        float down = (float) Math.cos(pitch) * HANDLE_MIDDLE + (float) Math.sin(pitch) * HANDLE_GRIP;
        float forward = along * (float) Math.sin(yaw);
        return new float[] {
                forward * (float) Math.cos(OAR_TILT) - down * (float) Math.sin(OAR_TILT),
                forward * (float) Math.sin(OAR_TILT) + down * (float) Math.cos(OAR_TILT),
                along * (float) Math.cos(yaw) * (side == 0 ? 1.0F : -1.0F)};
    }

    /** {@code mobends:oar_reach}: how far forward the oars' handles are, 0..1; 0 if the entity doesn't row. */
    public static float reach(@Nullable Entity rider)
    {
        EntityBoat boat = boatRowedBy(rider);
        if (boat == null)
        {
            return 0.0F;
        }
        float partialTicks = DataUpdateHandler.partialTicks;
        float ahead = (handleFromOarlock(boat.getRowingTime(0, partialTicks), 0)[0]
                + handleFromOarlock(boat.getRowingTime(1, partialTicks), 1)[0]) * 0.5F;
        return Math.min(Math.max((VANILLA_OARLOCK + ahead) / REACH_RANGE, 0.0F), 1.0F);
    }

    /**
     * {@code mobends:oar_grip}: where an oar's handle is in the world, by axis (0..2 for x..z); 0 if
     * the entity doesn't row.
     *
     * @param side 0 for the left oar, 1 for the right one
     */
    public static double grip(@Nullable Entity rider, int side, int axis)
    {
        EntityBoat boat = boatRowedBy(rider);
        if (boat == null)
        {
            return 0;
        }
        rowed.put(boat, boat.ticksExisted);
        float partialTicks = DataUpdateHandler.partialTicks;
        float[] handle = handleFromOarlock(boat.getRowingTime(side, partialTicks), side);
        // As RenderBoat places the model: 0.375 up, turned a quarter further than the boat, upside down.
        double x = -(handle[2] + (side == 0 ? OARLOCK_SIDE : -OARLOCK_SIDE)) / 16.0;
        double y = -(handle[1] + OARLOCK_Y) / 16.0 + 0.375;
        double z = -(handle[0] + oarlock(boat)) / 16.0;
        double turn = Math.toRadians(180.0F - (boat.prevRotationYaw + (boat.rotationYaw - boat.prevRotationYaw) * partialTicks));
        double cos = Math.cos(turn), sin = Math.sin(turn);
        switch (axis)
        {
            case 0: return boat.prevPosX + (boat.posX - boat.prevPosX) * partialTicks + x * cos + z * sin;
            case 1: return boat.prevPosY + (boat.posY - boat.prevPosY) * partialTicks + y;
            default: return boat.prevPosZ + (boat.posZ - boat.prevPosZ) * partialTicks - x * sin + z * cos;
        }
    }

}
