package goblinbob.mobends.standard;

import goblinbob.mobends.core.compat.Living;
import goblinbob.mobends.standard.main.ModConfig;
import net.minecraft.item.*;

import javax.annotation.Nullable;

/**
 * Which use and attack action an item stands for (the {@code mobends:use_action} and
 * {@code mobends:attack_action} operations animators use); the config can override the built-in rules.
 */
public final class ItemActions
{

    private ItemActions()
    {
    }

    private static UseActionType getBuiltInItemUseAction(ItemStack stack)
    {
        EnumAction action = stack.getItemUseAction();

        if (stack.getItem() instanceof ItemFood || action == EnumAction.EAT || action == EnumAction.DRINK)
            return UseActionType.FOOD;

        if (stack.getItem() instanceof ItemBow || action == EnumAction.BOW)
            return UseActionType.BOW;

        if (action == EnumAction.BLOCK)
            return UseActionType.SHIELD;

        return null;
    }

    /**
     * How {@code stack}, the item in use, is used (a sword blocks in 1.8.9, as a shield does later); null
     * for no item, or one used in a way the animators have no pose for.
     */
    @Nullable
    public static UseActionType getItemUseAction(ItemStack stack)
    {
        if (Living.isEmpty(stack))
            return null;

        UseActionType useActionType = ModConfig.getItemUseAction(stack.getItem());

        return useActionType != null ? useActionType : getBuiltInItemUseAction(stack);
    }

    public static AttackActionType getBuiltInItemAttackAction(Item item)
    {
        if (item instanceof ItemSword)
            return AttackActionType.SWORD;

        if (item instanceof ItemAxe)
            return AttackActionType.AXE;

        if (item == null)
            return AttackActionType.FISTS;

        return AttackActionType.TOOL;
    }

    public static AttackActionType getItemAttackAction(Item item)
    {
        AttackActionType attackActionType = ModConfig.getItemAttackAction(item);

        return attackActionType != null ? attackActionType : getBuiltInItemAttackAction(item);
    }

}
