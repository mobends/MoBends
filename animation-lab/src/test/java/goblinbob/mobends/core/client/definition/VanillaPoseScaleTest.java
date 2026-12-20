package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.math.vector.Vec3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VanillaPoseScaleTest
{
    private static final float EPSILON = 1e-5F;
    private static final float QUARTER = (float) Math.PI / 2;
    private final VanillaPoseScale scales = new VanillaPoseScale();

    @Test
    void aPartAtItsRestScaleDoesNotMoveAnOffsetPivot()
    {
        float[] rest = {0, 0, 0, 0, 0, 0, 2, 0.5F, 3};
        Matrix4f frame = new Matrix4f();
        Vector3f scale = new Vector3f(1);
        scales.applyPart(frame, new Quaternionf(), scale, 2, 0.5F, 3, rest);
        assertVector(1, 1, 1, scale);
        assertVector(2, 12, 4, frame.transformPosition(new Vector3f(2, 12, 4)));

        scales.applyPart(frame, new Quaternionf(), scale, 1, 1, 3, rest);
        assertVector(0.5F, 2, 1, scale);
        assertVector(1, 24, 4, frame.transformPosition(new Vector3f(2, 12, 4)));
    }

    @Test
    void aTurnedChildInheritsItsParentsScaleOnce()
    {
        float[] rest = {0, 0, 0, 0, 0, 0, 1, 1, 1};
        Matrix4f frame = new Matrix4f();
        Vector3f scale = new Vector3f(1);
        scales.applyPart(frame, new Quaternionf(), scale, 2, 3, 4, rest);
        Quaternionf turn = new Quaternionf().rotationZ(QUARTER);
        Vector3f inherited = scales.alongAxes(turn, scale, new Vector3f());
        assertVector(3, 2, 4, inherited);
        frame.translate(2, 1, 0).rotate(turn);
        scales.applyPart(frame, turn, scale, 0.5F, 2, 1, rest);
        assertVector(1.5F, 4, 4, scale);
        assertVector(4, 4.5F, 0, frame.transformPosition(new Vector3f(1, 0, 0)));

        Vec3f local = new Vec3f();
        VanillaPoseScale.localScale(scale, inherited, local);
        assertVector(0.5F, 2, 1, local);
    }

    @Test
    void aCollapsedOrMirroredParentKeepsTheOtherAxesIndependent()
    {
        Vector3f parent = new Vector3f(0, -2, 3);
        Vector3f inherited = scales.alongAxes(new Quaternionf().rotationZ(-QUARTER), parent, new Vector3f());
        assertVector(-2, 0, 3, inherited);
        Vec3f local = new Vec3f();
        VanillaPoseScale.localScale(new Vector3f(1, 2, 6), inherited, local);
        assertVector(-0.5F, 1, 2, local);
        VanillaPoseScale.localOffset(new Vector3f(7, -6, 12), parent, new Vec3f(2, 1, 1), local);
        assertVector(0, 2, 3, local);
    }

    @Test
    void crossingFortyFiveDegreesDoesNotSwapUnequalScalesInOneFrame()
    {
        Vector3f parent = new Vector3f(1, 3, 2);
        for (float angle : new float[] {QUARTER / 2 - 1e-6F, QUARTER / 2, QUARTER / 2 + 1e-6F})
        {
            Vector3f scale = scales.alongAxes(new Quaternionf().rotationZ(angle), parent, new Vector3f());
            float diagonal = (float) Math.sqrt(5);
            assertVector(diagonal, diagonal, 2, scale);
        }
    }

    private static void assertVector(float x, float y, float z, Vec3f actual)
    {
        assertEquals(x, actual.x, EPSILON);
        assertEquals(y, actual.y, EPSILON);
        assertEquals(z, actual.z, EPSILON);
    }

    private static void assertVector(float x, float y, float z, Vector3f actual)
    {
        assertEquals(x, actual.x, EPSILON);
        assertEquals(y, actual.y, EPSILON);
        assertEquals(z, actual.z, EPSILON);
    }
}
