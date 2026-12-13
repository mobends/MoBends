package goblinbob.mobends.core.types;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.client.definition.DefinedEntities;
import goblinbob.mobends.core.types.TypeFileDiscovery.TypeFile;
import goblinbob.mobends.lab.LabPaths;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.minecraft.world.entity.EntityType.*;
import static org.junit.jupiter.api.Assertions.*;

class TypeSwitchesTest {
    private final EntityTypeRegistry registry = EntityTypeRegistry.INSTANCE;
    private final ClientLevel world = new ClientLevel();
    private final List<TypeFile> types = new ArrayList<>();

    @BeforeEach
    void loadTypes() throws IOException {
        LabBootstrap.ensure();
        Path folder = LabPaths.root().resolve("../src/main/resources/assets/mobends/bends/types");
        try (var files = Files.list(folder)) {
            for (Path file : files.sorted().toList()) {
                types.add(new TypeFile(file.toString(), JsonParser.parseString(Files.readString(file)), true));
            }
        }
        TypeFile extension = new TypeFile("pack", JsonParser.parseString("""
                {"formatVersion":2, "id":"pack:walk", "type":"mobends:zombie", "animator":"pack:bends/animators/walk.json"}
                """), false);
        TypeFileDiscovery.files = Map.of("types", types, "extensions", List.of(extension));
        registry.markStale();
    }

    @AfterEach
    void reset() {
        for (EntityType type : registry.getTypes()) {
            if (!type.isEnabled()) registry.setEnabled(type, true);
        }
        TypeFileDiscovery.files = Map.of();
        registry.markStale();
        DefinedEntities.clearCache();
    }

    private EntityType type(String id) {
        return registry.getTypes().stream().filter(type -> type.getId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void variantsHaveIndependentSwitchesAndPreviews() {
        checkVariant(new Zombie(HUSK, world), "husk", new Zombie(world), "zombie");
        checkVariant(new Zombie(DROWNED, world), "drowned", new Zombie(world), "zombie");
        checkVariant(new Spider(CAVE_SPIDER, world), "cave_spider", new Spider(world), "spider");
        checkVariant(new Squid(GLOW_SQUID, world), "glow_squid", new Squid(world), "squid");
    }

    private void checkVariant(LivingEntity variant, String name, LivingEntity original, String base) {
        EntityType row = type("mobends:" + name);
        EntityType parent = type("mobends:" + base);
        assertSame(parent.getModel(), row.getModel());
        assertEquals("minecraft:" + name, row.previewEntityId().toString());
        assertSame(row, registry.select(variant).type());
        assertEquals(List.of(row), registry.getTypesFor(row));
        registry.setEnabled(row, false);
        assertNull(registry.select(variant));
        assertSame(parent, registry.select(original).type());
        assertSame(row, type(row.getId()));
        registry.setEnabled(row, true);
        assertSame(row, registry.select(variant).type());
    }

    @Test
    void aDisabledWinnerFallsBackToTheNextTypeOnTheSameEntity() {
        types.add(new TypeFile("pack", JsonParser.parseString("""
                {"formatVersion":2, "id":"a:alternate", "model":"mobends:zombie",
                 "selector":{"core:entity_type":["minecraft:zombie", "minecraft:husk"]}}
                """), false));
        Zombie zombie = new Zombie(world);
        Zombie husk = new Zombie(HUSK, world);
        EntityType alternate = type("a:alternate");
        assertSame(alternate, registry.select(zombie).type());
        assertSame(alternate, registry.select(husk).type());
        registry.setEnabled(alternate, false);
        assertSame(type("mobends:zombie"), registry.select(zombie).type());
        assertSame(type("mobends:husk"), registry.select(husk).type());
        registry.setEnabled(alternate, true);
        assertSame(alternate, registry.select(zombie).type());
    }

    @Test
    void aChangingSelectorCannotBringADisabledTypeBack() {
        types.add(new TypeFile("pack", JsonParser.parseString("""
                {"formatVersion":2, "id":"pack:slim", "model":"mobends:player",
                 "selector":{"and":[{"core:entity_type":["minecraft:player"]},{"mobends:skin_variant":["slim"]}]}}
                """), false));
        LocalPlayer player = new LocalPlayer(world);
        EntityType slim = type("pack:slim");
        EntityType normal = type("mobends:player");
        assertSame(normal, registry.select(player).type());
        assertSame(slim, slim.selectionFor(player).type(), "the Settings preview uses its own type");
        player.skin = new PlayerSkin(PlayerSkin.Model.SLIM);
        assertSame(slim, registry.select(player).type());
        registry.setEnabled(slim, false);
        assertSame(normal, registry.select(player).type());
        registry.setEnabled(normal, false);
        assertNull(registry.select(player));
        registry.setEnabled(slim, true);
        assertSame(slim, registry.select(player).type());
    }

    @Test
    void extensionsOnlyReachTheirDeclaredType() {
        assertEquals("pack:walk", registry.getExtensionsFor(type("mobends:zombie")).get(0).getId());
        assertTrue(registry.getExtensionsFor(type("mobends:husk")).isEmpty());
        assertTrue(registry.getExtensionsFor(type("mobends:drowned")).isEmpty());
    }

    @Test
    void vanillaRulesCanBeDisabledToo() {
        types.add(new TypeFile("pack", JsonParser.parseString("""
                {"formatVersion":2, "id":"a:vanilla", "model":"vanilla",
                 "selector":{"core:entity_type":["minecraft:husk"]}}
                """), false));
        Zombie husk = new Zombie(HUSK, world);
        assertNull(registry.select(husk));
        registry.setEnabled(type("a:vanilla"), false);
        assertSame(type("mobends:husk"), registry.select(husk).type());
    }
}
