package goblinbob.mobends.lab;

import goblinbob.mobends.core.definition.BonePivots;
import goblinbob.mobends.core.definition.BoxSplitter;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/** A bone can hang from a split bone's segment: it sits where it turns, relative to the segment. */
public class BonePivotsTest
{
    @Test
    void aBoneHangsFromTheForearm()
    {
        // The player's right arm: 4 x 12 x 4 at (-3, -2, -2), turning at (-5, 2, 0), split at the
        // elbow, which hinges at the back.
        float[] min = { -3, -2, -2 };
        float[] max = { 1, 10, 2 };
        List<BoxSplitter.Segment> pieces = BoxSplitter.split(min, max, new float[6][4], 1, new float[] { 0.5F }, 2, 1, false);
        Map<String, float[]> positions = new HashMap<>();
        positions.put("rightForeArm", pieces.get(1).pivot);

        BonePivots pivots = new BonePivots();
        pivots.put("body", new float[] { 0, 0, 0 });
        pivots.put("rightArm", new float[] { -5, 2, 0 });
        pivots.putSegments("rightArm", Collections.singletonList("rightForeArm"), positions);

        assertArrayEquals(new float[] { -5, 6, 2 }, pivots.of("rightForeArm"), 1e-6F);
        // A wrist, declared with "parent": "rightForeArm" and "pivot": [-5, 12, 0].
        assertArrayEquals(new float[] { 0, 6, -2 }, pivots.relativeTo("rightForeArm", new float[] { -5, 12, 0 }), 1e-6F);
        // With "position": [0, 6, -2] instead, it turns at the same point.
        assertArrayEquals(new float[] { -5, 12, 0 }, pivots.from("rightForeArm", new float[] { 0, 6, -2 }), 1e-6F);
    }

    @Test
    void eachSegmentTurnsFromTheOneBeforeIt()
    {
        Map<String, float[]> positions = new HashMap<>();
        positions.put("tail1", new float[] { 0, 0, 3 });
        positions.put("tail2", new float[] { 0, 1, 3 });

        BonePivots pivots = new BonePivots();
        pivots.put("tail", new float[] { 0, 10, 8 });
        pivots.putSegments("tail", Arrays.asList("tail1", "tail2"), positions);

        assertArrayEquals(new float[] { 0, 10, 11 }, pivots.of("tail1"), 1e-6F);
        assertArrayEquals(new float[] { 0, 11, 14 }, pivots.of("tail2"), 1e-6F);
    }
}
