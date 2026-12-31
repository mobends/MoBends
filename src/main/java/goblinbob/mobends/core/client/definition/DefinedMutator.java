package goblinbob.mobends.core.client.definition;

import com.google.common.collect.Iterables;
import com.google.gson.JsonObject;
import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.client.model.BoxFactory;
import goblinbob.mobends.core.client.model.BoxSide;
import goblinbob.mobends.core.client.model.FaceRotation;
import goblinbob.mobends.core.client.model.ModelPart;
import goblinbob.mobends.core.client.model.MutatedBox;
import goblinbob.mobends.core.compat.SharedAssets;
import goblinbob.mobends.core.definition.BoneDefinition;
import goblinbob.mobends.core.definition.BonePivots;
import goblinbob.mobends.core.definition.BoxSplitter;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.definition.DefinedFields;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.math.vector.Vec3f;
import goblinbob.mobends.core.mutators.Mutator;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelWolf;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Level;
import javax.annotation.Nullable;

/**
 * Mutates any vanilla model from an {@link EntityModelDefinition}: every declared vanilla part is
 * replaced (in whichever field or array slot holds it, found by identity, so obfuscation does not
 * matter) by a bends part carrying the same boxes and texture, cut into segments where the
 * definition asks for extra joints.
 */
public class DefinedMutator<E extends EntityLivingBase> extends Mutator<DefinedEntityData<E>, E, ModelBase>
{

    private final EntityModelDefinition definition;
    private final Map<String, ModelPart> parts = new LinkedHashMap<>();
    private final Quaternion lookYaw = new Quaternion();
    private final Quaternion lookPitch = new Quaternion();
    private final Quaternion look = new Quaternion();
    private final Map<String, float[]> positions = new LinkedHashMap<>();
    /** Per bone: the vanilla part, and every place in the model that referenced it. */
    private final Map<String, ModelRenderer> vanillaParts = new LinkedHashMap<>();
    private final List<Slot> slots = new ArrayList<>();
    /** Every part made, bones, segments and overlay pieces. */
    private final List<DefinedModelPart> drawnParts = new ArrayList<>();
    /** Per bone: its segments' origins in its frame. */
    private final Map<String, List<float[]>> originsOf = new HashMap<>();
    /**
     * For a copy of another model (a layer's): the origins of the segments of that model's bones,
     * where the copy's boxes are cut, so each piece rides the segment it lies over.
     */
    @Nullable
    private final Function<String, List<float[]>> copiedOrigins;
    private boolean resolved;
    /** Reads the vanilla parts' pose for a {@code core:vanilla_pose} node, while an entity animates. */
    private final VanillaPoseReader vanillaPose = new VanillaPoseReader();
    /** The draw {@link #updateModel} was last called for. */
    private RendererLivingEntity<? extends E> renderer;
    private E entity;
    private float partialTicks;

    private static class Slot
    {
        final Field field;
        final Object holder;
        final int index;
        final ModelRenderer vanilla;
        /** What the mutation puts there. */
        ModelRenderer bent;

        Slot(Field field, Object holder, int index, ModelRenderer vanilla)
        {
            this.field = field;
            this.holder = holder;
            this.index = index;
            this.vanilla = vanilla;
        }

        void bend(ModelRenderer value)
        {
            bent = value;
            set(value);
        }

        void set(Object value)
        {
            try
            {
                if (index < 0) field.set(holder, value);
                else Array.set(field.get(holder), index, value);
            }
            catch (IllegalAccessException e)
            {
                throw new IllegalStateException(e);
            }
        }
    }

    public DefinedMutator(EntityModelDefinition definition)
    {
        this(definition, null);
    }

    /**
     * @param copiedOrigins for a copy of another model mutated by the same definition, the origins
     *                      of that model's segments by bone (see {@link #segmentOrigins})
     */
    public DefinedMutator(EntityModelDefinition definition, @Nullable Function<String, List<float[]>> copiedOrigins)
    {
        this.definition = definition;
        this.copiedOrigins = copiedOrigins;
    }

