package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.math.vector.Vec3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Scale along a vanilla part chain and relative to the parent in the bent model. */
final class VanillaPoseScale {
    private final Vector3f axis = new Vector3f();

    /** Use the same change from rest for the pivot and the boxes, including on 26.x models built at a non-unit scale. */
    void applyPart(Matrix4f frame, Quaternionf turn, Vector3f scale, float x, float y, float z, float[] rest) {
        x = ratio(x, rest[6]);
        y = ratio(y, rest[7]);
        z = ratio(z, rest[8]);
        if (x != 1 || y != 1 || z != 1) {
            frame.scale(x, y, z);
        }
        alongAxes(turn, scale, scale).mul(x, y, z);
    }

    /** The lengths of the turned axes after scaling. Exact for quarter turns, continuous for positive scales. */
    Vector3f alongAxes(Quaternionf turn, Vector3f scale, Vector3f dest) {
        if (scale.x == scale.y && scale.y == scale.z) {
            return dest.set(scale);
        }
        // Read all three before writing, as the scale of a chain is accumulated in place.
        float x = alongAxis(turn, scale, 1, 0, 0);
        float y = alongAxis(turn, scale, 0, 1, 0);
        float z = alongAxis(turn, scale, 0, 0, 1);
        return dest.set(x, y, z);
    }

    private float alongAxis(Quaternionf turn, Vector3f scale, float x, float y, float z) {
        turn.transform(axis.set(x, y, z));
        int dominant = axis.maxComponent();
        float nearest = scale.get(dominant);
        // Keep a collapsed axis exactly zero despite rounding in a quarter turn.
        if (Math.abs(axis.get(dominant)) >= 1F - 1e-6F) {
            return nearest;
        }
        // A diagonal scale can't express shear. Keep the mirror sign of the nearest axis.
        return Math.copySign(axis.mul(scale).length(), nearest);
    }

    static void localScale(Vector3f frame, Vector3f parent, Vec3f dest) {
        dest.set(ratio(frame.x, parent.x), ratio(frame.y, parent.y), ratio(frame.z, parent.z));
    }

    static void localOffset(Vector3f delta, Vector3f parent, Vec3f position, Vec3f dest) {
        // On an axis the parent has collapsed, leave the child at rest.
        dest.set(parent.x == 0 ? 0 : delta.x / parent.x - position.x,
                parent.y == 0 ? 0 : delta.y / parent.y - position.y,
                parent.z == 0 ? 0 : delta.z / parent.z - position.z);
    }

    private static float ratio(float scale, float rest) {
        return rest == 0 ? 1 : scale / rest;
    }
}
