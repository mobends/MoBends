package goblinbob.mobends.standard.kumo;

import goblinbob.mobends.core.client.event.DataUpdateHandler;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
//? if >=26.1 {
/*import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.ChestRaft;
import net.minecraft.world.entity.vehicle.boat.Raft;
*///?} else {
import net.minecraft.world.entity.vehicle.Boat;
//?}

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

public final class Rowing {
    private static final float VANILLA_OARLOCK = 3.0F;
    private static final float BOAT_OARLOCK_Y = -5.0F;
    private static final float RAFT_OARLOCK_Y = -4.0F;
    private static final float OARLOCK_SIDE = 9.0F;
    private static final float OAR_TILT = 0.19634955F;
    private static final float BOAT_SHIFT = 2.0F;
    private static final float FRONT_SEAT = 3.2F;
    private static final float BOAT_SWEEP = 0.5235988F;
    private static final float RAFT_SWEEP = 0.7853982F;
    private static final float HANDLE_MIDDLE = 1.0F;
    private static final float HANDLE_GRIP = 4.0F;
    private static final float REACH_RANGE = 6.0F;

    private static final Map<Entity, Integer> rowed = new WeakHashMap<>();

    public record Oars(float oarlock, float leftYaw, float rightYaw) {
    }

    public interface Holder {
        @Nullable
        Oars mobends$oars();

        void mobends$setOars(@Nullable Oars oars);
    }

    private Rowing() {
    }

    //? if >=26.1 {
    /*@Nullable
    private static AbstractBoat boatOf(@Nullable Entity entity) {
        return entity instanceof AbstractBoat boat ? boat : null;
    }

    private static boolean isRaft(AbstractBoat boat) {
        return boat instanceof Raft || boat instanceof ChestRaft;
    }
    *///?} else {
    @Nullable
    private static Boat boatOf(@Nullable Entity entity) {
        return entity instanceof Boat boat ? boat : null;
    }

    private static boolean isRaft(Boat boat) {
        return boat.getVariant() == Boat.Type.BAMBOO;
    }
    //?}

    @Nullable
    private static Entity boatRowedBy(@Nullable Entity rider) {
        var boat = rider == null ? null : boatOf(rider.getVehicle());
        return boat != null && boat.getControllingPassenger() == rider ? boat : null;
    }

    public static boolean isRowing(@Nullable Entity rider, @Nullable Boolean raft) {
        var boat = boatOf(boatRowedBy(rider));
        return boat != null && (raft == null || raft == isRaft(boat));
    }

    @Nullable
    public static Oars oarsOf(Entity entity, float partialTicks) {
        var boat = boatOf(entity);
        Integer tick = rowed.get(entity);
        if (boat == null || tick == null || entity.tickCount - tick > 2) {
            return null;
        }
        boolean raft = isRaft(boat);
        return new Oars(oarlock(boat.getPassengers().size(), raft), oarYaw(raft, boat.getRowingTime(0, partialTicks)),
                (float) Math.PI - oarYaw(raft, boat.getRowingTime(1, partialTicks)));
    }

    public static void place(@Nullable Oars oars, ModelPart left, ModelPart right) {
        if (oars == null) {
            left.x = VANILLA_OARLOCK;
            right.x = VANILLA_OARLOCK;
            return;
        }
        left.x = oars.oarlock();
        right.x = oars.oarlock();
        left.yRot = oars.leftYaw();
        right.yRot = oars.rightYaw();
    }

    private static float oarlock(int passengers, boolean raft) {
        return VANILLA_OARLOCK + (raft ? 0.0F : BOAT_SHIFT) + (passengers > 1 ? FRONT_SEAT : 0.0F);
    }

    private static float oarYaw(boolean raft, float rowingTime) {
        return (raft ? RAFT_SWEEP : BOAT_SWEEP) * (float) Math.sin(1.0F - rowingTime);
    }

    private static float[] handleFromOarlock(float rowingTime, boolean raft, int side) {
        float stroke = Math.min(Math.max(((float) Math.sin(-rowingTime) + 1.0F) * 0.5F, 0.0F), 1.0F);
        float pitch = -1.0471976F + stroke * (1.0471976F - 0.2617994F);
        float yaw = oarYaw(raft, rowingTime);
        float along = (float) Math.sin(pitch) * HANDLE_MIDDLE - (float) Math.cos(pitch) * HANDLE_GRIP;
        float down = (float) Math.cos(pitch) * HANDLE_MIDDLE + (float) Math.sin(pitch) * HANDLE_GRIP;
        float forward = along * (float) Math.sin(yaw);
        return new float[] {
                forward * (float) Math.cos(OAR_TILT) - down * (float) Math.sin(OAR_TILT),
                forward * (float) Math.sin(OAR_TILT) + down * (float) Math.cos(OAR_TILT),
                along * (float) Math.cos(yaw) * (side == 0 ? 1.0F : -1.0F)};
    }

    public static float reach(@Nullable Entity rider) {
        var boat = boatOf(boatRowedBy(rider));
        if (boat == null) {
            return 0.0F;
        }
        float partialTicks = DataUpdateHandler.partialTicks;
        boolean raft = isRaft(boat);
        float ahead = (handleFromOarlock(boat.getRowingTime(0, partialTicks), raft, 0)[0]
                + handleFromOarlock(boat.getRowingTime(1, partialTicks), raft, 1)[0]) * 0.5F;
        return Math.min(Math.max((VANILLA_OARLOCK + ahead) / REACH_RANGE, 0.0F), 1.0F);
    }

    public static double grip(@Nullable Entity rider, int side, int axis) {
        var boat = boatOf(boatRowedBy(rider));
        if (boat == null) {
            return 0;
        }
        rowed.put(boat, boat.tickCount);
        float partialTicks = DataUpdateHandler.partialTicks;
        boolean raft = isRaft(boat);
        float[] handle = handleFromOarlock(boat.getRowingTime(side, partialTicks), raft, side);
        double x = -(handle[2] + (side == 0 ? OARLOCK_SIDE : -OARLOCK_SIDE)) / 16.0;
        double y = -(handle[1] + (raft ? RAFT_OARLOCK_Y : BOAT_OARLOCK_Y)) / 16.0 + 0.375;
        double z = -(handle[0] + oarlock(boat.getPassengers().size(), raft)) / 16.0;
        double turn = Math.toRadians(180.0F - (boat.yRotO + (boat.getYRot() - boat.yRotO) * partialTicks));
        double cos = Math.cos(turn), sin = Math.sin(turn);
        return switch (axis) {
            case 0 -> boat.xo + (boat.getX() - boat.xo) * partialTicks + x * cos + z * sin;
            case 1 -> boat.yo + (boat.getY() - boat.yo) * partialTicks + y;
            default -> boat.zo + (boat.getZ() - boat.zo) * partialTicks - x * sin + z * cos;
        };
    }
}
