package goblinbob.mobends.lab;

import com.google.gson.JsonParser;
import goblinbob.mobends.core.client.event.DataUpdateHandler;
import goblinbob.mobends.core.definition.BoneDefinition;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.definition.ModelDefinitions;
import goblinbob.mobends.core.kumo.pose.Skeleton;
import goblinbob.mobends.core.kumo.state.KumoAnimatorState;
import goblinbob.mobends.core.kumo.state.template.AnimatorTemplate;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.types.EntityTypeDefinition;
import goblinbob.mobends.lab.sim.EntityInputs;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.LabBootstrap;
import goblinbob.mobends.lab.sim.LabClock;
import goblinbob.mobends.lab.sim.ScriptedEntity;
import goblinbob.mobends.lab.sim.VanillaModelInputs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every mob a shipped type file gives a model definition (bends/types/) must build a data class whose
 * bones cover what its animator drives, and the animator must produce finite, moving poses while the
 * mob walks. They have no golden traces, so this is a structural smoke test.
 */
public class DefinedModelsTest
{
    private static final Path BENDS = LabPaths.root().resolve("../src/main/resources/assets/mobends/bends");

    /**
     * Models still being refined: their type files live in the development resource pack
     * (misc/dev-pack), so no mob uses them in a release yet, but they are checked all the same.
     */
    private static final Map<String, ResourceLocation> UNRELEASED_MODELS = new TreeMap<>();

    static
    {
        for (String name : new String[] { "chicken", "cow", "mooshroom", "pig", "polar_bear", "sheep" })
        {
            UNRELEASED_MODELS.put("mobends:" + name, new ResourceLocation("mobends", "bends/models/" + name + ".json"));
        }
    }

    /** The mob each model is for, by its definition's file name, where the lab has a stub of it. */
    private static final Map<String, Function<World, EntityLivingBase>> MOBS = new HashMap<>();

    static
    {
        MOBS.put("chicken", EntityChicken::new);
        MOBS.put("iron_golem", EntityIronGolem::new);
        MOBS.put("pig_zombie", EntityPigZombie::new);
        MOBS.put("player", AbstractClientPlayer::new);
        MOBS.put("skeleton", EntitySkeleton::new);
        MOBS.put("spider", EntitySpider::new);
        MOBS.put("squid", EntitySquid::new);
        MOBS.put("villager", EntityVillager::new);
        MOBS.put("wolf", EntityWolf::new);
        MOBS.put("zombie_villager", EntityZombieVillager::new);
    }

    /** The models that swim rather than walk: they are only built and checked against their animator. */
    private static final Set<String> SWIMMERS = Collections.singleton("mobends:squid");

    /** The node a model's animator walks in, when it isn't "walk". */
    private static final Map<String, String> WALK_NODES = Collections.singletonMap("mobends:spider", "move");

    /**
     * Bones a model's animator drives that the model leaves to vanilla: the witch shares the
     * villager's animator, but keeps ModelWitch's own nose (it twitches, and lifts while drinking).
     */
    private static final Map<String, Set<String>> VANILLA_BONES = Collections.singletonMap("mobends:witch", Collections.singleton("nose"));

    /** The models whose animator moves the limbs while standing. */
    private static final Set<String> IDLE_MOVES = new TreeSet<>(java.util.Arrays.asList("mobends:player", "mobends:skeleton", "mobends:wither_skeleton",
            "mobends:zombie_pigman"));

    /**
     * The models that stand on their feet where the walk left them (core:step_turn's
     * placeFromPose), their legs bent as far as the feet are apart: VillagerStepTurnTest and
     * ZombieStepTurnTest check where the feet end up.
     */
    private static final Set<String> STAND_WHERE_THEY_STOPPED = new TreeSet<>(java.util.Arrays.asList("mobends:villager", "mobends:witch", "mobends:skeleton",
            "mobends:wither_skeleton", "mobends:zombie", "mobends:zombie_villager"));

    /** The model definitions the shipped type files name, by type id, and the unreleased ones. */
    private static Map<String, ResourceLocation> definedModels() throws Exception
    {
        Map<String, ResourceLocation> models = new TreeMap<>(UNRELEASED_MODELS);
        try (Stream<Path> files = Files.list(BENDS.resolve("types")))
        {
            for (Path file : files.sorted().collect(Collectors.toList()))
            {
                EntityTypeDefinition type = EntityTypeDefinition.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                if (type.isModelDefinition())
                {
                    models.put(type.id, new ResourceLocation(type.model));
                }
            }
        }
        return models;
    }

