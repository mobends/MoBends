package goblinbob.mobends.core.compat;

import java.util.Collections;
import java.util.Set;

/**
 * What the shared assets ({@code assets/mobends/bends/}, copied from {@code main} as they are, see
 * CONTRIBUTING.md) name that 1.8.9 has under another name, or doesn't have at all. The assets are
 * never edited to fit 1.8.9: they're read through this instead.
 */
public final class SharedAssets
{

    /** Layers a model definition can name that 1.8.9 has nothing to draw with (there's no elytra). */
    private static final Set<String> MISSING_LAYERS = Collections.singleton("mobends:elytra");

    private SharedAssets()
    {
    }

    /** Whether the layer is one 1.8.9 doesn't have, so a definition naming it leaves it out without a warning. */
    public static boolean isMissingLayer(String id)
    {
        return MISSING_LAYERS.contains(id);
    }

}
