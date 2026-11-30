package goblinbob.mobends.core.configuration;

import goblinbob.mobends.core.util.WildcardPattern;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The switches of 2.0.0-alpha.4 and before, {@code keepEntityAsVanilla} (patterns of entity types)
 * and {@code animated} (per model), as switches per entity type ({@code animatedEntities}). Only the
 * entity types Mo' Bends animates get one: those are the ones the Settings window has a row for.
 */
public final class LegacySwitches {

    private LegacySwitches() {
    }

    /**
     * Switches off every animated entity type a pattern matches, and adds the patterns that matched
     * one to {@code moved}. Returns the others: a pattern of a mod that isn't installed, or whose mobs
     * nothing animates yet, waits for a launch where it matches one.
     */
    public static List<String> movePatterns(List<String> patterns, Collection<String> animatedEntityTypes,
                                            Map<String, Boolean> switches, List<String> moved) {
        List<String> waiting = new ArrayList<>();
        for (String pattern : patterns) {
            boolean matched = false;
            for (String entityType : animatedEntityTypes) {
                if (WildcardPattern.matchesLocation(entityType, pattern)) {
                    switches.put(entityType, false);
                    matched = true;
                }
            }
            (matched ? moved : waiting).add(pattern);
        }
        return waiting;
    }

    /**
     * Switches off the entity types of every model switched off ({@code false}), and removes it from
     * {@code models}, as it removes a model switched on (what an entity is anyway). A model with no
     * entity types now (one a pack that isn't enabled had) stays for a later launch. Returns the
     * models moved, with their entity types.
     */
    public static Map<String, Collection<String>> moveModels(Map<String, Boolean> models,
                                                             Function<String, Collection<String>> entityTypesOfModel,
                                                             Map<String, Boolean> switches) {
        Map<String, Collection<String>> moved = new java.util.LinkedHashMap<>();
        Iterator<Map.Entry<String, Boolean>> entries = models.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<String, Boolean> entry = entries.next();
            if (Boolean.TRUE.equals(entry.getValue())) {
                entries.remove();
                continue;
            }
            Collection<String> entityTypes = entityTypesOfModel.apply(entry.getKey());
            if (entityTypes.isEmpty()) {
                continue;
            }
            for (String entityType : entityTypes) {
                switches.put(entityType, false);
            }
            moved.put(entry.getKey(), entityTypes);
            entries.remove();
        }
        return moved;
    }
}
