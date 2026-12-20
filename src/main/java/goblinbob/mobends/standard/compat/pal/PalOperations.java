package goblinbob.mobends.standard.compat.pal;

import goblinbob.mobends.core.kumo.MinecraftKumoOperations;
import goblinbob.mobends.core.kumo.api.BooleanEvaluator;
import goblinbob.mobends.core.kumo.api.KumoOperation;
import goblinbob.mobends.core.kumo.api.KumoRegistry;
import goblinbob.mobends.core.kumo.expr.Expression;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
//? if >=26.1 {
/*import goblinbob.mobends.MoBends;
*///?}

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * PAL poses the vanilla model. The built-in player extension reads that pose for each bone
 * PAL controls. Only load PalAnimations on versions with a supported PAL installation.
 */
public final class PalOperations {
    /** PAL's mod id. */
    public static final String MOD_ID = "player_animation_library";

    private PalOperations() {
    }

    public static void register() {
        //? if >=26.1 {
        /*if (MoBends.platform().isModLoaded(MOD_ID)) {
            register(PalAnimations::isPlaying, PalAnimations::controlsBone);
            return;
        }
        *///?}
        register(player -> false, bone -> player -> false);
    }

    /** Bind the bone name once when compiling the animator. */
    public static void register(Predicate<Player> playing, Function<String, Predicate<Player>> controlsBone) {
        KumoRegistry.registerEntityBooleanReader("mobends:compat_pal_animation_playing", Player.class, playing);
        KumoRegistry.registerOperation(KumoOperation.named("mobends:compat_pal_bone_active")
                .choice("bone", "head", "torso", "right_arm", "left_arm", "right_leg", "left_leg")
                .returns(Expression.Type.BOOLEAN).withFallback()
                .bind(args -> {
                    if (!MinecraftKumoOperations.applies(Player.class, args)) return null;
                    Predicate<Player> active = controlsBone.apply(args.string(0));
                    return (BooleanEvaluator) (context, values) -> context.entity() instanceof Player player
                            && active.test(player);
                }));
    }

    /** Sample this frame before the animator asks which bones PAL controls. */
    public static void beforeVanillaPose(LivingEntity entity) {
        //? if >=26.1 {
        /*if (entity instanceof Player player && MoBends.platform().isModLoaded(MOD_ID)) {
            PalAnimations.sample(player);
        }
        *///?}
    }
}
