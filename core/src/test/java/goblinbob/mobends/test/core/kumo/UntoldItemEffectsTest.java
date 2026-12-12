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
 * gets its {@code @smoothing} as before items said what they write: on a part's rotation, not its
 * offset, and on what {@link ItemEffects#writes} says of an entity bone. One that does say gets it
 * on what it writes.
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

    private static ItemEffects effects(Skeleton skeleton, String bone) throws MalformedKumoTemplateException
    {
        SmoothingTemplate smoothing = new SmoothingTemplate();
        smoothing.entries.put(bone, new float[] { 5, 5, 5 });
        return new ItemEffects(ExpressionScope.root(new VariableTable()), skeleton, smoothing, Collections.emptyMap(), false);
    }

    @Test
    public void anItemThatNeverSaysWhatItWritesSmoothsAPartsRotationAlone() throws MalformedKumoTemplateException
    {
        Skeleton skeleton = new Skeleton();
        int head = skeleton.indexOf("head");
        ItemEffects effects = effects(skeleton, "head");
        Pose pose = posedHead(skeleton, head);

        effects.apply(pose, new int[] { head }, null);

        assertEquals(5F, pose.get(head).smoothing, 0F);
        assertTrue("the offset unsmoothed: " + pose.get(head).offsetSmoothing.x, Float.isNaN(pose.get(head).offsetSmoothing.x));
    }

    @Test
    public void anItemThatNeverSaysWhatItWritesStillSaysWhatItWritesOfTheRoot() throws MalformedKumoTemplateException
    {
        Skeleton skeleton = new Skeleton();
        int root = skeleton.indexOf("root");
        ItemEffects effects = effects(skeleton, "root");
        effects.writes(root, false, true);
        Pose pose = new Pose(skeleton);
        pose.composeRotation(root, new Quaternion(), Pose.Space.OVERRIDE);
        pose.composeVector(root, 0, 1, 0, Pose.Space.OVERRIDE);

        effects.apply(pose, new int[] { root }, null);

        assertTrue("the rotation unsmoothed: " + pose.get(root).smoothing, Float.isNaN(pose.get(root).smoothing));
        assertEquals(5F, pose.get(root).vectorSmoothing.y, 0F);
    }

    @Test
    public void anItemThatSaysItWritesTheRotationSmoothsThatAlone() throws MalformedKumoTemplateException
    {
        Skeleton skeleton = new Skeleton();
        int head = skeleton.indexOf("head");
        ItemEffects effects = effects(skeleton, "head");
        effects.writes(head, true, false);
        effects.requireWritten("the test's item");
        Pose pose = posedHead(skeleton, head);

        effects.apply(pose, new int[] { head }, null);

        assertEquals(5F, pose.get(head).smoothing, 0F);
        assertTrue("the offset unsmoothed: " + pose.get(head).offsetSmoothing.x, Float.isNaN(pose.get(head).offsetSmoothing.x));
    }

}
