package goblinbob.mobends.standard.kumo;

import goblinbob.mobends.core.kumo.MinecraftKumoOperations;
import goblinbob.mobends.core.kumo.api.BooleanEvaluator;
import goblinbob.mobends.core.kumo.api.DoubleEvaluator;
import goblinbob.mobends.core.kumo.api.KumoOperation;
import goblinbob.mobends.core.kumo.api.KumoRegistry;
import goblinbob.mobends.core.kumo.api.NumberEvaluator;
import goblinbob.mobends.core.kumo.expr.Expression;
import goblinbob.mobends.core.kumo.option.KumoOptions;
import goblinbob.mobends.core.kumo.expr.ExpressionOperations.Kind;
import goblinbob.mobends.core.client.event.DataUpdateHandler;
import goblinbob.mobends.core.util.GUtil;
import goblinbob.mobends.standard.AttackActionType;
import goblinbob.mobends.standard.ItemActions;
import goblinbob.mobends.standard.UseActionType;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * The {@code mobends:} operations: Mo' Bends' own classifications and settings, and what the
 * mobs it animates in code tell.
 */
public final class MoBendsOperations
{

    /** The player's spin attack: the {@code spinAttack} option of its model definition (on by default). */
    public static final String SPIN_ATTACK_OPTION = KumoOptions.key("mobends:bends/models/player.json", "spinAttack");

    private MoBendsOperations()
    {
    }

