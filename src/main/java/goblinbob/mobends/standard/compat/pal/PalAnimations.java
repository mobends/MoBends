package goblinbob.mobends.standard.compat.pal;

// Player Animation Library's API (26.x). Mo' Bends is built against it, but doesn't need it.
//? if >=26.1 {
/*import com.zigythebird.playeranim.animation.AvatarAnimManager;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import goblinbob.mobends.MoBends;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/^*
 * What Player Animation Library plays on a player. Only {@link PalOperations} loads this class, and
 * only when PAL is installed, so nothing of PAL's is looked for without it.
 ^/
final class PalAnimations {
    private static boolean warned;

    private PalAnimations() {
    }

    /^* Whether PAL is playing an animation on the player: any of its layers is active. ^/
    static boolean isPlaying(Player player) {
        AvatarAnimManager animations = manager(player);
        return animations != null && animations.isActive();
    }

    static Predicate<Player> controlsBone(String name) {
        PlayerAnimBone probe = new PlayerAnimBone(name);
        return player -> {
            try {
                AvatarAnimManager animations = manager(player);
                return animations != null && animations.isActive() && controlsBone(animations, probe);
            } catch (RuntimeException e) {
                warn(player, e);
                return false;
            }
        };
    }

    // PAL exposes the combined transform of its active layers, including modifiers, but no
    // bone mask. Try two starting poses so explicitly holding a bone at rest counts too.
    static boolean controlsBone(IAnimation animations, PlayerAnimBone probe) {
        return changesPose(animations, probe, 0.125F) || changesPose(animations, probe, 0F);
    }

    private static boolean changesPose(IAnimation animations, PlayerAnimBone probe, float value) {
        float scale = 1F + value;
        probe.position.set(value);
        probe.rotation.set(value);
        probe.scale.set(scale);
        animations.get3DTransform(probe);
        return !probe.position.equals(value, value, value) || !probe.rotation.equals(value, value, value)
                || !probe.scale.equals(scale, scale, scale);
    }

    /^*
     * Has PAL work out the player's animation for this frame now, which it does only as the player
     * is submitted, after Mo' Bends animated it: the pose the player model is given until then is
     * the last frame's. PAL keeps what it worked out for the frame's time, so its own call
     * then does nothing more.
     ^/
    static void sample(Player player) {
        try {
            AvatarAnimManager animations = manager(player);
            if (animations != null && animations.isActive()) {
                animations.handleAnimations(animations.getTickDelta(), false, false);
            }
        } catch (RuntimeException e) {
            warn(player, e);
        }
    }

    // Sampling now happens before the vanilla pose reader's own guard around other mods.
    private static void warn(Player player, RuntimeException e) {
        if (!warned) {
            warned = true;
            MoBends.LOGGER.warn("Could not read the Player Animation Library pose for {}", player, e);
        }
    }

    private static AvatarAnimManager manager(Player player) {
        try {
            return PlayerAnimationAccess.getPlayerAnimManager(player);
        } catch (IllegalArgumentException e) {
            // A player PAL doesn't animate (one the client doesn't draw).
            return null;
        }
    }
}
*///?}
