package net.minecraft.world.item;

public class TridentItem extends Item {
    public TridentItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }
}
