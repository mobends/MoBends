package goblinbob.mobends.core.types;

import goblinbob.mobends.core.bender.DefaultEntityBender;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.configuration.CoreClientConfig;
import goblinbob.mobends.core.kumo.option.OptionSet;
import goblinbob.mobends.core.types.selector.ISelectorCondition;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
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
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Which mob stands for a model in the Settings window, and which switch it has: both come from the
 * types that use it. The switches players saved before models were keyed by their file's path (the
 * iron golem's was {@code mobends:villager_golem}) still count.
 */
public class ModelSwitchTest
{
    public static class StubRenderer extends MutatedRenderer<EntityZombie>
    {
    }

    /** {@code core:entity_type}, without the operations' registry. */
    private static final class Selects implements ISelectorCondition
    {
        private final String[] ids;

        Selects(String... ids)
        {
            this.ids = ids;
        }

        @Override
        public boolean test(EntityLivingBase entity)
        {
            return false;
        }

        @Override
        public void collectEntityTypes(Collection<ResourceLocation> entityTypes)
        {
            for (String id : ids) entityTypes.add(new ResourceLocation(id));
        }
    }

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private Map<String, EntityType> types;

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() throws Exception
    {
        Field typesField = EntityTypeRegistry.class.getDeclaredField("types");
        typesField.setAccessible(true);
        types = (Map<String, EntityType>) typesField.get(EntityTypeRegistry.INSTANCE);
        tearDown();
    }

    @After
    public void tearDown()
    {
        types.clear();
        EntityBenderRegistry.instance.removeTypeBenders();
    }

    @Test
    public void theMobIsTheFirstKnownOneTheTypesSelect() throws Exception
    {
        EntityBender<?> skeleton = model("mobends:skeleton", "mobends:skeleton");
        type("mobends:stray", skeleton, "minecraft:stray");
        type("mobends:skeleton", skeleton, "minecraft:stray", "minecraft:skeleton");
        EntityBender<?> villager = model("mobends:zombie_villager", "mobends:zombie_villager");
        type("mobends:zombie_villager", villager, "minecraft:zombie_villager");
        EntityBender<?> newer = model("mobends:polar_bear", "mobends:polar_bear");
        type("mobends:polar_bear", newer, "minecraft:polar_bear");
        EntityBender<?> player = model("mobends:player", "mobends:player");
        type("mobends:player", player, "minecraft:player");
        settle();

        assertEquals("the type that brought the model comes first", new ResourceLocation("minecraft:skeleton"), skeleton.getMob());
        assertEquals("a zombie of 1.8.9's", new ResourceLocation("minecraft:zombie_villager"), villager.getMob());
        assertNull(newer.getMob());
        assertEquals(new ResourceLocation("minecraft:player"), player.getMob());
    }

    @Test
    public void aModelWhoseTypeWasReplacedLeavesItsSwitch() throws Exception
    {
        EntityBender<?> skeleton = model("mobends:skeleton", "mobends:skeleton");
        EntityBender<?> zombie = model("mobends:zombie", "mobends:zombie");
        EntityBender<?> packs = model("pack:skeleton", "mobends:skeleton");
        EntityBender<?> packsZombie = model("pack:zombie", "mobends:zombie");
        type("mobends:skeleton", packs, "minecraft:skeleton");
        type("mobends:stray", skeleton, "minecraft:stray");
        type("mobends:zombie", packsZombie, "minecraft:zombie");
        settle();

        assertEquals("mobends:skeleton", packs.getTypeId());
        assertEquals("mobends:stray", skeleton.getTypeId());
        assertNull("no type uses it", EntityBenderRegistry.instance.getByKey(zombie.getKey()));
        assertSame(packsZombie, EntityBenderRegistry.instance.getByKey("pack:zombie"));
    }

    @Test
    public void savedSwitchesStillCount() throws Exception
    {
        EntityBender<?> golem = model("mobends:iron_golem", "mobends:villager_golem");
        type("mobends:villager_golem", golem, "minecraft:villager_golem");
        EntityBender<?> zombie = model("mobends:zombie", "mobends:zombie");
        type("mobends:zombie", zombie, "minecraft:zombie");
        EntityBender<?> wolf = model("mobends:wolf", "mobends:wolf");
        type("mobends:wolf", wolf, "minecraft:wolf");
        settle();

        // Forge writes the category's name in lower case.
        File file = folder.newFile("mobends.cfg");
        Files.write(file.toPath(), String.join("\n", "animated {", "    B:\"mobends:villager_golem\"=false",
                "    B:\"mobends:zombie\"=false", "}", "").getBytes(StandardCharsets.UTF_8));
        CoreClientConfig config = config(file);
        EntityBenderRegistry.instance.applyConfiguration(config);
        assertFalse("the iron golem's", golem.isAnimated());
        assertFalse("the zombie's", zombie.isAnimated());
        assertTrue("a new one", wolf.isAnimated());

        golem.setAnimate(true);
        config.save();
        EntityBenderRegistry.instance.applyConfiguration(config(file));
        assertTrue(golem.isAnimated());
        assertFalse(zombie.isAnimated());
    }

    /** Forge's Configuration asks where the game is, which only a running one knows. */
    private static CoreClientConfig config(File file) throws Exception
    {
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, file.getParentFile());
        // Read again from the file, as when the game starts.
        Field shared = CoreClientConfig.class.getSuperclass().getDeclaredField("shared");
        shared.setAccessible(true);
        shared.set(null, null);
        return new CoreClientConfig(file);
    }

    private static EntityBender<?> model(String key, String typeId) throws Exception
    {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        StubRenderer renderer = (StubRenderer) ((Unsafe) unsafeField.get(null)).allocateInstance(StubRenderer.class);
        EntityBender<EntityZombie> bender = new DefaultEntityBender<>(key, null, entity -> null, () -> null, renderer);
        bender.setTypeId(typeId);
        EntityBenderRegistry.instance.registerTypeBender(bender);
        return bender;
    }

    private void type(String id, EntityBender<?> model, String... mobs)
    {
        types.put(id, new EntityType(id, "test", new Selects(mobs), 1, model, false, null, OptionSet.EMPTY));
    }

    private static void settle() throws Exception
    {
        Method settle = EntityTypeRegistry.class.getDeclaredMethod("settleBenders");
        settle.setAccessible(true);
        settle.invoke(EntityTypeRegistry.INSTANCE);
    }
}
