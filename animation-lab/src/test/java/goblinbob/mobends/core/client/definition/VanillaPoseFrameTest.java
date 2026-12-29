package goblinbob.mobends.core.client.definition;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class VanillaPoseFrameTest
{
    private final VanillaPoseFrame frame = new VanillaPoseFrame();

    @Test
    void swimmingRestoresTheTiltAndShiftAndCancelsTheDrop()
    {
        for (float yaw : new float[] { 0, 37, -125, 180 })
        {
            Matrix4f bent = body(yaw);
            Matrix4f vanilla = new Matrix4f(bent).rotateX(-1.3F).translate(0, -1, 0.3F);
            checkDraw(yaw, vanilla, bent, 1.22F, 0, 0, 1, 1F / 16);
        }
    }

    @Test
    void sneakingCancelsBothOffsetsInTheirOwnSpaces()
    {
        Matrix4f turns = body(70).rotateX(0.35F);
        checkDraw(70, turns, new Matrix4f(turns), 0, 5F / 16, 0.2F, 0.7F, 0.5F / 16);
    }

    @Test
    void theGolemRocksAboutItsFeet()
    {
        Matrix4f bent = body(-45);
        Matrix4f vanilla = new Matrix4f(bent).rotateZ(-0.1F);
        checkDraw(-45, vanilla, bent, 0, 0, 0, 1, 1F / 16);
    }

    @Test
    void aCollapsedFrameDoesNotPoisonTheNextPose()
    {
        Matrix4f turns = body(0);
        frame.solve(turns, new Matrix4f().scaling(0), 0, 1, 0, 0, 1);
        assertMatrix(new Matrix4f(), root(1));
        frame.solve(turns, turns, 0, 1, 0, 0, 0);
        assertMatrix(new Matrix4f(), root(1));
        checkDraw(0, turns, new Matrix4f(turns), 0, 5F / 16, 0.2F, 1, 1F / 16);
    }

    private static Matrix4f body(float yaw)
    {
        return new Matrix4f().rotationY((float) Math.toRadians(180 - yaw));
    }

    // Rebuild the draw in DefinedRenderer.transformModel's order and compare the entire transform.
    private void checkDraw(float yaw, Matrix4f vanilla, Matrix4f bent, float swim, float sneak,
                           float modelDrop, float restYScale, float rootScale)
    {
        vanilla.scale(-1, -1, 1).scale(0.9375F).translate(0, -1.501F, 0);
        bent.scale(-1, -1, 1).scale(0.9375F).translate(0, -1.501F, 0);
        Matrix4f rest = new Matrix4f().translation(0, 0.25F, 0).scale(1, restYScale, 1);
        frame.solve(vanilla, bent, yaw, swim, sneak, modelDrop * restYScale, rootScale);

        float angle = (float) Math.toRadians(yaw);
        Matrix4f drawn = new Matrix4f().rotationY(-angle).translate(0, -swim, 0)
                .mul(root(rootScale)).translate(0, sneak, 0).rotateY(angle)
                .mul(bent).mul(rest).translate(0, modelDrop, 0);
        assertMatrix(new Matrix4f(vanilla).mul(rest), drawn);
    }

    private Matrix4f root(float scale)
    {
        var p = frame.position;
        var q = frame.rotation;
        return new Matrix4f().translation(p.x * scale, p.y * scale, p.z * scale)
                .rotate(new Quaternionf(q.x, q.y, q.z, q.w));
    }

    private static void assertMatrix(Matrix4f expected, Matrix4f actual)
    {
        assertArrayEquals(expected.get(new float[16]), actual.get(new float[16]), 1e-5F);
    }
}