    public static void register()
    {
        // {"mobends:use_action": ["bow"]}: the item in use is used as a bow, as Mo' Bends classifies
        // it (ItemActions, which the config can override).
        KumoRegistry.registerOperation(KumoOperation.named("mobends:use_action")
                .choice("action", "food", "bow", "shield", "trident", "spyglass", "horn", "brush", "crossbow", "spear")
                .returns(Expression.Type.BOOLEAN).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(EntityLivingBase.class, args)) return null;
                    UseActionType action = UseActionType.valueOf(args.string(0).toUpperCase());
                    return (BooleanEvaluator) (context, values) -> {
                        EntityLivingBase entity = (EntityLivingBase) context.entity();
                        return entity != null && action == ItemActions.getItemUseAction(entity.getActiveItemStack());
                    };
                }));
        // {"mobends:attack_action": ["sword"]}: the held item attacks as a sword. "tool" holds for an
        // axe and a stabbing item too: animators from before they had actions of their own swing them so.
        KumoRegistry.registerOperation(KumoOperation.named("mobends:attack_action")
                .choice("action", "fists", "sword", "tool", "axe", "stab")
                .returns(Expression.Type.BOOLEAN).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(EntityLivingBase.class, args)) return null;
                    AttackActionType action = AttackActionType.valueOf(args.string(0).toUpperCase());
                    return (BooleanEvaluator) (context, values) -> {
                        EntityLivingBase entity = (EntityLivingBase) context.entity();
                        if (entity == null) return false;
                        AttackActionType held = ItemActions.getItemAttackAction(entity.getHeldItemMainhand().getItem());
                        return action == held
                                || action == AttackActionType.TOOL && (held == AttackActionType.AXE || held == AttackActionType.STAB);
                    };
                }));

        // {"mobends:skin_variant": ["slim"]}: a player whose skin has this arm width. Players read as
        // default until their skin has downloaded, so the answer can change.
        KumoRegistry.registerOperation(KumoOperation.named("mobends:skin_variant")
                .choice("variant", "default", "slim")
                .returns(Expression.Type.BOOLEAN).selectorSafe(false)
                .bind(args -> {
                    String variant = args.string(0);
                    return (BooleanEvaluator) (context, values) -> context.entity() instanceof AbstractClientPlayer
                            && variant.equals(((AbstractClientPlayer) context.entity()).getSkinType());
                }));

        // The wolf's own: vanilla's angles, in degrees, interpolated by partialTicks where vanilla does.
        KumoRegistry.registerEntityBooleanReader("mobends:is_sitting", EntityWolf.class, EntityWolf::isSitting);
        KumoRegistry.registerEntityFloatReader("mobends:wolf_interested_angle", EntityWolf.class,
                wolf -> wolf.getInterestedAngle(DataUpdateHandler.partialTicks) * GUtil.RAD_TO_DEG);
        KumoRegistry.registerEntityFloatReader("mobends:wolf_tail_rotation", EntityWolf.class, wolf -> wolf.getTailRotation() * GUtil.RAD_TO_DEG);
        // {"mobends:wolf_shake_angle": [-0.08]}: how far a part shakes off water, a part further back lagging by its offset.
        KumoRegistry.registerOperation(KumoOperation.named("mobends:wolf_shake_angle")
                .param("offset", Kind.CONSTANT)
                .returns(Expression.Type.NUMBER).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(EntityWolf.class, args)) return null;
                    float offset = args.constant(0);
                    return (NumberEvaluator) (context, values) -> {
                        EntityWolf wolf = (EntityWolf) context.entity();
                        return wolf == null ? 0 : wolf.getShakeAngle(DataUpdateHandler.partialTicks, offset) * GUtil.RAD_TO_DEG;
                    };
                }));

        // The spider's: it is beside a block it climbs.
        KumoRegistry.registerEntityBooleanReader("mobends:is_beside_climbable", EntitySpider.class, EntitySpider::isBesideClimbableBlock);
        // The horizontal angle of the wall the spider climbs, 0 when it climbs none.
        KumoRegistry.registerEntityFloatReader("mobends:spider_wall_rotation", EntitySpider.class, MoBendsOperations::wallRotation);

        // {"mobends:rowing": ["any"]}: the entity steers a boat. None is a raft here. And how far forward
        // the oars' handles are, and where they are in the world.
        KumoRegistry.registerOperation(KumoOperation.named("mobends:rowing")
                .choice("vessel", "any", "boat", "raft")
                .returns(Expression.Type.BOOLEAN).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(EntityLivingBase.class, args)) return null;
                    Boolean raft = "any".equals(args.string(0)) ? null : "raft".equals(args.string(0));
                    return (BooleanEvaluator) (context, values) -> Rowing.isRowing((EntityLivingBase) context.entity(), raft);
                }));
        KumoRegistry.registerEntityFloatReader("mobends:oar_reach", EntityLivingBase.class, Rowing::reach);
        KumoRegistry.registerOperation(KumoOperation.named("mobends:oar_grip")
                .choice("side", "left", "right")
                .choice("axis", "x", "y", "z")
                .returns(Expression.Type.DOUBLE).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(EntityLivingBase.class, args)) return null;
                    int side = "left".equals(args.string(0)) ? 0 : 1;
                    int axis = "xyz".indexOf(args.string(1));
                    return (DoubleEvaluator) (context, values) -> Rowing.grip((EntityLivingBase) context.entity(), side, axis);
                }));

        // What Player Animation Library plays on the player, and whether it controls a bone. It doesn't
        // exist for this version, but a pack for every version asks.
        KumoRegistry.registerEntityBooleanReader("mobends:compat_pal_animation_playing", EntityPlayer.class, player -> false);
        KumoRegistry.registerOperation(KumoOperation.named("mobends:compat_pal_bone_active")
                .choice("bone", "head", "torso", "right_arm", "left_arm", "right_leg", "left_leg")
                .returns(Expression.Type.BOOLEAN).withFallback()
                .bind(args -> MinecraftKumoOperations.applies(EntityPlayer.class, args) ? (BooleanEvaluator) (context, values) -> false : null));
    }

    private static final EnumFacing[] WALLS = { EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST };

    private static float wallRotation(EntitySpider spider)
    {
        if (!spider.isOnLadder())
        {
            return 0;
        }
        BlockPos position = new BlockPos(Math.floor(spider.posX), Math.floor(spider.posY), Math.floor(spider.posZ));
        for (EnumFacing wall : WALLS)
        {
            if (spider.world.getBlockState(position.add(wall.getDirectionVec())).getBlock() != Blocks.AIR)
            {
                return wall.getHorizontalAngle();
            }
        }
        return 0;
    }

}
