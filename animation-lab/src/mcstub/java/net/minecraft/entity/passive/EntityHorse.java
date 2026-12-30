package net.minecraft.entity.passive;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;

/** For EntityIds' variants; the lab doesn't animate it. */
public class EntityHorse extends EntityLivingBase
{
    private int horseType;

    public EntityHorse(World world) { super(world); }

    public int getHorseType() { return horseType; }

    public void setHorseType(int horseType) { this.horseType = horseType; }
}