    /**
     * The mob the shipped {@code definition} is for, whose fields its entity scope reads; a zombie for
     * one with no stub here (any living entity will do then, as long as the scope reads no field).
     */
    static EntityLivingBase entityOf(EntityModelDefinition definition, World world)
    {
        return MOBS.getOrDefault(definition.location.replaceAll(".*/|\\.json$", ""), EntityZombie::new).apply(world);
    }

    @Test
    void everyModelDefinitionIsUsed() throws Exception
    {
        Set<String> named = new TreeSet<>();
        for (ResourceLocation model : definedModels().values())
        {
            named.add(model.getResourcePath());
        }
        try (Stream<Path> files = Files.list(BENDS.resolve("models")))
        {
            for (Path file : files.collect(Collectors.toList()))
            {
                assertTrue(named.contains("bends/models/" + file.getFileName()), file.getFileName() + " is named by no type file, so no mob uses it");
            }
        }
    }

    /**
     * The mobs that were registered in code before they were type files keep the ids their built-in
     * types had: users' ranks, switches and options, and extensions, name them
     * by these.
     */
    @Test
    void theShippedTypesKeepTheirIds() throws Exception
    {
        Map<String, String> models = new TreeMap<>();
        try (Stream<Path> files = Files.list(BENDS.resolve("types")))
        {
            for (Path file : files.collect(Collectors.toList()))
            {
                EntityTypeDefinition type = EntityTypeDefinition.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                models.put(type.id, type.model);
            }
        }
        Map<String, String> expected = new TreeMap<>();
        for (String name : new String[] { "player", "zombie", "skeleton", "wither_skeleton", "zombie_villager", "squid", "spider", "wolf" })
        {
            expected.put("mobends:" + name, "mobends:bends/models/" + name + ".json");
        }
        // Named as the mob is, not as its model's file.
        expected.put("mobends:zombie_pigman", "mobends:bends/models/pig_zombie.json");
        // Types of their own, for a switch of their own, on another type's model.
        expected.put("mobends:stray", "mobends:skeleton");
        expected.put("mobends:husk", "mobends:zombie");
        expected.put("mobends:cave_spider", "mobends:spider");
        for (Map.Entry<String, String> entry : expected.entrySet())
        {
            assertEquals(entry.getValue(), models.get(entry.getKey()), entry.getKey());
        }
    }

    /** The key other type files name a model by, and what a leftover {@code entity} does: nothing. */
    @Test
    void aModelsKeyIsThePathOfItsFile() throws Exception
    {
        assertEquals("mobends:iron_golem", keyOf("mobends:bends/models/iron_golem.json", ""));
        assertEquals("yourmod:sea/crab", keyOf("yourmod:bends/models/sea/crab.json", "'entity': 'a.mod.EntityCrab', "));
        assertEquals("yourmod:crab", keyOf("yourmod:bends/models/sea/crab.json", "'key': 'crab', "));
    }

    private static String keyOf(String location, String fields) throws Exception
    {
        EntityModelDefinition definition = ModelDefinitions.parse(new JsonParser().parse(("{'formatVersion': 2, " + fields
                + "'animator': 'a:b.json', 'bones': [{'name': 'body'}]}").replace('\'', '"')));
        return ModelDefinitions.keyOf(new ResourceLocation(location), definition);
    }

    @TestFactory
    List<DynamicTest> definedMobsAnimate() throws Exception
    {
        return definedModels().entrySet().stream()
                .map(entry -> DynamicTest.dynamicTest(entry.getKey(), () -> check(entry.getKey(), entry.getValue())))
                .collect(Collectors.toList());
    }

