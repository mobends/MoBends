package goblinbob.mobends.core.client;

import goblinbob.mobends.core.network.ResourcePackPolicy;

/** LAB SHIM. As in singleplayer, every type file is allowed. */
public final class AnimationPolicy {
    public static final AnimationPolicy INSTANCE = new AnimationPolicy();

    public ResourcePackPolicy current() {
        return ResourcePackPolicy.ALLOW;
    }
}
