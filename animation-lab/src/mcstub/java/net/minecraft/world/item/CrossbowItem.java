package net.minecraft.world.item;

import net.minecraft.world.entity.LivingEntity;

public class CrossbowItem extends Item {
    public CrossbowItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.CROSSBOW;
    }

    public static boolean isCharged(ItemStack stack) {
        return stack.charged;
    }

    public static int getChargeDuration(ItemStack stack, LivingEntity entity) {
        return 25;
    }
}