    private void check(String name, ResourceLocation model) throws Exception
    {
        EntityModelDefinition definition = ModelDefinitions.INSTANCE.load(model);
        LabBootstrap.ensure();
        net.minecraft.entity.Entity.resetIds();
        World world = new World();
        Minecraft.getMinecraft().world = world;
        Minecraft.getMinecraft().player = new EntityPlayerSP(world);
        EntityLivingBase entity = entityOf(definition, world);
        ScriptedEntity scripted = new ScriptedEntity(entity, world);
        DefinedEntityData<EntityLivingBase> data = DefinedEntityData.create(definition, entity);

        for (String bone : definition.allBoneNames())
        {
            assertNotNull(data.getPart(bone), name + ": bone " + bone + " has no transform");
            assertNotNull(data.getBone(bone), name + ": bone " + bone + " is not a sink");
        }

        AnimatorTemplate template = KumoSession.loadAnimator(definition.animator);
        KumoAnimatorState animator = new KumoAnimatorState(definition.entityScope(entity.getClass()), template, true,
                Collections.emptyList(), Collections.emptyList(), KumoSession.INSTANCING);
        Skeleton skeleton = animator.getSkeleton();
        for (int i = 0; i < skeleton.size(); i++)
        {
            if (VANILLA_BONES.getOrDefault(name, Collections.emptySet()).contains(skeleton.nameOf(i))) continue;
            assertNotNull(data.getBone(skeleton.nameOf(i)), name + ": the animator drives '" + skeleton.nameOf(i) + "', which the definition does not declare");
        }

        if (SWIMMERS.contains(name)) return;

        // A leg (its first segment, if it is split) must move once the mob walks: a bone named a leg (a creeper's body is split, its legs aren't), else one with a split.
        String leg = definition.bones.stream().filter(b -> b.name.toLowerCase().contains("leg")).map(b -> b.name).findFirst()
                .orElse(definition.bones.stream().filter(b -> b.split != null).map(b -> b.name).findFirst().orElse(definition.bones.get(0).name));
        LabClock clock = new LabClock(30);
        EntityInputs inputs = new EntityInputs();
        VanillaModelInputs modelInputs = new VanillaModelInputs();
        Quaternion standing = null;
        Map<String, Quaternion> stood = new HashMap<>();
        double moved = 0;
        boolean walked = false;
        // Stands for 40 ticks, walks until tick 100, then stands again until tick 180.
        for (int frame = 0; frame < 270; frame++)
        {
            int ticksStarted = clock.nextFrame();
            for (int t = 0; t < ticksStarted; t++)
            {
                int tick = clock.getTick() - ticksStarted + t + 1;
                inputs.reset();
                if (tick >= 40 && tick < 100) inputs.forwardSpeed = 0.15;
                inputs.headYaw = (float) (Math.sin(tick * 0.1) * 30);
                scripted.tick(inputs);
                data.updateClient();
            }
            data.update(clock.getPartialTicks());
            modelInputs.compute(entity, clock.getPartialTicks());
            data.headYaw = MathHelper.wrapDegrees(modelInputs.headYaw);
            data.headPitch = MathHelper.wrapDegrees(modelInputs.headPitch);
            data.limbSwing = modelInputs.limbSwing;
            data.limbSwingAmount = modelInputs.limbSwingAmount;
            data.swingProgress = modelInputs.swingProgress;
            animator.update(data, DataUpdateHandler.ticksPerFrame);

            for (String bone : definition.allBoneNames())
            {
                Quaternion q = data.getPart(bone).rotation.getSmooth();
                assertTrue(Float.isFinite(q.x) && Float.isFinite(q.y) && Float.isFinite(q.z) && Float.isFinite(q.w), name + ": bone " + bone + " is not finite on frame " + frame);
            }
            Quaternion legNow = data.getPart(leg).rotation.getSmooth();
            if (frame == 30)
            {
                standing = new Quaternion(legNow.x, legNow.y, legNow.z, legNow.w);
                for (String bone : definition.allBoneNames())
                {
                    Quaternion q = data.getPart(bone).rotation.getSmooth();
                    stood.put(bone, new Quaternion(q.x, q.y, q.z, q.w));
                }
            }
            if (standing != null && frame < 150)
            {
                moved = Math.max(moved, Math.abs(legNow.x - standing.x) + Math.abs(legNow.y - standing.y) + Math.abs(legNow.z - standing.z));
            }
            if (frame == 140)
            {
                walked = animator.getCurrentNodes().contains(WALK_NODES.getOrDefault(name, "walk"));
            }
        }
        assertTrue(moved > 0.05, name + ": the leg '" + leg + "' did not move while walking (max quaternion change " + moved + ")");
        assertTrue(walked, name + ": the animator is not in its walk node while walking");

        // Having stopped, every split segment settles back where it stood before walking (not necessarily straight: a creeper leans at rest).
        // A biped's idle never stands still (it breathes and sways its arms), so it has no pose to settle back to.
        if (IDLE_MOVES.contains(name) || STAND_WHERE_THEY_STOPPED.contains(name)) return;
        for (BoneDefinition bone : definition.bones)
        {
            if (bone.split == null) continue;
            for (String segment : bone.segmentNames())
            {
                Quaternion q = data.getPart(segment).rotation.getSmooth();
                Quaternion s = stood.get(segment);
                double dot = q.x * s.x + q.y * s.y + q.z * s.z + q.w * s.w;
                double degrees = Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(dot))));
                assertTrue(degrees < 2, String.format("%s: '%s' is still %.1f° off its standing pose after the mob stopped walking", name, segment, degrees));
            }
        }
    }
}
