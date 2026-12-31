package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.client.model.ModelPartTransform;
import goblinbob.mobends.core.definition.BoneDefinition;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.definition.DefinedFields;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.math.vector.Vec3f;
import goblinbob.mobends.test.geometry.Capture;
import goblinbob.mobends.test.geometry.ModelGeometry;
import goblinbob.mobends.test.geometry.TestDefinitions;
import net.minecraft.client.model.*;
import net.minecraft.entity.EntityLivingBase;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

import static org.junit.Assert.*;

/**
 * What a {@code core:vanilla_pose} node reads of a model: posed by it, the bent model draws where
 * vanilla draws its own, whatever way vanilla's parts are posed.
 */
public class VanillaPoseReaderTest
{

    /** The bent boxes are inflated a hair where they meet. */
    private static final double CLOSE = 0.03;

    /** A model of the kind, bent, and one left vanilla to compare with. */
    private static final class Pair
    {
        final EntityModelDefinition definition;
        final Map<BoneDefinition, ModelRenderer> vanilla;
        final Map<BoneDefinition, ModelRenderer> replaced;
        final Map<BoneDefinition, ModelRenderer> bent;
        final DefinedMutator<EntityLivingBase> mutator;
        final DefinedEntityData<EntityLivingBase> data;
        boolean yawFirst;

        Pair(String name, Supplier<ModelBase> model) throws Exception
        {
            definition = TestDefinitions.read(name);
            vanilla = partsOf(model.get());
            ModelBase mutated = model.get();
            replaced = partsOf(mutated);
            mutator = new DefinedMutator<>(definition);
            assertTrue(mutator.createParts(mutated));
            bent = partsOf(mutated);
            data = DefinedEntityData.create(definition, null);
            mutator.syncUpWithData(data);
        }

        private Map<BoneDefinition, ModelRenderer> partsOf(ModelBase model)
        {
            Map<BoneDefinition, ModelRenderer> parts = new LinkedHashMap<>();
            for (BoneDefinition bone : definition.bones)
            {
                if (bone.vanilla == null) continue;
                Object value = DefinedFields.part(model.getClass(), bone.vanilla.field).apply(model);
                parts.put(bone, value instanceof ModelRenderer[] ? ((ModelRenderer[]) value)[bone.vanilla.element] : (ModelRenderer) value);
            }
            return parts;
        }

        /** Poses the vanilla parts of both models alike, at random; what lies over another as what it lies over. */
        void poseVanilla(Random random)
        {
            for (BoneDefinition bone : vanilla.keySet())
            {
                float[] by = new float[6];
                for (int i = 0; i < 6; i++)
                {
                    by[i] = (random.nextFloat() - 0.5F) * (i < 3 ? 4 : 5);
                }
                float[] rest = VanillaRest.of(replaced.get(bone));
                for (Map<BoneDefinition, ModelRenderer> parts : java.util.Arrays.asList(vanilla, replaced))
                {
                    ModelRenderer part = parts.get(bone);
                    if (bone.overlay != null)
                    {
                        ModelBase.copyModelAngles(parts.get(definition.bone(bone.overlay)), part);
                        continue;
                    }
                    part.setRotationPoint(rest[0] + by[0], rest[1] + by[1], rest[2] + by[2]);
                    part.rotateAngleX = rest[3] + by[3];
                    part.rotateAngleY = rest[4] + by[4];
                    part.rotateAngleZ = rest[5] + by[5];
                }
            }
        }

        /** Poses the bent model as the reader reads the vanilla pose. */
        void poseBent()
        {
            VanillaPoseReader reader = mutator.getVanillaPose();
            reader.open(data, 0, () -> { });
            Quaternion rotation = new Quaternion();
            Vec3f offset = new Vec3f(), scale = new Vec3f();
            for (Map.Entry<String, ModelPartTransform> part : data.getParts().entrySet())
            {
                if (reader.read(part.getKey(), rotation, offset, scale))
                {
                    part.getValue().rotation.snapTo(rotation);
                    part.getValue().offset.set(offset.x, offset.y, offset.z);
                    assertEquals(1, scale.x, 0);
                }
            }
            reader.close();
            mutator.syncUpWithData(data);
        }

        List<Capture.Vertex> draw(Map<BoneDefinition, ModelRenderer> parts)
        {
            List<Capture.Vertex> vertices = new ArrayList<>();
            for (Map.Entry<BoneDefinition, ModelRenderer> part : parts.entrySet())
            {
                boolean child = vanilla.values().stream().anyMatch(other -> other.childModels != null && other.childModels.contains(vanilla.get(part.getKey())));
                if (child) continue;
                List<Capture.Vertex[]> quads = yawFirst ? ModelGeometry.renderWithRotation(part.getValue()) : ModelGeometry.render(part.getValue());
                for (Capture.Vertex[] quad : quads)
                {
                    vertices.addAll(java.util.Arrays.asList(quad));
                }
            }
            return vertices;
        }
    }

