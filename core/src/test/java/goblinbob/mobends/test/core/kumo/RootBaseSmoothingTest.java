package goblinbob.mobends.test.core.kumo;

import goblinbob.mobends.core.kumo.state.KumoAnimatorState;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;

/**
 * The base smoothing of {@code root}'s position (the model definition's {@code smoothing}): what the
 * position gets in a frame where nothing in the animator smooths it. Without one, it's applied as is.
 */
public class RootBaseSmoothingTest
{

    /** A root track of root motion alone. */
    private static final String MOTION_CLIP = "{'bones': {'root': {'keyframes': [{'position': [0, 4, 0]}]}}}";

    private static KumoAnimatorState animator(String pose) throws MalformedKumoTemplateException
    {
        return TestSubject.instance(("{'formatVersion': 2, 'layers': [{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [" + pose + "]}}}}]}").replace('\'', '"'),
                Collections.singletonMap("clip", MOTION_CLIP.replace('\'', '"')));
    }

    /** A layer that eases the root over ten ticks, and one above that moves it with no smoothing. */
    private static KumoAnimatorState layered() throws MalformedKumoTemplateException
    {
        return TestSubject.instance(("{'formatVersion': 2, 'layers': ["
                + "{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [{'core:translate': {'bone': 'root', 'x': 4}, '@space': 'override', '@smoothing': {'root': 10}}]}}}}, "
                + "{'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'pose': [{'core:translate': {'bone': 'root', 'x': 10}, '@space': 'override'}]}}}}]}").replace('\'', '"'));
    }

    /** A subject whose root position has a base smoothing of {@code ticks} on every axis. */
    private static TestSubject subject(float ticks)
    {
        TestSubject subject = new TestSubject("arm");
        subject.root.setBaseSmoothing(0F, ticks, ticks, ticks);
        return subject;
    }

    @Test
    public void anUnsmoothedPositionEasesOverTheBaseSmoothing() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'root', 'x': 10}, '@space': 'override'}");
        TestSubject subject = subject(10F);

        animator.update(subject, 1F);
        subject.root.update(1F);

        assertEquals(10, subject.root.position.end.x, 1e-4F);
        assertEquals("one tick of ten", 1, subject.root.position.getX(), 1e-3F);
    }

    @Test
    public void anExplicitRetargetEasesOverTheBaseSmoothing() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'root', 'x': 10}, '@space': 'override', '@vectorModes': {'root': 'retarget'}}");
        TestSubject subject = subject(10F);

        animator.update(subject, 1F);
        subject.root.update(1F);

        assertEquals("one tick of ten", 1, subject.root.position.getX(), 1e-3F);
    }

    @Test
    public void clipRootMotionEasesOverTheBaseSmoothing() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:clip': {'animationKey': 'clip'}}");
        TestSubject subject = subject(2F);

        animator.update(subject, 1F);
        subject.root.update(1F);

        assertEquals("one tick of two", 2, subject.root.position.getY(), 1e-3F);
    }

    @Test
    public void clipRootMotionWithNoSmoothingAnywhereIsAppliedAsIs() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:clip': {'animationKey': 'clip'}}");
        TestSubject subject = subject(0F);

        animator.update(subject, 1F);

        assertEquals("before any tick", 4, subject.root.position.getY(), 1e-4F);
    }

    @Test
    public void anExplicitSnapStillSnapsOverTheBaseSmoothing() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'root', 'x': 10}, '@space': 'override', '@vectorModes': {'root': 'snap'}}");
        TestSubject subject = subject(10F);

        animator.update(subject, 1F);

        assertEquals(10, subject.root.position.getX(), 1e-4F);
    }

    @Test
    public void anUnsmoothedWriteOverASmoothedLayerGetsTheBaseSmoothing() throws MalformedKumoTemplateException
    {
        TestSubject subject = subject(2F);

        layered().update(subject, 1F);
        subject.root.update(1F);

        assertEquals("one tick of two, not of the layer beneath's ten", 5, subject.root.position.getX(), 1e-3F);
    }

    @Test
    public void anUnsmoothedWriteOverASmoothedLayerIsAppliedAsIsWithoutABaseSmoothing() throws MalformedKumoTemplateException
    {
        TestSubject subject = subject(0F);

        layered().update(subject, 1F);

        assertEquals(10, subject.root.position.getX(), 1e-4F);
    }

}
