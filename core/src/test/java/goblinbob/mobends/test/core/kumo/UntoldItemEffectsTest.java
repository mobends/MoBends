package goblinbob.mobends.test.core.kumo;

import goblinbob.mobends.core.kumo.expr.ExpressionScope;
import goblinbob.mobends.core.kumo.pose.ItemEffects;
import goblinbob.mobends.core.kumo.pose.Pose;
import goblinbob.mobends.core.kumo.pose.Skeleton;
import goblinbob.mobends.core.kumo.state.VariableTable;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import goblinbob.mobends.core.kumo.state.template.SmoothingTemplate;
import goblinbob.mobends.core.math.Quaternion;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * An item that never says what it writes (an addon's driver that makes its own {@link ItemEffects})
 * gets its {@code @smoothing} on everything of the bones it wrote, as before items said what they
 * write; one that does gets it on that alone.
 */
public class UntoldItemEffectsTest
{

    private static Pose posedHead(Skeleton skeleton, int head)
    {
        Pose pose = new Pose(skeleton);
        pose.composeRotation(head, new Quaternion(), Pose.Space.OVERRIDE);
        pose.composeOffset(head, 1, 0, 0, Pose.Space.OVERRIDE);
        return pose;
    }

    private static ItemEffects effects(Skeleton skeleton) throws MalformedKumoTemplateException
    {
        SmoothingTemplate smoothing = new SmoothingTemplate();
        smoothing.entries.put("head", new float[] { 5, 5, 5 });
        return new ItemEffects(ExpressionScope.root(new VariableTable()), skeleton, smoothing, Collections.emptyMap(), false);
    }

    @Test
    public void anItemThatNeverSaysWhatItWritesSmoothsBothChannels() throws MalformedKumoTemplateException
    {
        Skeleton skeleton = new Skeleton();
        int head = skeleton.indexOf("head");
        ItemEffects effects = effects(skeleton);
        Pose pose = posedHead(skeleton, head);

        effects.apply(pose, new int[] { head }, null);

        assertEquals(5F, pose.get(head).smoothing, 0F);
        assertEquals(5F, pose.get(head).offsetSmoothing.x, 0F);
    }

    @Test
    public void anItemThatSaysItWritesTheRotationSmoothsThatAlone() throws MalformedKumoTemplateException
    {
        Skeleton skeleton = new Skeleton();
        int head = skeleton.indexOf("head");
        ItemEffects effects = effects(skeleton);
        effects.writes(head, true, false);
        effects.requireWritten("the test's item");
        Pose pose = posedHead(skeleton, head);

        effects.apply(pose, new int[] { head }, null);

        assertEquals(5F, pose.get(head).smoothing, 0F);
        assertTrue("the offset unsmoothed: " + pose.get(head).offsetSmoothing.x, Float.isNaN(pose.get(head).offsetSmoothing.x));
    }

}
