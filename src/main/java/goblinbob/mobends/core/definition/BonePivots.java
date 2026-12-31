package goblinbob.mobends.core.definition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where each bone of a model turns, in model units, as its parts are built: a bone's position is
 * where it turns, relative to where its parent does. A split bone's segments are bones too (a
 * bone can hang from the forearm), each turning where its cut puts it, from the segment before it.
 */
public final class BonePivots
{
    private final Map<String, float[]> pivots = new HashMap<>();

    /** Where {@code bone} turns in the model; null for a bone not recorded (yet). */
    public float[] of(String bone)
    {
        return pivots.get(bone);
    }

    public void put(String bone, float[] pivot)
    {
        pivots.put(bone, pivot);
    }

    /**
     * Records the segments {@code names} of {@code bone}, each where its {@code position} puts it
     * from the one before it (the first from the bone).
     */
    public void putSegments(String bone, List<String> names, Map<String, float[]> positions)
    {
        float[] previous = pivots.get(bone);
        for (String name : names)
        {
            float[] position = positions.get(name);
            float[] pivot = position == null ? previous.clone() : add(previous, position);
            pivots.put(name, pivot);
            previous = pivot;
        }
    }

    /** Where {@code pivot} is relative to where {@code parent} turns. */
    public float[] relativeTo(String parent, float[] pivot)
    {
        return subtract(pivot, pivots.get(parent));
    }

    /** Where {@code position}, relative to where {@code parent} turns, is in the model. */
    public float[] from(String parent, float[] position)
    {
        return add(pivots.get(parent), position);
    }

    private static float[] add(float[] a, float[] b)
    {
        return new float[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    private static float[] subtract(float[] a, float[] b)
    {
        return new float[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }
}
