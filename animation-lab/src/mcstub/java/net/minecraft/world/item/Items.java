package net.minecraft.world.item;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** The items the lab's scenarios hold, under the game's ids. */
public class Items {
    public static final Item AIR = register("air", new Item(new Item.Properties()));
    public static final Item IRON_SWORD = register("iron_sword", new SwordItem(new Item.Properties()));
    public static final Item DIAMOND_SWORD = register("diamond_sword", new SwordItem(new Item.Properties()));
    public static final Item IRON_PICKAXE = register("iron_pickaxe", new Item(new Item.Properties()));
    public static final Item BOW = register("bow", new BowItem(new Item.Properties()));
    public static final Item APPLE = register("apple", new Item(new Item.Properties().food()));
    public static final Item SHIELD = register("shield", new ShieldItem(new Item.Properties()));
    public static final Item TORCH = register("torch", new Item(new Item.Properties()));
    public static final Item IRON_AXE = register("iron_axe", new AxeItem(new Item.Properties()));
    public static final Item TRIDENT = register("trident", new TridentItem(new Item.Properties()));
    public static final Item CROSSBOW = register("crossbow", new CrossbowItem(new Item.Properties()));

    public static final Item SPYGLASS = register("spyglass", new Item(new Item.Properties().used(UseAnim.SPYGLASS)));
    public static final Item GOAT_HORN = register("goat_horn", new Item(new Item.Properties().used(UseAnim.TOOT_HORN)));
    public static final Item BRUSH = register("brush", new Item(new Item.Properties().used(UseAnim.BRUSH)));

    private static Item register(String id, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, "minecraft:" + id, item);
    }
}
