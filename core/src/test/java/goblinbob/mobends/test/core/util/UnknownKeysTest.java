package goblinbob.mobends.test.core.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import goblinbob.mobends.core.animation.keyframe.KeyframeAnimation;
import goblinbob.mobends.core.kumo.option.OptionTemplate;
import goblinbob.mobends.core.util.UnknownKeys;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;

/** {@link UnknownKeys}: what Gson skips in a file, and nothing it reads. */
public class UnknownKeysTest
{

    static class Part
    {
        String name;
        Part[] parts;
    }

    static class Checked
    {
        int read;
    }

    static class Base
    {
        List<Part> list;
    }

    static class Example extends Base
    {
        static int shared;
        transient int computed;
        @SerializedName("@when")
        JsonElement when;
        Map<String, Part> byName;
        Map<String, OptionTemplate> options;
        Checked checked;
    }

    private static List<String> find(String json, Class<?> type, Collection<String> alsoTaken)
    {
        return UnknownKeys.find(new JsonParser().parse(json.replace('\'', '"')).getAsJsonObject(), type, alsoTaken,
                Collections.<Class<?>>singleton(Checked.class));
    }

    private static List<String> find(String json)
    {
        return find(json, Example.class, Collections.<String>emptyList());
    }

    @Test
    public void namesWhereAKeyIs()
    {
        assertEquals(Arrays.asList("lsit", "list[1].nmae", "list[1].parts[0].x", "byName.head.y"),
                find("{'lsit': 1, 'list': [{'name': 'a'}, {'nmae': 'b', 'parts': [{'x': 1}]}], 'byName': {'head': {'y': 1}}}"));
    }

    @Test
    public void fieldsGsonLeavesOutAreNoKeys()
    {
        assertEquals(Arrays.asList("shared", "computed", "when"), find("{'shared': 1, 'computed': 1, 'when': true}"));
    }

    @Test
    public void whatSomethingElseReadsIsFine()
    {
        assertEquals(Collections.emptyList(), find("{'@comment': 'x', '@when': {'core:any': 1}, 'list': [{'@comment': 'x'}],"
                + " 'options': {'o': {'nope': 1}}, 'checked': {'nope': 1}}"));
        assertEquals(Collections.singletonList("other"), find("{'extends': 'x', 'other': 1}", Example.class, Collections.singleton("extends")));
    }

    @Test
    public void aValueOfAnotherShapeIsGsonsToRefuse()
    {
        assertEquals(Collections.emptyList(), find("{'list': {'a': 1}, 'byName': [1], 'checked': 3, 'options': null}"));
    }

    @Test
    public void aClipsKeys()
    {
        assertEquals(Arrays.asList("lenght", "bones.head.keyframes[0].rotatoin"),
                find("{'formatVersion': 2, 'duration': 1, 'lenght': 1, 'bones': {'head': {'keyframes': [{'rotatoin': [0, 0, 0, 1]}]}}}",
                        KeyframeAnimation.class, Collections.<String>emptyList()));
    }

}
