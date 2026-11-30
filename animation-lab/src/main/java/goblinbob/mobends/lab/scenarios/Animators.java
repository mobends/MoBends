package goblinbob.mobends.lab.scenarios;

import goblinbob.mobends.lab.sim.EntityKind;

import java.util.EnumMap;
import java.util.Map;

/** Which KUMO animator replaces which entity's procedural controller. */
public class Animators
{
    private static final Map<EntityKind, String> BY_KIND = new EnumMap<>(EntityKind.class);
    /**
     * The legacy resource pack's animators (misc/legacy-pack), which replace the mod's at the same
     * keys in the game; the lab has them under mobends_legacy: (see build.gradle.kts). The zombie
     * villager's animator extends the zombie's, so in the game it follows the pack's zombie.
     */
    private static final Map<EntityKind, String> LEGACY_BY_KIND = new EnumMap<>(EntityKind.class);

    static
    {
        BY_KIND.put(EntityKind.ZOMBIE, "mobends:bends/animators/zombie.json");
        BY_KIND.put(EntityKind.ZOMBIE_VILLAGER, "mobends:bends/animators/zombie_villager.json");
        BY_KIND.put(EntityKind.SKELETON, "mobends:bends/animators/skeleton.json");
        BY_KIND.put(EntityKind.PIG_ZOMBIE, "mobends:bends/animators/pig_zombie.json");
        BY_KIND.put(EntityKind.PLAYER, "mobends:bends/animators/player.json");
        BY_KIND.put(EntityKind.SQUID, "mobends:bends/animators/squid.json");
        BY_KIND.put(EntityKind.SPIDER, "mobends:bends/animators/spider.json");
        BY_KIND.put(EntityKind.WOLF, "mobends:bends/animators/wolf.json");
        BY_KIND.put(EntityKind.IRON_GOLEM, "mobends:bends/animators/iron_golem.json");
        BY_KIND.put(EntityKind.VILLAGER, "mobends:bends/animators/villager.json");

        LEGACY_BY_KIND.put(EntityKind.ZOMBIE, "mobends_legacy:bends/animators/zombie.json");
        LEGACY_BY_KIND.put(EntityKind.ZOMBIE_VILLAGER, "mobends_legacy:bends/animators/zombie.json");
        LEGACY_BY_KIND.put(EntityKind.PLAYER, "mobends_legacy:bends/animators/player.json");
    }

    public static String forKind(EntityKind kind)
    {
        return BY_KIND.get(kind);
    }

    public static boolean has(EntityKind kind)
    {
        return BY_KIND.containsKey(kind);
    }

    /** The legacy pack's animator for the entity, or null when the pack leaves it as it is. */
    public static String legacyForKind(EntityKind kind)
    {
        return LEGACY_BY_KIND.get(kind);
    }

    public static boolean hasLegacy(EntityKind kind)
    {
        return LEGACY_BY_KIND.containsKey(kind);
    }
}
