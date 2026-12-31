package net.minecraft.init;

import net.minecraft.item.*;

public class Items
{
    public static final Item iron_sword = new ItemSword("iron_sword");
    public static final Item iron_axe = new ItemAxe("iron_axe");
    public static final Item iron_pickaxe = new Item("iron_pickaxe");
    public static final Item bow = new ItemBow("bow");
    public static final Item apple = new ItemFood("apple");
    public static final Item potionitem = new Item("potion").setUseAction(EnumAction.DRINK);
}
