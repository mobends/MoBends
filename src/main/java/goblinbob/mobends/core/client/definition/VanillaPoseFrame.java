package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.math.vector.Vec3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;

/** The root pose that puts the bent draw in vanilla's frame. Reused across renders of one entity. */
final class VanillaPoseFrame {
    final Quaternion rotation = new Quaternion();
    final Vec3f position = new Vec3f();
    private final Matrix4f root = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final Quaternionf turn = new Quaternionf();

    void solve(Matrix4fc vanilla, Matrix4fc bent, float yawDegrees, float swimmingDrop, float sneakOffset,
               float modelDrop, float rootScale) {
        // The model's rest transform cancels except for its Y scale, already included in modelDrop.
        float yaw = (float) Math.toRadians(yawDegrees);
        root.translation(0, swimmingDrop, 0)
                .rotateY(yaw)
                .mul(vanilla)
                .translate(0, -modelDrop, 0)
                .mul(bent.invertAffine(inverse))
                .rotateY(-yaw)
                .translate(0, -sneakOffset, 0);
        // Keep a collapsed renderer or a zero child scale from feeding NaNs into root smoothing.
        if (!root.isFinite() || rootScale == 0) {
            rotation.setIdentity();
            position.set(0, 0, 0);
            return;
        }
        root.getNormalizedRotation(turn).normalize();
        rotation.set(turn.x, turn.y, turn.z, turn.w);
        position.set(root.m30() / rootScale, root.m31() / rootScale, root.m32() / rootScale);
    }
}