    /** Every corner vanilla draws has one of the bent model's there. */
    private static void assertDrawsAsVanilla(String name, Pair pair)
    {
        Random random = new Random(12);
        for (int round = 0; round < 20; round++)
        {
            pair.poseVanilla(random);
            pair.poseBent();
            List<Capture.Vertex> bent = pair.draw(pair.bent);
            for (Capture.Vertex expected : pair.draw(pair.vanilla))
            {
                double nearest = Double.MAX_VALUE;
                for (Capture.Vertex v : bent)
                {
                    nearest = Math.min(nearest, Math.max(Math.abs(v.x - expected.x), Math.max(Math.abs(v.y - expected.y), Math.abs(v.z - expected.z))));
                }
                assertTrue(name + ", round " + round + ": " + expected + " is " + nearest + " from what's drawn", nearest < CLOSE);
            }
        }
    }

    private static void assertDrawsAsVanilla(String name, Supplier<ModelBase> model) throws Exception
    {
        assertDrawsAsVanilla(name, new Pair(name, model));
    }

    @Test
    public void aBentModelInTheVanillaPoseDrawsWhereVanillaDraws() throws Exception
    {
        assertDrawsAsVanilla("player", () -> new ModelPlayer(0, false));
        assertDrawsAsVanilla("player", () -> new ModelPlayer(0, true));
        assertDrawsAsVanilla("zombie", ModelZombie::new);
        assertDrawsAsVanilla("skeleton", ModelSkeleton::new);
        assertDrawsAsVanilla("villager", () -> new ModelVillager(0));
        assertDrawsAsVanilla("iron_golem", ModelIronGolem::new);
        assertDrawsAsVanilla("squid", ModelSquid::new);
        assertDrawsAsVanilla("creeper", ModelCreeper::new);
        assertDrawsAsVanilla("cow", ModelCow::new);
        assertDrawsAsVanilla("pig", ModelPig::new);
        assertDrawsAsVanilla("sheep", ModelSheep2::new);
    }

    private static void moveBoxesAPixelRight(ModelRenderer part)
    {
        part.cubeList.replaceAll(box -> new ModelBox(part, 0, 0, box.posX1 + 1, box.posY1, box.posZ1,
                Math.round(box.posX2 - box.posX1), Math.round(box.posY2 - box.posY1), Math.round(box.posZ2 - box.posZ1), 0));
    }

    @Test
    public void theWolfsPartsTurnInTheOrderVanillaTurnsThem() throws Exception
    {
        Pair pair = new Pair("wolf", ModelWolf::new);
        pair.yawFirst = true;
        // 1.8.9 has every box of the wolf a pixel to the left of where 1.12.2 and the shared definition do.
        pair.vanilla.values().forEach(VanillaPoseReaderTest::moveBoxesAPixelRight);
        // Known once drawn.
        pair.draw(pair.bent);
        assertDrawsAsVanilla("wolf", pair);
    }

    @Test
    public void aModelPosedBeforeItIsBentStillRestsAsItWasMade() throws Exception
    {
        ModelPlayer posed = new ModelPlayer(0, false);
        posed.boxList.forEach(VanillaRest::of);
        posed.bipedHead.rotationPointY = 1;
        posed.bipedRightArm.rotateAngleX = -3;
        DefinedMutator<EntityLivingBase> mutator = new DefinedMutator<>(TestDefinitions.read("player"));
        mutator.createParts(posed);
        DefinedEntityData<EntityLivingBase> data = DefinedEntityData.create(TestDefinitions.read("player"), null);
        mutator.syncUpWithData(data);
        // The head hangs from the body, which turns at the hips.
        assertEquals(-12, data.getPart("head").position.y, 1e-5);
        VanillaPoseReader reader = mutator.getVanillaPose();
        reader.open(data, 0, () -> { });
        Quaternion rotation = new Quaternion();
        assertTrue(reader.read("rightArm", rotation, new Vec3f(), new Vec3f()));
        assertEquals("as far as it's turned from how it was made", Math.sin(-1.5), rotation.x * Math.signum(rotation.w), 0.1);
    }

    @Test
    public void whatStandsForNoVanillaPartIsAtRestOrLeftAlone() throws Exception
    {
        Pair pair = new Pair("player", () -> new ModelPlayer(0, false));
        pair.poseVanilla(new Random(3));
        VanillaPoseReader reader = pair.mutator.getVanillaPose();
        Quaternion rotation = new Quaternion(1, 0, 0, 0);
        Vec3f offset = new Vec3f(1, 1, 1), scale = new Vec3f();
        assertFalse("closed", reader.read("rightArm", rotation, offset, scale));
        reader.open(pair.data, 0, () -> { });
        assertFalse(reader.read("cape", rotation, offset, scale));
        assertFalse(reader.read("nothing", rotation, offset, scale));
        for (String atRest : new String[] { "rightForeArm", "rightHeldItem", "center" })
        {
            rotation.set(1, 0, 0, 0);
            offset.set(1, 1, 1);
            assertTrue(atRest, reader.read(atRest, rotation, offset, scale));
            assertEquals(atRest, 1, rotation.w, 1e-6);
            assertEquals(atRest, 0, offset.x, 1e-6);
        }
    }

}