    /** The origins of the bone's segments in its frame, the first being its own; null if it has none. */
    @Nullable
    public List<float[]> segmentOrigins(String bone)
    {
        return originsOf.get(bone);
    }

    // --- resolving the vanilla parts ---------------------------------------------------------------

    private void resolve(ModelBase model)
    {
        if (resolved)
        {
            return;
        }
        resolved = true;
        if (model instanceof ModelWolf)
        {
            VanillaRest.stand((ModelWolf) model);
        }
        for (BoneDefinition bone : definition.bones)
        {
            if (bone.vanilla == null)
            {
                continue;
            }
            ModelRenderer part = findVanillaPart(model, bone.vanilla);
            if (part == null)
            {
                Core.LOG.log(Level.WARNING, "Model definition " + definition.location + ": cannot find the vanilla part of bone '" + bone.name + "'");
                continue;
            }
            vanillaParts.put(bone.name, part);
            for (Slot slot : slotsHolding(model, part))
            {
                slots.add(slot);
            }
        }
    }

    private static ModelRenderer findVanillaPart(ModelBase model, BoneDefinition.VanillaPart ref)
    {
        Function<Object, Object> field = ref.field == null ? null : DefinedFields.part(model.getClass(), ref.field);
        Object value = field == null ? null : field.apply(model);
        if (value instanceof ModelRenderer) return (ModelRenderer) value;
        if (value != null && value.getClass().isArray() && ref.element >= 0 && ref.element < Array.getLength(value))
        {
            Object element = Array.get(value, ref.element);
            if (element instanceof ModelRenderer) return (ModelRenderer) element;
        }
        if (ref.index >= 0 && ref.index < model.boxList.size())
        {
            return model.boxList.get(ref.index);
        }
        return null;
    }

