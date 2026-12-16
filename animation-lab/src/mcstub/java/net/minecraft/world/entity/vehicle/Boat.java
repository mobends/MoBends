package net.minecraft.world.entity.vehicle;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Something to ride that isn't alive. */
public class Boat extends Entity {
    public enum Type { OAK, BAMBOO }

    private Type variant = Type.OAK;
    private boolean paddling;
    private final float[] paddlePositions = new float[2];

    public Boat(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    public Boat(Level level) {
        this(EntityType.BOAT, level);
    }

    public Type getVariant() {
        return variant;
    }

    public float getRowingTime(int side, float partialTicks) {
        return paddling ? paddlePositions[side] - (float) Math.PI / 8.0F * (1.0F - partialTicks) : 0.0F;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return !getPassengers().isEmpty() && getPassengers().get(0) instanceof LivingEntity living ? living : null;
    }

    public void row(boolean raft, boolean paddling, double riderX, double riderY, double riderZ, float yaw) {
        variant = raft ? Type.BAMBOO : Type.OAK;
        this.paddling = paddling;
        for (int side = 0; side < 2; side++) {
            paddlePositions[side] = paddling ? paddlePositions[side] + (float) Math.PI / 8.0F : 0.0F;
        }
        xo = getX();
        yo = getY();
        zo = getZ();
        yRotO = getYRot();
        tickCount++;
        setPos(riderX, riderY + (raft ? 0.1 : 0.4125), riderZ);
        setYRot(yaw);
    }
}
