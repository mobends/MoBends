package goblinbob.mobends.lab;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import goblinbob.mobends.core.animation.keyframe.KeyframeAnimation;
import goblinbob.mobends.core.definition.ModelDefinitions;
import goblinbob.mobends.core.types.EntityTypeDefinition;
import goblinbob.mobends.core.types.ExtensionDefinition;
import goblinbob.mobends.core.util.UnknownKeys;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The keys the mod skips, with a warning, in the files that aren't animators
 * (docs/guide/kumo/reference/conventions.md#unknown-keys on main).
 */
class UnknownKeysTest
{

    private static JsonObject json(String text)
    {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }

    /** The unknown keys of a file, by the folder it is in; null for one of another kind. */
    private static List<String> unknownKeys(Path file) throws IOException
    {
        String path = file.toString().replace('\\', '/');
        Class<?> type = path.contains("/bends/types/") ? EntityTypeDefinition.class
                : path.contains("/bends/extensions/") ? ExtensionDefinition.class
                : path.contains("/bends/animations/") ? KeyframeAnimation.class : null;
        boolean model = path.contains("/bends/models/");
        if (type == null && !model)
        {
            return null;
        }
        JsonObject json = JsonParser.parseString(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
        return model ? ModelDefinitions.unknownKeys(json) : UnknownKeys.find(json, type, Collections.singleton("formatVersion"), Collections.emptySet());
    }

    @Test
    void whatMoBendsShipsHasNone() throws IOException
    {
        Path repository = LabPaths.root().getParent();
        List<String> found = new ArrayList<>();
        int read = 0;
        for (String folder : new String[] {"src/main/resources/assets", "misc"})
        {
            List<Path> files;
            try (Stream<Path> all = Files.walk(repository.resolve(folder)))
            {
                files = all.filter(file -> file.toString().endsWith(".json")).collect(Collectors.toList());
            }
            for (Path file : files)
            {
                List<String> keys = unknownKeys(file);
                if (keys == null) continue;
                read++;
                for (String key : keys) found.add(repository.relativize(file) + ": " + key);
            }
        }
        assertEquals(Collections.emptyList(), found);
        assertTrue(read > 100, "read " + read + " files");
    }

    @Test
    void aModelDefinitionsAreFoundWhereverTheyAre()
    {
        assertEquals(Arrays.asList("colour", "bones[0].vanilla.prat", "childBones.head.scale", "@variants[0].renderer.sneak"),
                ModelDefinitions.unknownKeys(json("{'formatVersion': 2, 'extends': 'a:b', '@comment': 'x', 'colour': 1,"
                        + " 'bones': [{'name': 'head', 'vanilla': {'prat': 'head'}}], 'childBones': {'head': {'scale': 1}},"
                        + " '@variants': [{'@when': true, 'renderer': {'sneak': 1}}]}")));
    }

    @Test
    void whatIsReadStrictlyIsLeftToItsReader()
    {
        assertEquals(Collections.emptyList(), ModelDefinitions.unknownKeys(json("{'smoothing': {'head': {'nope': 1}}, 'options': {'o': {'nope': 1}},"
                + " '@define': {'d': {'nope': 1}}, '@on': {'nope': []}, 'layers': {'a:b': {'anything': 1}}}")));
    }

}
