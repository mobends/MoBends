package goblinbob.mobends.test.core.kumo;

import goblinbob.mobends.core.kumo.state.KumoAnimatorState;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * A layer's smoothing stays in that layer: what a layer writes in full gets the smoothing it gives
 * it, or the bone's base smoothing, not what a layer beneath smoothed the bone by. A relative write
 * builds on what is beneath, its smoothing too, and a layer fading out smooths as the layers below.
 */
public class LayerLocalSmoothingTest
{

    /** The head turned 90 degrees and moved 8 along X below, smoothed by 10 ticks, and {@code upper} above. */
    private static final String LOWER = "{'core:rotate': {'bone': 'head', 'axis': 'x', 'angle': 90}, '@space': 'override', '@smoothing': {'head': 10}}, "
            + "{'core:translate': {'bone': 'head', 'x': 8}, '@space': 'override', '@smoothing': {'head': 10}}";

    private static KumoAnimatorState animator(String upper) throws MalformedKumoTemplateException
    {
        return animator(upper, "");
    }

    private static KumoAnimatorState animator(String upper, String upperLayerKeys) throws MalformedKumoTemplateException
    {
        return TestSubject.instance(("{'formatVersion': 2, 'layers': [{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [" + LOWER + "]}}}}, "
                + "{" + upperLayerKeys + "'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'pose': [" + upper + "]}}}}]}")
                .replace('\'', '"'));
    }

    private static float headSmoothing(KumoAnimatorState animator, TestSubject subject) throws MalformedKumoTemplateException
    {
        animator.update(subject, 1F);
        return subject.bones.get("head").getSmoothing();
    }

    @Test
    public void aRotationALayerOverridesGetsTheBasesmoothingNotTheLayerBeneaths() throws MalformedKumoTemplateException
    {
        TestSubject subject = new TestSubject("head");
        float smoothing = headSmoothing(animator("{'core:rotate': {'bone': 'head', 'axis': 'y', 'angle': 45}, '@space': 'override'}"), subject);

        assertEquals(subject.bones.get("head").getBaseSmoothing(), smoothing, 0F);
    }

    @Test
    public void aRotationALayerOverridesWithItsOwnSmoothingGetsThat() throws MalformedKumoTemplateException
    {
        TestSubject subject = new TestSubject("head");
        float smoothing = headSmoothing(animator("{'core:rotate': {'bone': 'head', 'axis': 'y', 'angle': 45}, '@space': 'override', '@smoothing': {'head': 4}}"), subject);

        assertEquals(4F, smoothing, 0F);
    }

    @Test
    public void aRelativeRotationBuildsOnTheSmoothingBeneath() throws MalformedKumoTemplateException
    {
        TestSubject subject = new TestSubject("head");
        float smoothing = headSmoothing(animator("{'core:rotate': {'bone': 'head', 'axis': 'y', 'angle': 45}, '@space': 'pre'}"), subject);

        assertEquals(10F, smoothing, 0F);
    }

    @Test
    public void anOffsetALayerOverridesIsAppliedAsIsWithoutABaseSmoothing() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'head', 'x': 4}, '@space': 'override'}");
        TestSubject subject = new TestSubject("head");

        animator.update(subject, 1F);
        subject.updateOffsets(1F);

        assertEquals(4F, subject.offsets.get("head").x, 1e-6F);
    }

    @Test
    public void aLayerFadingOutSmoothsAsTheLayersBelow() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:rotate': {'bone': 'head', 'axis': 'y', 'angle': 45}, '@space': 'override'}", "'@when': 'GO', '@fade': 4, ");
        TestSubject subject = new TestSubject("head");

        subject.states.put("GO", true);
        for (int i = 0; i < 6; i++)
        {
            animator.update(subject, 1F);
        }
        assertEquals("faded in: its own (none)", subject.bones.get("head").getBaseSmoothing(), subject.bones.get("head").getSmoothing(), 0F);

        subject.states.put("GO", false);
        animator.update(subject, 1F);
        assertEquals("fading out: the layer beneath's", 10F, subject.bones.get("head").getSmoothing(), 0F);
    }

}
