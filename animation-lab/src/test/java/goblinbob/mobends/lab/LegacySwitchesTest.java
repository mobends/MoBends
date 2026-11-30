package goblinbob.mobends.lab;

import goblinbob.mobends.core.configuration.LegacySwitches;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The switches of 2.0.0-alpha.4 and before become switches per entity type (ClientConfig.migrateLegacySwitches). */
class LegacySwitchesTest
{
    private static final List<String> ANIMATED = Arrays.asList("minecraft:zombie", "minecraft:husk", "minecraft:spider", "minecraft:player");

    @Test
    void aPatternSwitchesOffTheAnimatedTypesItMatches()
    {
        Map<String, Boolean> switches = new LinkedHashMap<>();
        List<String> moved = new ArrayList<>();
        List<String> waiting = LegacySwitches.movePatterns(Collections.singletonList("minecraft:*"), ANIMATED, switches, moved);

        // Only the types Mo' Bends animates: no switch for a boat or an item frame, which have no row.
        assertEquals(ANIMATED.size(), switches.size());
        assertTrue(switches.values().stream().noneMatch(Boolean::booleanValue));
        assertEquals(Collections.singletonList("minecraft:*"), moved);
        assertTrue(waiting.isEmpty());
    }

    @Test
    void aPatternThatMatchesNoAnimatedTypeWaits()
    {
        Map<String, Boolean> switches = new LinkedHashMap<>();
        List<String> moved = new ArrayList<>();
        List<String> waiting = LegacySwitches.movePatterns(Arrays.asList("othermod:*", "minecraft:hus*"), ANIMATED, switches, moved);

        assertEquals(Collections.singletonList("othermod:*"), waiting);
        assertEquals(Collections.singletonList("minecraft:hus*"), moved);
        assertEquals(Collections.singletonMap("minecraft:husk", false), switches);
    }

    @Test
    void aModelSwitchedOffSwitchesOffItsEntityTypes()
    {
        Map<String, Boolean> models = new LinkedHashMap<>();
        models.put("mobends:zombie", false);
        models.put("mobends:spider", true);
        models.put("somepack:beast", false);
        Map<String, Boolean> switches = new LinkedHashMap<>();
        Map<String, Collection<String>> moved = LegacySwitches.moveModels(models,
                key -> key.equals("mobends:zombie") ? Arrays.asList("minecraft:zombie", "minecraft:husk") : Collections.emptyList(), switches);

        assertEquals(Arrays.asList("minecraft:zombie", "minecraft:husk"), new ArrayList<>(switches.keySet()));
        assertFalse(switches.get("minecraft:zombie"));
        assertEquals(Collections.singleton("mobends:zombie"), moved.keySet());
        // Switched on is what it is anyway; a model no type brings now waits.
        assertEquals(Collections.singletonMap("somepack:beast", false), models);
    }
}
