package net.minecraft.world.item;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;

public final class ItemStack {
    public static final ItemStack EMPTY = new ItemStack(Items.AIR);

    private final Item item;
    /** Lab: a crossbow's is loaded (the game keeps that in its components). */
    public boolean charged;

    public ItemStack(Item item) {
        this.item = item;
    }

    public Item getItem() {
        return item;
    }

    public boolean isEmpty() {
        return item == Items.AIR;
    }

    public UseAnim getUseAnimation() {
        return item.getUseAnimation(this);
    }

    /** Whether it carries the component: here only {@link DataComponents#FOOD}, which food has. */
    public boolean has(DataComponentType<?> component) {
        return component == DataComponents.FOOD && item.isFood();
    }

    /** The name shown for it: here the item's. */
    public Component getHoverName() {
        return Component.literal(item.toString());
    }

    @Override
    public String toString() {
        return "1 " + item;
    }
}
