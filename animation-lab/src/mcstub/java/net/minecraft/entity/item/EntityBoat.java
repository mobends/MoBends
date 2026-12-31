package net.minecraft.entity.item;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/** A boat one entity rows; the lab moves it with its rower. */
public class EntityBoat extends Entity
{
    private boolean paddling;
    private final float[] paddlePositions = new float[2];

    public EntityBoat(World world)
    {
        super(world);
    }

    public float getRowingTime(int side, float partialTicks)
    {
        return paddling ? paddlePositions[side] - (float) Math.PI / 8.0F * (1.0F - partialTicks) : 0.0F;
    }

    @Override
    public Entity getControllingPassenger()
    {
        return getPassengers().isEmpty() ? null : getPassengers().get(0);
    }

    /** Lab only: a tick of rowing, under a player's feet, which vanilla seats 0.45 blocks below the boat. */
    public void row(Entity rider, boolean paddling, float yaw)
    {
        passengers.clear();
        passengers.add(rider);
        this.paddling = paddling;
        for (int side = 0; side < 2; side++)
        {
            paddlePositions[side] = paddling ? paddlePositions[side] + (float) Math.PI / 8.0F : 0.0F;
        }
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        prevRotationYaw = rotationYaw;
        ticksExisted++;
        posX = rider.posX;
        posY = rider.posY + 0.45D;
        posZ = rider.posZ;
        rotationYaw = yaw;
    }
}
