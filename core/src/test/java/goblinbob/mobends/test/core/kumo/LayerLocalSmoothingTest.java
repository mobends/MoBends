package goblinbob.mobends.test.core.kumo;

import goblinbob.mobends.core.kumo.state.KumoAnimatorState;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
        return animator(upper, upperLayerKeys, "");
    }

    private static KumoAnimatorState animator(String upper, String upperLayerKeys, String upperNodeKeys) throws MalformedKumoTemplateException
    {
        return TestSubject.instance(("{'formatVersion': 2, 'layers': [{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [" + LOWER + "]}}}}, "
                + "{" + upperLayerKeys + "'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {" + upperNodeKeys + "'pose': [" + upper + "]}}}}]}")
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
    public void aRotationALayerOverridesGlidesOverASnapBeneath() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = TestSubject.instance(("{'formatVersion': 2, 'layers': ["
                + "{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': [{'core:rotate': {'bone': 'head', 'axis': 'x', 'angle': 90}, '@space': 'override', '@snap': true}]}}}}, "
                + "{'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'pose': [{'core:rotate': {'bone': 'head', 'axis': 'y', 'angle': 45}, '@space': 'override', '@smoothing': {'head': 4}}]}}}}]}")
                .replace('\'', '"'));
        TestSubject subject = new TestSubject("head");
        animator.update(subject, 1F);

        assertEquals("the head eases towards the turn above, not snapped to it", 1F, subject.bones.get("head").getSmooth().w, 1e-6F);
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

    @Test
    public void anAxisAnOverrideLeavesOutKeepsTheSmoothingBeneath() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = animator("{'core:translate': {'bone': 'head', 'y': 2}, '@space': 'override'}");
        TestSubject subject = new TestSubject("head");

        animator.update(subject, 1F);
        subject.updateOffsets(1F);

        assertTrue("x eases towards 8 as the layer beneath smooths it: " + subject.offsets.get("head").x, subject.offsets.get("head").x < 7F);
        assertEquals("y is the layer's own, applied as is", 2F, subject.offsets.get("head").y, 1e-6F);
    }

    @Test
    public void aNodesSmoothingLeavesAChannelItDoesntWriteToTheLayerThatDoes() throws MalformedKumoTemplateException
    {
        // The node moves the head but doesn't turn it: its rotation smoothing has nothing to smooth.
        TestSubject subject = new TestSubject("head");
        float smoothing = headSmoothing(animator("{'core:translate': {'bone': 'head', 'y': 2}, '@space': 'override'}", "",
                "'smoothing': {'head': {'rotation': 4}}, "), subject);

        assertEquals(10F, smoothing, 0F);
    }

    @Test
    public void aNodesDefaultSmoothingLeavesTheRootsTurnToTheLayerThatTurnsIt() throws MalformedKumoTemplateException
    {
        // Beneath, the root is turned and moved, both eased by 10; the node only moves it, its
        // default smoothing 4.
        KumoAnimatorState animator = TestSubject.instance(("{'formatVersion': 2, 'layers': ["
                + "{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': ["
                + "{'core:rotate': {'bone': 'root', 'axis': 'y', 'angle': 90}, '@space': 'override', '@smoothing': {'root': 10}}, "
                + "{'core:translate': {'bone': 'root', 'y': 4}, '@space': 'override', '@smoothing': {'root': 10}}]}}}}, "
                + "{'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'smoothing': 4, 'pose': ["
                + "{'core:translate': {'bone': 'root', 'y': 2}, '@space': 'override'}]}}}}]}").replace('\'', '"'));
        TestSubject subject = new TestSubject("head");
        animator.update(subject, 1F);

        assertEquals("the turn, the layer beneath's", 10F, subject.root.rotation.getSmoothing(), 0F);
        assertEquals("the position, the node's", 4F, subject.root.position.smoothing.y, 0F);
    }

    @Test
    public void aNodesDefaultSmoothingLeavesTheRootsPositionToTheLayerThatMovesIt() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = TestSubject.instance(("{'formatVersion': 2, 'layers': ["
                + "{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': ["
                + "{'core:rotate': {'bone': 'root', 'axis': 'y', 'angle': 90}, '@space': 'override', '@smoothing': {'root': 10}}, "
                + "{'core:translate': {'bone': 'root', 'y': 4}, '@space': 'override', '@smoothing': {'root': 10}}]}}}}, "
                + "{'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'smoothing': {'@default': 4}, 'pose': ["
                + "{'core:rotate': {'bone': 'root', 'axis': 'y', 'angle': 45}, '@space': 'override'}]}}}}]}").replace('\'', '"'));
        TestSubject subject = new TestSubject("head");
        animator.update(subject, 1F);

        assertEquals("the turn, the node's", 4F, subject.root.rotation.getSmoothing(), 0F);
        assertEquals("the position, the layer beneath's", 10F, subject.root.position.smoothing.y, 0F);
    }

    @Test
    public void aLayersSmoothingLeavesTheRootsTurnToTheLayerThatTurnsIt() throws MalformedKumoTemplateException
    {
        KumoAnimatorState animator = TestSubject.instance(("{'formatVersion': 2, 'layers': ["
                + "{'defaultOnEntry': 'a', 'nodes': {'a': {'core:pose': {'pose': ["
                + "{'core:rotate': {'bone': 'root', 'axis': 'y', 'angle': 90}, '@space': 'override', '@smoothing': {'root': 10}}, "
                + "{'core:translate': {'bone': 'root', 'y': 4}, '@space': 'override', '@smoothing': {'root': 10}}]}}}}, "
                + "{'smoothing': 4, 'defaultOnEntry': 'b', 'nodes': {'b': {'core:pose': {'pose': ["
                + "{'core:translate': {'bone': 'root', 'y': 2}, '@space': 'override'}]}}}}]}").replace('\'', '"'));
        TestSubject subject = new TestSubject("head");
        animator.update(subject, 1F);

        assertEquals("the turn, the layer beneath's", 10F, subject.root.rotation.getSmoothing(), 0F);
        assertEquals("the position, the layer's", 4F, subject.root.position.smoothing.y, 0F);
    }

}
