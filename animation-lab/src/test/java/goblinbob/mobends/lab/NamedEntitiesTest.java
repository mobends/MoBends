package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.definition.ModelDefinitions;
import goblinbob.mobends.core.definition.NamedEntities;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/** Which entities a model definition's {@code entity} names. */
public class NamedEntitiesTest
{

    private final World world = new World();

    @BeforeAll
    static void setUp()
    {
        LabBootstrap.ensure();
    }

    private static NamedEntities named(String entity) throws Exception
    {
        EntityModelDefinition definition = ModelDefinitions.parse(new JsonParser().parse(("{'formatVersion': 2, 'entity': " + entity
                + ", 'animator': 'a:b.json', 'bones': [{'name': 'body'}]}").replace('\'', '"')));
        return new NamedEntities(definition.entity);
    }

    /** A pig zombie is a zombie by class, and a type of its own by id. */
    @Test
    void aClassCoversItsSubclassesAndAnIdItsTypeAlone() throws Exception
    {
        assertTrue(named("'net.minecraft.entity.monster.EntityZombie'").contains(new EntityPigZombie(world)));
        NamedEntities byId = named("'minecraft:zombie'");
        assertTrue(byId.contains(new EntityZombie(world)));
        assertFalse(byId.contains(new EntityPigZombie(world)));
        assertEquals(EntityZombie.class, byId.first());
    }

    @Test
    void namesThisVersionDoesNotKnowAreSkipped() throws Exception
    {
        NamedEntities entities = named("['minecraft:parched', 'some.mod.EntityGone', 'net.minecraft.entity.monster.EntitySkeleton', 'minecraft:bogged']");
        assertEquals(EntitySkeleton.class, entities.first());
        assertTrue(entities.contains(new EntitySkeleton(world)));
        assertFalse(entities.contains(new EntityZombie(world)));
    }

    @Test
    void namingNoKnownEntityIsAnError()
    {
        assertThrows(MalformedKumoTemplateException.class, () -> named("[]"));
        assertThrows(MalformedKumoTemplateException.class, () -> named("['minecraft:bogged', 'minecraft:parched']"));
        assertThrows(MalformedKumoTemplateException.class, () -> new NamedEntities(Collections.singletonList("java.lang.String")));
    }

    @Test
    void aVariantIsNamedByItsLaterClassOrId() throws Exception
    {
        EntitySkeleton wither = new EntitySkeleton(world);
        wither.setSkeletonType(1);
        assertTrue(named("'minecraft:wither_skeleton'").contains(wither));
        assertFalse(named("'minecraft:wither_skeleton'").contains(new EntitySkeleton(world)));
        assertFalse(named("'minecraft:skeleton'").contains(wither));
        assertEquals(EntitySkeleton.class, named("'net.minecraft.entity.monster.EntityWitherSkeleton'").first());
        assertEquals("minecraft:wither_skeleton", named("['minecraft:stray', 'minecraft:wither_skeleton']").firstName());
    }
}
