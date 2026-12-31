package goblinbob.mobends.core.types;

import goblinbob.mobends.core.CoreClient;
import goblinbob.mobends.core.bender.DefaultEntityBender;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.configuration.CoreClientConfig;
import goblinbob.mobends.core.kumo.option.OptionSet;
import goblinbob.mobends.core.types.selector.ISelectorCondition;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import sun.misc.Unsafe;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

/**
 * Each type has a switch of its own, even on a model it shares: one that's off is left out when
 * picking the type that animates an entity, so the next one that applies takes over at once.
 */
public class TypeSwitchesTest
{
    public static class StubRenderer extends MutatedRenderer<EntityZombie>
    {
    }

    /** {@code core:entity_type}, without the operations' registry, holding only while {@code when} does. */
    private static class Selects implements ISelectorCondition
    {
        private final Class<?> mob;
        private final String id;
        private final BooleanSupplier when;

        Selects(Class<?> mob, String id, BooleanSupplier when)
        {
            this.mob = mob;
            this.id = id;
            this.when = when;
        }

        @Override
        public boolean test(EntityLivingBase entity)
        {
            return entity.getClass() == mob && when.getAsBoolean();
        }

        @Override
        public void collectEntityTypes(Collection<ResourceLocation> entityTypes)
        {
            entityTypes.add(new ResourceLocation(id));
        }
    }

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final EntityTypeRegistry registry = EntityTypeRegistry.INSTANCE;
    private Map<String, EntityType> types;
    private CoreClient clientBefore;
    private EntityBender<?> model;
    private EntityType zombie, husk;
    private EntityZombie aZombie;
    private EntityHusk aHusk;

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() throws Exception
    {
        Bootstrap.register();
        field(FMLInjectionData.class, "minecraftHome").set(null, folder.getRoot());
        clientBefore = (CoreClient) field(CoreClient.class, "INSTANCE").get(null);
        CoreClient client = allocate(CoreClient.class);
        field(CoreClient.class, "configuration").set(client, new CoreClientConfig(new File(folder.getRoot(), "mobends.cfg")));
        field(CoreClient.class, "INSTANCE").set(null, client);

        field(EntityTypeRegistry.class, "loaded").setBoolean(registry, true);
        types = (Map<String, EntityType>) field(EntityTypeRegistry.class, "types").get(registry);
        types.clear();
        model = new DefaultEntityBender<>("mobends:zombie", null, entity -> null, () -> null, allocate(StubRenderer.class));
        zombie = type("mobends:zombie", model, false, new Selects(EntityZombie.class, "minecraft:zombie", () -> true));
        husk = type("mobends:husk", model, false, new Selects(EntityHusk.class, "minecraft:husk", () -> true));
        aZombie = allocate(EntityZombie.class);
        aZombie.setEntityId(1);
        aHusk = allocate(EntityHusk.class);
        aHusk.setEntityId(2);
    }

    @After
    public void tearDown() throws Exception
    {
        types.clear();
        EntityBenderRegistry.instance.clearCache();
        field(CoreClient.class, "INSTANCE").set(null, clientBefore);
    }

    @Test
    public void typesOnOneModelHaveSwitchesOfTheirOwn()
    {
        assertAnimatedBy(zombie, aZombie);
        assertAnimatedBy(husk, aHusk);

        registry.setEnabled(zombie, false);
        assertAnimatedBy(null, aZombie);
        assertAnimatedBy(husk, aHusk);
        assertFalse("saved", CoreClient.getInstance().getConfiguration().isTypeEnabled(zombie));
        assertTrue(CoreClient.getInstance().getConfiguration().isTypeEnabled(husk));

        registry.setEnabled(zombie, true);
        assertAnimatedBy(zombie, aZombie);
        assertEquals("the husk's order window has only the husk's", Collections.singletonList(husk), registry.getTypesFor(husk));
    }

    @Test
    public void theNextTypeTakesOverFromOneSwitchedOff()
    {
        EntityType packs = type("a:zombie", model, false, new Selects(EntityZombie.class, "minecraft:zombie", () -> true));
        EntityBenderRegistry.instance.clearCache();
        assertAnimatedBy(packs, aZombie);
        assertEquals(Arrays.asList(packs, zombie), registry.getTypesFor(zombie));

        registry.setEnabled(packs, false);
        assertAnimatedBy(zombie, aZombie);
        assertEquals("still there to order", Arrays.asList(packs, zombie), registry.getTypesFor(zombie));
        registry.setEnabled(packs, true);
        assertAnimatedBy(packs, aZombie);
    }

    @Test
    public void aTypeThatKeepsMobsVanillaCanBeSwitchedOff()
    {
        EntityType vanilla = type("a:vanilla", null, true, new Selects(EntityHusk.class, "minecraft:husk", () -> true));
        EntityBenderRegistry.instance.clearCache();
        assertAnimatedBy(null, aHusk);
        registry.setEnabled(vanilla, false);
        assertAnimatedBy(husk, aHusk);
    }

    @Test
    public void aSelectorThatChangesCantBringBackATypeSwitchedOff()
    {
        boolean[] holds = {false};
        EntityType packs = type("a:zombie", model, false, new Selects(EntityZombie.class, "minecraft:zombie", () -> holds[0])
        {
            @Override
            public boolean isStable()
            {
                return false;
            }
        });
        EntityBenderRegistry.instance.clearCache();
        assertAnimatedBy(zombie, aZombie);

        registry.setEnabled(packs, false);
        assertAnimatedBy(zombie, aZombie);
        holds[0] = true;
        assertAnimatedBy(zombie, aZombie);
        registry.setEnabled(packs, true);
        assertAnimatedBy(packs, aZombie);
    }

    private static void assertAnimatedBy(EntityType type, EntityLivingBase entity)
    {
        EntityTypeRegistry.Selection selection = EntityBenderRegistry.instance.getSelection(entity);
        assertSame(type, selection == null ? null : selection.type);
    }

    private EntityType type(String id, EntityBender<?> model, boolean vanilla, ISelectorCondition selector)
    {
        EntityType type = new EntityType(id, "test", selector, 1, model, vanilla, null, OptionSet.EMPTY, null);
        types.put(id, type);
        return type;
    }

    private static Field field(Class<?> c, String name) throws Exception
    {
        Field field = c.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** An instance made without its constructor, which needs a running game. */
    private static <T> T allocate(Class<T> c) throws Exception
    {
        return c.cast(((Unsafe) field(Unsafe.class, "theUnsafe").get(null)).allocateInstance(c));
    }
}
