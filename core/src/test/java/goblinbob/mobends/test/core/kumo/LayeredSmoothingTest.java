package goblinbob.mobends.test.core.kumo;

import goblinbob.mobends.core.kumo.state.KumoAnimatorState;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A layer's smoothed write over what a lower layer writes of the same bone: it glides from frame
 * to frame. An unsmoothed write below is applied as is, not snapped, so it doesn't restart the glide.
 */
public class LayeredSmoothingTest
{

    /**
     * A lower layer that poses {@code lower}, and one above that switches on {@code GO} from
     * nothing to a node that enters with {@code enter} and poses {@code pose}.
     */
    private static KumoAnimatorState animator(String lower, String enter, String pose) throws MalformedKumoTemplateException
    {
        return TestSubject.instance(("{'formatVersion': 2, 'layers': [{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [" + lower + "]}}}}, "
                + "{'defaultOnEntry': 'off', 'select': [{'when': 'GO', 'then': 'on'}, {'then': 'off'}], 'nodes': {'off': {'core:fallthrough': {}}, "
                + "'on': {'core:pose': {'enterPose': [" + enter + "], 'pose': [" + pose + "]}}}}]}")
                .replace('\'', '"'));
    }

    /** What a test reads after each frame. */
    private interface Reading
    {
        float read(TestSubject subject);
    }

    /** One frame with {@code GO} off, then {@code frames} frames of one tick with it on, read after each. */
    private static float[] run(KumoAnimatorState animator, TestSubject subject, int frames, Reading reading) throws MalformedKumoTemplateException
    {
        subject.states.put("GO", false);
        animator.update(subject, 1F);
        subject.root.update(1F);
        subject.updateOffsets(1F);
        subject.states.put("GO", true);
        float[] values = new float[frames];
        for (int i = 0; i < frames; i++)
        {
            animator.update(subject, 1F);
            subject.root.update(1F);
            subject.updateOffsets(1F);
            values[i] = reading.read(subject);
        }
        return values;
    }

    private static void assertGlides(float from, float[] values)
    {
        float previous = from;
        for (float value : values)
        {
            assertTrue("glides down from " + previous + ", got " + value, value < previous && value > 0F);
            previous = value;
        }
    }

    private static final String ROOT_ENTER = "{'core:translate': {'bone': 'root', 'x': 16}, '@space': 'override'}";
    private static final String ROOT_POSE = "{'core:translate': {'bone': 'root', 'x': 0, 'y': 0, 'z': 16}, '@space': 'override', '@smoothing': {'root': {'position': 20}}}";

    @Test
    public void aSmoothedVectorGlidesOverAnUnsmoothedOneBelow() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'root', 'x': 0, 'y': 0, 'z': 16}, '@space': 'override'}",
                ROOT_ENTER, ROOT_POSE);
        TestSubject subject = new TestSubject("arm");

        float[] x = run(animator, subject, 4, s -> s.root.position.getX());
        assertGlides(16F, x);
    }

    @Test
    public void itGlidesAsOverALowerWriteSmoothedAtOnce() throws MalformedKumoTemplateException
    {
        String pose = "{'core:translate': {'bone': 'root', 'x': 0, 'y': 0, 'z': 16}, '@space': 'override'%s}";
        float[] unsmoothed = run(animator(String.format(pose, ""), ROOT_ENTER, ROOT_POSE), new TestSubject("arm"), 4,
                s -> s.root.position.getX());
        float[] atOnce = run(animator(String.format(pose, ", '@smoothing': {'root': {'position': 0}}"), ROOT_ENTER, ROOT_POSE),
                new TestSubject("arm"), 4, s -> s.root.position.getX());

        for (int i = 0; i < unsmoothed.length; i++)
        {
            assertEquals("frame " + i, atOnce[i], unsmoothed[i], 1e-4F);
        }
    }

    @Test
    public void aSnapBelowStillRestartsTheGlide() throws MalformedKumoTemplateException
    {
        // A lower layer that snaps the bone every frame: the glide above starts from the snap each time.
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'root', 'x': 8}, '@space': 'override', '@snap': true}",
                ROOT_ENTER, ROOT_POSE);
        TestSubject subject = new TestSubject("arm");

        run(animator, subject, 3, s -> s.root.position.getX());
        assertEquals(8F, subject.root.position.start.x, 1e-4F);
    }

    @Test
    public void aSmoothedOffsetGlidesOverAnUnsmoothedOneBelow() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'arm', 'y': 0}, '@space': 'override'}",
                "{'core:translate': {'bone': 'arm', 'y': 16}, '@space': 'override'}",
                "{'core:translate': {'bone': 'arm', 'y': 0}, '@space': 'override', '@smoothing': {'arm': {'position': 20}}}");
        TestSubject subject = new TestSubject("arm");

        float[] y = run(animator, subject, 4, s -> s.offsets.get("arm").y);
        assertGlides(16F, y);
    }

}