    private static List<Slot> slotsHolding(ModelBase model, ModelRenderer part)
    {
        List<Slot> found = new ArrayList<>();
        for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass())
        {
            for (Field field : c.getDeclaredFields())
            {
                if (Modifier.isStatic(field.getModifiers()))
                {
                    continue;
                }
                try
                {
                    field.setAccessible(true);
                    Object value = field.get(model);
                    if (value == part)
                    {
                        found.add(new Slot(field, model, -1, part));
                    }
                    else if (value != null && value.getClass().isArray() && !value.getClass().getComponentType().isPrimitive())
                    {
                        int length = Array.getLength(value);
                        for (int i = 0; i < length; i++)
                        {
                            if (Array.get(value, i) == part)
                            {
                                found.add(new Slot(field, model, i, part));
                            }
                        }
                    }
                }
                catch (IllegalAccessException | SecurityException ignored)
                {
                    // A field that can't be read can't hold the part for us either.
                }
            }
        }
        return found;
    }

    // --- the mutator contract -----------------------------------------------------------------

    /** Replaces a vanilla layer the definition's {@code layers} name a replacement for. */
    @Override
    public void swapLayer(RendererLivingEntity<? extends E> renderer, int index)
    {
        if (definition.layers == null)
        {
            return;
        }
        LayerRenderer<?> layer = layerRenderers.get(index);
        for (Map.Entry<String, JsonObject> entry : definition.layers.entrySet())
        {
            DefinedLayers.Kind kind = DefinedLayers.get(entry.getKey());
            if (kind != null && kind.replaces != null && kind.replaces.isInstance(layer))
            {
                layerRenderers.set(index, kind.factory.create(new DefinedLayers.Context(renderer, options(entry), parts::get, this::segmentOrigins, definition, layer)));
                return;
            }
        }
    }

    /** Mutates the renderer, then adds the definition's layers that replace none of its own. */
    @Override
    public boolean mutate(RendererLivingEntity<? extends E> renderer)
    {
        if (!super.mutate(renderer))
        {
            return false;
        }
        if (definition.layers != null && layerRenderers != null)
        {
            for (Map.Entry<String, JsonObject> entry : definition.layers.entrySet())
            {
                DefinedLayers.Kind kind = DefinedLayers.get(entry.getKey());
                if (kind == null)
                {
                    if (SharedAssets.isMissingLayer(entry.getKey()))
                    {
                        continue;
                    }
                    Core.LOG.log(Level.WARNING, "Model definition " + definition.location + ": there is no layer '" + entry.getKey() + "'");
                }
                else if (kind.replaces == null)
                {
                    layerRenderers.add(kind.factory.create(new DefinedLayers.Context(renderer, options(entry), parts::get, this::segmentOrigins, definition, null)));
                }
            }
        }
        return true;
    }

    private static JsonObject options(Map.Entry<String, JsonObject> entry)
    {
        return entry.getValue() == null ? new JsonObject() : entry.getValue();
    }

    @Override
    public boolean createParts(ModelBase model)
    {
        resolve(model);
        parts.clear();
        positions.clear();
        drawnParts.clear();
        originsOf.clear();
        // Per bone and segment, in model units: where it turns. Per bone: how far its boxes move into
        // its frame (from where the vanilla part turned), and its segments.
        BonePivots pivots = new BonePivots();
        Map<String, float[]> shifts = new HashMap<>();
        Map<String, List<DefinedModelPart>> segmentsOf = new HashMap<>();
        for (BoneDefinition bone : definition.bones)
        {
            if (bone.overlay != null)
            {
                createOverlay(model, bone, pivots, shifts, segmentsOf);
                continue;
            }
            ModelRenderer vanilla = vanillaParts.get(bone.name);
            DefinedModelPart parent = bone.parent == null ? null : (DefinedModelPart) parts.get(bone.parent);
            float[] turnsAt = vanilla != null ? Arrays.copyOf(VanillaRest.of(vanilla), 3) : new float[3];
            float[] pivot;
            if (bone.position != null)
            {
                pivot = parent == null ? bone.position.clone() : pivots.from(bone.parent, bone.position);
            }
            else
            {
                pivot = bone.pivot != null ? bone.pivot.clone() : turnsAt;
            }
            float[] shift = bone.pivot != null && bone.position == null ? subtract(turnsAt, bone.pivot) : new float[3];
            pivots.put(bone.name, pivot);
            shifts.put(bone.name, shift);

            DefinedModelPart part = newPart(model);
            copyLook(vanilla, part, true);
            float[] position = parent == null ? pivot : pivots.relativeTo(bone.parent, pivot);
            part.setPosition(position[0], position[1], position[2]);
            part.setPostShift(shift[0], shift[1], shift[2]);
            positions.put(bone.name, position);
            if (bone.restRotation != null)
            {
                part.setRestRotation(eulerDegrees(bone.restRotation));
            }
            if (parent != null)
            {
                part.setParent(parent);
                part.setInheritRotation(bone.inheritRotation);
                if (bone.drawnAlone)
                {
                    part.setDrawnAlone(true);
                }
                else
                {
                    parent.addChild(part);
                }
            }
            parts.put(bone.name, part);

            // Geometry: the vanilla boxes, split into segments where asked.
            List<DefinedModelPart> segments = new ArrayList<>();
            segments.add(part);
            if (bone.split != null)
            {
                DefinedModelPart previous = part;
                for (String name : bone.split.names)
                {
                    DefinedModelPart segment = newPart(model);
                    copyLook(vanilla, segment, false);
                    segment.setParent(previous);
                    previous.addChild(segment);
                    part.addSegment(segment);
                    parts.put(name, segment);
                    segments.add(segment);
                    previous = segment;
                }
            }
            segmentsOf.put(bone.name, segments);
            List<float[]> origins = new ArrayList<>();
            origins.add(new float[3]);
            if (bone.boxes != null)
            {
                for (BoneDefinition.BoxDefinition box : bone.boxes)
                {
                    part.addBox(createBox(box, part));
                }
            }
            if (vanilla != null)
            {
                for (ModelBox box : bone.boxes != null ? Collections.<ModelBox>emptyList() : vanilla.cubeList)
                {
                    BoxFactory source = sourceBox(vanilla, box, shift);
                    if (bone.split == null)
                    {
                        inflate(source, bone, 0);
                        part.addBox(source.create(part));
                        continue;
                    }
                    List<float[]> copied = copiedOrigins == null ? null : copiedOrigins.apply(bone.name);
                    origins = addSplitBoxes(source, BoxFactory.inflationOf(box), bone, bone.split, segments, copied, bone.split.caps);
                }
                if (vanilla.childModels != null)
                {
                    for (ModelRenderer child : vanilla.childModels)
                    {
                        // A child the definition declares is a bone of its own (the villager's nose).
                        if (!vanillaParts.containsValue(child))
                        {
                            part.addChild(child);
                        }
                    }
                }
            }
            originsOf.put(bone.name, origins);
            if (bone.split != null && positions.get(bone.split.names.get(0)) == null)
            {
                // A split of a bone without boxes: the segments sit on the bone.
                for (String name : bone.split.names)
                {
                    positions.put(name, new float[] { 0, 0, 0 });
                }
            }
            if (bone.split != null)
            {
                // A bone can hang from a segment (a hand from the forearm).
                pivots.putSegments(bone.name, bone.split.names, positions);
            }
        }

        // Arrows stuck in the mob go into a random part of the box list: the posed parts, not the
        // vanilla ones, which nothing poses any more.
        for (ModelRenderer vanilla : vanillaParts.values())
        {
            model.boxList.remove(vanilla);
        }
        for (DefinedModelPart part : drawnParts)
        {
            if (!part.cubeList.isEmpty())
            {
                new DefinedBoxAnchor(model, part);
            }
        }

        // Hand the parts to the vanilla model. A bone rendered inside another leaves a stand-in where
        // the vanilla renderer looks, so it is not drawn twice, but is still reached through it.
        for (Slot slot : slots)
        {
            String bone = boneOf(slot.vanilla);
            DefinedModelPart part = bone == null ? null : (DefinedModelPart) parts.get(bone);
            if (part == null)
            {
                continue;
            }
            BoneDefinition definitionOf = definition.bone(bone);
            if (definitionOf != null && !definitionOf.drawnAlone && (definitionOf.parent != null || definitionOf.overlay != null))
            {
                slot.bend(new DefinedStandIn(model, part));
            }
            else
            {
                slot.bend(part);
            }
        }
        readVanillaPoseOf(model, shifts);
        return true;
    }

    // --- the vanilla pose --------------------------------------------------------------------

    /** Tells {@link #vanillaPose} the bones made, and the vanilla parts that pose them. */
    private void readVanillaPoseOf(ModelBase model, Map<String, float[]> shifts)
    {
        vanillaPose.clear();
        for (BoneDefinition bone : definition.bones)
        {
            if (bone.overlay != null)
            {
                // Its boxes ride the bone it lies over, as vanilla poses them both alike.
                continue;
            }
            VanillaPoseReader.Bone parent = vanillaPose.get(bone.parent);
            ModelRenderer vanilla = vanillaParts.get(bone.name);
            List<ModelRenderer> chain = vanilla == null ? null : chainTo(model, vanilla);
            VanillaPoseReader.Bone previous = new VanillaPoseReader.Bone(bone.name, parent, positions.get(bone.name), bone.inheritRotation,
                    bone.restRotation == null ? null : eulerDegrees(bone.restRotation),
                    chain == null ? null : chain.toArray(new ModelRenderer[0]),
                    chain == null ? null : chain.stream().map(part -> (DefinedModelPart) parts.get(boneOf(part))).toArray(DefinedModelPart[]::new),
                    bone.boxes != null ? null : shifts.get(bone.name),
                    vanilla == null && bone.boxes != null && takesOverAPartAbove(parent));
            vanillaPose.add(previous);
            if (bone.split != null)
            {
                for (String name : bone.split.names)
                {
                    previous = new VanillaPoseReader.Bone(name, previous, positions.get(name), true, null, null, null, null, vanilla != null);
                    vanillaPose.add(previous);
                }
            }
        }
    }

    private static boolean takesOverAPartAbove(@Nullable VanillaPoseReader.Bone bone)
    {
        for (; bone != null; bone = bone.parent)
        {
            if (bone.chain != null)
            {
                return true;
            }
        }
        return false;
    }

    /** The vanilla parts down to {@code part}: the one it's a child of first, if any (a villager's nose, of its head). */
    private List<ModelRenderer> chainTo(ModelBase model, ModelRenderer part)
    {
        List<ModelRenderer> chain = new ArrayList<>();
        for (ModelRenderer at = part; at != null && !chain.contains(at); at = parentOf(model, at))
        {
            chain.add(0, at);
        }
        return chain;
    }

    @Nullable
    private ModelRenderer parentOf(ModelBase model, ModelRenderer part)
    {
        // The parts taken over have left the model's list.
        for (ModelRenderer other : Iterables.concat(vanillaParts.values(), model.boxList))
        {
            if (other.childModels != null && other.childModels.contains(part))
            {
                return other;
            }
        }
        return null;
    }

    @Override
    public void updateModel(E entity, RendererLivingEntity<? extends E> renderer, float partialTicks)
    {
        super.updateModel(entity, renderer, partialTicks);
        this.entity = entity;
        this.renderer = renderer;
        this.partialTicks = partialTicks;
    }

    @Override
    public void performAnimations(DefinedEntityData<E> data)
    {
        vanillaPose.open(data, partialTicks, this::poseVanillaParts);
        data.setVanillaPose(vanillaPose);
        try
        {
            super.performAnimations(data);
        }
        finally
        {
            data.setVanillaPose(null);
            vanillaPose.close();
        }
    }

    /** Poses the parts the mutation replaced as {@code RendererLivingEntity.doRender} is about to pose the model. */
    private void poseVanillaParts()
    {
        ModelBase model = renderer.getMainModel();
        model.swingProgress = swingProgress;
        model.isRiding = entity.isRiding() && entity.ridingEntity != null && entity.ridingEntity.shouldRiderSit();
        model.isChild = entity.isChild();
        float age = AnimationAge.of(renderer, entity, partialTicks);
        withVanillaParts(() ->
        {
            model.setLivingAnimations(entity, limbSwing, limbSwingAmount, partialTicks);
            model.setRotationAngles(limbSwing, limbSwingAmount, age, headYaw, headPitch, 0.0625F, entity);
        });
    }

    /** Runs {@code posing} with vanilla's parts back in the model's fields. */
    void withVanillaParts(Runnable posing)
    {
        try
        {
            for (Slot slot : slots)
            {
                slot.set(slot.vanilla);
            }
            posing.run();
        }
        finally
        {
            for (Slot slot : slots)
            {
                slot.set(slot.bent);
            }
        }
    }

    VanillaPoseReader getVanillaPose()
    {
        return vanillaPose;
    }

    /**
     * A bone laid over another: its boxes, in the frame of the bone it lies over (as vanilla turns
     * them both about that bone's point), split as that bone is, each piece riding its segment.
     */
    private void createOverlay(ModelBase model, BoneDefinition bone, BonePivots pivots, Map<String, float[]> shifts,
                               Map<String, List<DefinedModelPart>> segmentsOf)
    {
        BoneDefinition under = definition.bone(bone.overlay);
        ModelRenderer vanilla = vanillaParts.get(bone.name);
        List<DefinedModelPart> underSegments = segmentsOf.get(bone.overlay);
        float[] shift = shifts.get(bone.overlay);
        pivots.put(bone.name, pivots.of(bone.overlay));
        shifts.put(bone.name, shift);

        List<DefinedModelPart> pieces = new ArrayList<>();
        for (DefinedModelPart segment : underSegments)
        {
            DefinedModelPart piece = newPart(model);
            copyLook(vanilla, piece, pieces.isEmpty());
            piece.setParent(segment);
            segment.addChild(piece);
            if (!pieces.isEmpty())
            {
                pieces.get(0).addSegment(piece);
            }
            pieces.add(piece);
        }
        DefinedModelPart first = pieces.get(0);
        first.setPostShift(shift[0], shift[1], shift[2]);
        parts.put(bone.name, first);
        positions.put(bone.name, new float[3]);
        if (vanilla == null)
        {
            return;
        }
        for (ModelBox box : vanilla.cubeList)
        {
            BoxFactory source = sourceBox(vanilla, box, shift);
            if (under.split == null)
            {
                inflate(source, bone, 0);
                first.addBox(source.create(first));
                continue;
            }
            // A sleeve stays open at the joint it lies over.
            addSplitBoxes(source, BoxFactory.inflationOf(box), bone, under.split, pieces, originsOf.get(bone.overlay), false);
        }
    }

    private DefinedModelPart newPart(ModelBase model)
    {
        DefinedModelPart part = new DefinedModelPart(model);
        drawnParts.add(part);
        return part;
    }

    /** A box the definition declares itself (see {@link BoneDefinition.BoxDefinition}). */
    private static MutatedBox createBox(BoneDefinition.BoxDefinition box, DefinedModelPart part)
    {
        BoxFactory factory = new BoxFactory(box.from[0], box.from[1], box.from[2], box.size[0], box.size[1], box.size[2], 0).withUVs(box.uv[0], box.uv[1]);
        if (box.drawnSize != null)
        {
            factory.resize(box.drawnSize[0], box.drawnSize[1], box.drawnSize[2]);
        }
        if (box.offset != null)
        {
            factory.offset(box.offset[0], box.offset[1], box.offset[2]);
        }
        if (box.inflate != null)
        {
            factory.inflate(box.inflate[0], box.inflate[1], box.inflate[2]);
        }
        if (box.hide != null)
        {
            for (String face : box.hide)
            {
                factory.hideFace(side(face));
            }
        }
        if (box.faces != null)
        {
            for (Map.Entry<String, BoneDefinition.FaceDefinition> face : box.faces.entrySet())
            {
                if (face.getValue().uvOffset != null)
                {
                    factory.offsetTextureQuad(side(face.getKey()), face.getValue().uvOffset[0], face.getValue().uvOffset[1]);
                }
                if (face.getValue().flip)
                {
                    factory.flipTextureQuad(side(face.getKey()));
                }
                if (face.getValue().rotate != null)
                {
                    factory.rotateTextureQuad(side(face.getKey()), FaceRotation.valueOf(face.getValue().rotate.toUpperCase(Locale.ROOT)));
                }
            }
        }
        // A box takes its mirroring from the part it is made for.
        boolean mirror = part.mirror;
        part.mirror = box.mirror;
        MutatedBox created = factory.create(part);
        part.mirror = mirror;
        return created;
    }

    private static BoxSide side(String face)
    {
        return BoxSide.valueOf(face.toUpperCase(Locale.ROOT));
    }

    /** A vanilla box, inflated as vanilla has it, moved {@code shift} into the bone's frame. */
    private static BoxFactory sourceBox(ModelRenderer vanilla, ModelBox box, float[] shift)
    {
        BoxFactory source = new BoxFactory(vanilla, box);
        // Keep the vanilla inflation (a villager's robe is its body box, scaled up by half a unit).
        float inflation = BoxFactory.inflationOf(box);
        source.inflate(inflation, inflation, inflation);
        source.min.add(shift[0], shift[1], shift[2]);
        source.max.add(shift[0], shift[1], shift[2]);
        return source;
    }

    private static void inflate(BoxFactory box, BoneDefinition bone, int segment)
    {
        if (bone.inflate != null && segment < bone.inflate.length)
        {
            float[] by = bone.inflate[segment];
            box.inflate(by[0], by[1], by[2]);
        }
    }

    private static void copyLook(ModelRenderer vanilla, DefinedModelPart part, boolean withOffset)
    {
        if (vanilla == null)
        {
            return;
        }
        part.mirror = vanilla.mirror;
        part.textureWidth = vanilla.textureWidth;
        part.textureHeight = vanilla.textureHeight;
        if (withOffset)
        {
            part.offsetX = vanilla.offsetX;
            part.offsetY = vanilla.offsetY;
            part.offsetZ = vanilla.offsetZ;
        }
    }

    private static float[] add(float[] a, float[] b)
    {
        return new float[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    private static float[] subtract(float[] a, float[] b)
    {
        return new float[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    /**
     * Cuts {@code source} as {@code split} says into {@code segments}, one piece each. With
     * {@code origins} (an overlay's, or a copy's), the box is cut where the segments of the bone it
     * lies over start, and each piece goes into the frame of the segment it lies over: a box that
     * ends before a cut (or starts after it), but for its inflation, isn't cut there. Else the box is
     * cut at the split's fractions, and the segments are placed at the cuts.
     *
     * @param inflation how far the box is inflated past its texture on every side
     * @return the segments' origins in the bone's frame
     */
    private List<float[]> addSplitBoxes(BoxFactory source, float inflation, BoneDefinition bone, BoneDefinition.SplitDefinition split,
                                        List<DefinedModelPart> segments, @Nullable List<float[]> origins, boolean caps)
    {
        float[] min = { source.min.x, source.min.y, source.min.z };
        float[] max = { source.max.x, source.max.y, source.max.z };
        float[][] faces = new float[6][4];
        for (int f = 0; f < 6; f++)
        {
            BoxFactory.TextureFace face = source.faces[f];
            faces[f] = new float[] { face.uPos, face.vPos, face.uSize, face.vSize };
        }
        int axis = split.axisIndex();
        float[] fractions = split.at;
        // Per piece, the segment it goes into.
        int[] segmentOf = new int[segments.size()];
        for (int k = 0; k < segmentOf.length; k++)
        {
            segmentOf[k] = k;
        }
        if (origins != null && origins.size() == segments.size())
        {
            float length = max[axis] - min[axis];
            List<Float> kept = new ArrayList<>();
            int count = 1;
            segmentOf[0] = 0;
            for (int k = 1; k < segments.size(); k++)
            {
                float cut = origins.get(k)[axis];
                if (cut <= min[axis] + inflation)
                {
                    segmentOf[0] = k;
                }
                else if (cut < max[axis] - inflation)
                {
                    kept.add((cut - min[axis]) / length);
                    segmentOf[count++] = k;
                }
            }
            fractions = new float[kept.size()];
            for (int i = 0; i < fractions.length; i++)
            {
                fractions[i] = kept.get(i);
            }
        }
        List<BoxSplitter.Segment> pieces = BoxSplitter.split(min, max, faces, axis, fractions, split.hingeAxis(), split.hingeSide(), caps);
        List<float[]> own = new ArrayList<>();
        float[] origin = new float[3];
        for (int k = 0; k < pieces.size(); k++)
        {
            BoxSplitter.Segment piece = pieces.get(k);
            origin = add(origin, piece.pivot);
            own.add(origin);
            // Where the piece's frame is in the frame of the segment it goes into.
            float[] into = origins == null ? new float[3] : subtract(origin, origins.get(segmentOf[k]));
            DefinedModelPart target = segments.get(segmentOf[k]);
            BoxFactory.TextureFace[] pieceFaces = new BoxFactory.TextureFace[6];
            for (int f = 0; f < 6; f++)
            {
                BoxFactory.TextureFace face = new BoxFactory.TextureFace(source.faces[f]);
                face.uPos = Math.round(piece.faces[f][0]);
                face.vPos = Math.round(piece.faces[f][1]);
                face.uSize = Math.round(piece.faces[f][2]);
                face.vSize = Math.round(piece.faces[f][3]);
                pieceFaces[f] = face;
            }
            BoxFactory factory = new BoxFactory(new Vec3f(piece.min[0] + into[0], piece.min[1] + into[1], piece.min[2] + into[2]),
                    new Vec3f(piece.max[0] + into[0], piece.max[1] + into[1], piece.max[2] + into[2]), pieceFaces);
            factory.faceVisibilityFlag = (byte) piece.visibility;
            factory.mirrored = source.mirrored;
            inflate(factory, bone, segmentOf[k]);
            target.addBox(factory.create(target));
            if (k > 0 && origins == null)
            {
                String name = split.names.get(k - 1);
                if (positions.get(name) == null)
                {
                    target.setPosition(piece.pivot[0], piece.pivot[1], piece.pivot[2]);
                    positions.put(name, new float[] { piece.pivot[0], piece.pivot[1], piece.pivot[2] });
                }
            }
        }
        return origins != null ? origins : own;
    }

    private String boneOf(ModelRenderer vanilla)
    {
        for (Map.Entry<String, ModelRenderer> entry : vanillaParts.entrySet())
        {
            if (entry.getValue() == vanilla) return entry.getKey();
        }
        return null;
    }

    private static Quaternion eulerDegrees(float[] xyz)
    {
        Quaternion q = new Quaternion();
        q.setIdentity();
        Quaternion axis = new Quaternion();
        // X, then Y, then Z, each in the frame the previous left (the vanilla rotateAngle order is Z, Y, X outermost-first)
        float[][] axes = { { 1, 0, 0 }, { 0, 1, 0 }, { 0, 0, 1 } };
        for (int i = 2; i >= 0; i--)
        {
            if (xyz[i] == 0) continue;
            axis.setFromAxisAngle(axes[i][0], axes[i][1], axes[i][2], (float) Math.toRadians(xyz[i]));
            Quaternion.mul(q, axis, q);
        }
        return q;
    }

    @Override
    public void syncUpWithData(DefinedEntityData<E> data)
    {
        // The positions read off this renderer's model: another renderer of the entity (a player's
        // slim one, once the skin is known) has its own.
        if (!data.hasAdoptedPositionsOf(this))
        {
            data.adoptPositions(this, positions);
        }
        syncUpParts(data);
    }

    /** Poses the parts as the entity's data has its bones, leaving the data's positions alone (a layer's copy of the model). */
    public void syncUpParts(DefinedEntityData<E> data)
    {
        for (Map.Entry<String, ModelPart> entry : parts.entrySet())
        {
            entry.getValue().syncUp(data.getPart(entry.getKey()));
        }
        lookFurther(data);
    }

    /**
     * Turns the head by as much further as this draw has it look than the animator posed it (see
     * {@link DefinedEntityData#getHeadYawSinceAnimated}): the inventory draws the player again in
     * the frame, in the pose it has, looking at the mouse. The yaw goes before the head's rotation
     * and the pitch after, as the animators turn it.
     */
    private void lookFurther(DefinedEntityData<E> data)
    {
        final float yaw = data.getHeadYawSinceAnimated();
        final float pitch = data.getHeadPitchSinceAnimated();
        final ModelPart head = parts.get("head");
        if (head == null || (yaw == 0 && pitch == 0))
        {
            return;
        }
        lookYaw.setFromAxisAngle(0, 1, 0, (float) Math.toRadians(yaw));
        lookPitch.setFromAxisAngle(1, 0, 0, (float) Math.toRadians(pitch));
        Quaternion.mul(lookYaw, head.rotation.getSmooth(), look);
        Quaternion.mul(look, lookPitch, look);
        head.rotation.snapTo(look);
    }

    @Override
    public boolean shouldModelBeSkipped(ModelBase model)
    {
        if (definition.model == null)
        {
            return false;
        }
        for (Class<?> c = model.getClass(); c != null; c = c.getSuperclass())
        {
            if (c.getName().equals(definition.model)) return false;
        }
        return true;
    }

}
