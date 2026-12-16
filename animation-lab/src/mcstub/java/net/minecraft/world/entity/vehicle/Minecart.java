package net.minecraft.world.entity.vehicle;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public class Minecart extends Entity {
    public Minecart(Level level) {
        super(EntityType.MINECART, level);
    }
}
