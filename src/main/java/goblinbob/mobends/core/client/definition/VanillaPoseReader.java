package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.client.model.ModelPartTransform;
import goblinbob.mobends.core.data.OrientationComponent;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.kumo.bind.IVanillaPose;
import goblinbob.mobends.core.kumo.pose.Skeleton;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.math.vector.Vec3f;
import net.minecraft.client.model.ModelRenderer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * The vanilla model's pose this frame, as a {@code core:vanilla_pose} node reads it
 * ({@link IVanillaPose}). {@link DefinedMutator} opens it around an entity's animation, and the first
 * part read poses vanilla's own parts ({@code setRotationAngles}, with whatever other mods add to it)
 * and works out every bone from them.
 * <p>
 * Each bone that takes over a vanilla part is given the rotation and offset that draw it where
 * vanilla draws that part, through the bones above it as they're given here. A bone that draws the
 * part's own boxes has them where the part does. One with boxes the definition gives it stands
 * against the part as the two do at rest: its pivot as far from the part's, and its boxes turned by
 * the quarter turns between them (the wolf's body lies along Z, vanilla's stands up and is turned
 * down). Any other angle between them at rest is a rest pose the definition doesn't share (vanilla's
 * wolf tail tilts back, the definition's hangs straight), and vanilla's angle shows. A bone vanilla draws as a piece of an ancestor's part, straight with it (a
 * forearm, the wolf's shins and ears), is at rest, and so is a {@code core:orientation} component
 * (how a held item turns in the hand). Any other bone that stands for no vanilla part has nothing to
 * read; the bones under it are worked out as if it were at rest.
 * <p>
 * Scales are always 1: this version's parts have none.
 * <p>
 * The entity's own bones: {@code root} is given what vanilla draws the whole entity with that the bent
 * draw leaves out, less what it adds ({@link DefinedRenderer#vanillaFrameAsRoot}), and {@code center}
 * is at rest.
 * <p>
 * Not carried: what the vanilla model's {@code render} does around its parts, which it does for the
 * bent parts too, and a baby's offset scale.
 */
final class VanillaPoseReader implements IVanillaPose
{

    private static boolean warned;

    /** One bone or segment of the bent model, and what it's worked out to. */
    static final class Bone
    {
        final String name;
        @Nullable
        final Bone parent;
        /** Where it sits in its parent's frame, as the definition places it. */
        final float[] position;
        final boolean inheritRotation;
        @Nullable
        final Quaternion rest;
        /** The vanilla parts from the outermost to the one it takes over, whose poses place it; null for a bone that takes over none. */
        @Nullable
        final ModelRenderer[] chain;
        /** What draws each part of {@link #chain}, which knows the order vanilla turns it in; null where the definition doesn't bend it. */
        @Nullable
        final DefinedModelPart[] drawnBy;
        /** Where the vanilla part turns, in the bone's frame, for a bone that draws its boxes; null for one with boxes of its own. */
        @Nullable
        final float[] shift;
        /** Whether vanilla draws it as a piece of an ancestor's part, straight with it. */
        final boolean drawnWithVanillaPart;

        final Quaternion rotation = new Quaternion();
        final Vec3f offset = new Vec3f();
        /** Its frame in the model's space, as drawn with what it's given: where its children hang from. */
        final Quaternion frameRotation = new Quaternion();
        final Vec3f frameOrigin = new Vec3f();
        /** Its frame in the model's space at rest, as the definition places it. */
        final Quaternion restRotation = new Quaternion();
        final Vec3f restOrigin = new Vec3f();

        Bone(String name, @Nullable Bone parent, float[] position, boolean inheritRotation, @Nullable Quaternion rest,
             @Nullable ModelRenderer[] chain, @Nullable DefinedModelPart[] drawnBy, @Nullable float[] shift, boolean drawnWithVanillaPart)
        {
            this.name = name;
            this.parent = parent;
            this.position = position;
            this.inheritRotation = inheritRotation;
            this.rest = rest;
            this.chain = chain;
            this.drawnBy = drawnBy;
            this.shift = shift;
            this.drawnWithVanillaPart = drawnWithVanillaPart;
        }
    }

    /** By name, each after its parent. */
    private final Map<String, Bone> bones = new LinkedHashMap<>();

    /** What's open: the entity's data, the draw's partial ticks, and what poses vanilla's parts; null while closed. */
    @Nullable
    private DefinedEntityData<?> data;
    private float partialTicks;
    @Nullable
    private Runnable pose;
    private boolean solved;
    private boolean failed;

    // Scratch.
    private final Quaternion turn = new Quaternion();
    private final Quaternion vanillaRotation = new Quaternion();
    private final Vec3f vanillaOrigin = new Vec3f();
    private final Quaternion vanillaRestRotation = new Quaternion();
    private final Vec3f vanillaRestOrigin = new Vec3f();
    private final Vec3f vector = new Vec3f();

    /** Forgets every bone. */
    void clear()
    {
        bones.clear();
    }

    /** Adds a bone, after its parent. */
    void add(Bone bone)
    {
        bones.put(bone.name, bone);
    }

    @Nullable
    Bone get(@Nullable String name)
    {
        return name == null ? null : bones.get(name);
    }

    /** Opens the reader for this frame's animation of the entity. {@code pose} poses vanilla's parts as vanilla is about to. */
    void open(DefinedEntityData<?> data, float partialTicks, Runnable pose)
    {
        this.data = data;
        this.partialTicks = partialTicks;
        this.pose = pose;
        this.solved = false;
        this.failed = false;
    }

    /** Closes it: nothing is read until it's opened again. */
    void close()
    {
        this.data = null;
        this.pose = null;
    }

    @Override
    public boolean read(String name, Quaternion rotation, Vec3f offset, Vec3f scale)
    {
        if (data == null || failed)
        {
            return false;
        }
        scale.set(1, 1, 1);
        if (Skeleton.ROOT.equals(name))
        {
            DefinedRenderer.vanillaFrameAsRoot(data.getEntity(), data.getDefinition(), partialTicks, rotation, offset);
            return true;
        }
        Bone bone = bones.get(name);
        if (Skeleton.CENTER.equals(name) || (bone == null && data.getPartForName(name) instanceof OrientationComponent))
        {
            rotation.setIdentity();
            offset.set(0, 0, 0);
            return true;
        }
        if (bone == null || (bone.chain == null && !bone.drawnWithVanillaPart))
        {
            return false;
        }
        if (!solved)
        {
            try
            {
                pose.run();
            }
            catch (RuntimeException e)
            {
                failed = true;
                if (!warned)
                {
                    warned = true;
                    Core.LOG.log(Level.WARNING, "Couldn't read the vanilla pose of " + data.getEntity(), e);
                }
                return false;
            }
            solve();
            solved = true;
        }
        rotation.set(bone.rotation);
        offset.set(bone.offset);
        return true;
    }

    /** Works out every bone from how vanilla's parts stand now. */
    void solve()
    {
        for (Bone bone : bones.values())
        {
            solve(bone);
        }
    }

    /** Works out {@code bone}, whose parent is worked out already. */
    private void solve(Bone bone)
    {
        Bone parent = bone.parent;
        ModelPartTransform transform = data == null ? null : data.getPart(bone.name);
        float x = transform == null ? bone.position[0] : transform.position.x;
        float y = transform == null ? bone.position[1] : transform.position.y;
        float z = transform == null ? bone.position[2] : transform.position.z;
        boolean inherits = transform == null ? bone.inheritRotation : transform.inheritRotation;

        // At rest, as the definition places it. The model's space is a root bone's parent.
        //   frame = parent * translate(position) * [parent's rotation undone] * rest
        toFrameIn(bone.restRotation, bone.restOrigin, parent == null ? null : parent.restRotation, parent == null ? null : parent.restOrigin,
                bone.position[0], bone.position[1], bone.position[2], inherits, bone.rest);
        // As given here, at rest in its parent's frame.
        //   frame = parent * translate(position + offset) * [parent's rotation undone] * rest * rotation
        toFrameIn(bone.frameRotation, bone.frameOrigin, parent == null ? null : parent.frameRotation, parent == null ? null : parent.frameOrigin,
                x, y, z, inherits, bone.rest);
        bone.rotation.setIdentity();
        bone.offset.set(0, 0, 0);
        if (bone.chain == null)
        {
            return;
        }

        // Vanilla's frame for the part, posed (V) and as the model was made (V0).
        vanillaRotation.setIdentity();
        vanillaOrigin.set(0, 0, 0);
        vanillaRestRotation.setIdentity();
        vanillaRestOrigin.set(0, 0, 0);
        for (int i = 0; i < bone.chain.length; i++)
        {
            ModelRenderer part = bone.chain[i];
            float[] rest = VanillaRest.of(part);
            boolean yawFirst = bone.drawnBy[i] != null && bone.drawnBy[i].isTurnedYawFirst();
            vector.set(part.rotationPointX + part.offsetX * 16, part.rotationPointY + part.offsetY * 16, part.rotationPointZ + part.offsetZ * 16);
            append(vanillaRotation, vanillaOrigin, vector, part.rotateAngleX, part.rotateAngleY, part.rotateAngleZ, yawFirst);
            vector.set(rest[0] + rest[6], rest[1] + rest[7], rest[2] + rest[8]);
            append(vanillaRestRotation, vanillaRestOrigin, vector, rest[3], rest[4], rest[5], yawFirst);
        }

        // Where the bone goes in the part's frame.
        if (bone.shift != null)
        {
            vector.set(-bone.shift[0], -bone.shift[1], -bone.shift[2]);
            turn.setIdentity();
        }
        else
        {
            // V0^-1 * its rest origin, turned by the quarter turns between them at rest.
            vanillaRestRotation.conjugate();
            vector.set(bone.restOrigin.x - vanillaRestOrigin.x, bone.restOrigin.y - vanillaRestOrigin.y, bone.restOrigin.z - vanillaRestOrigin.z);
            rotate(vanillaRestRotation, vector);
            Quaternion.mul(vanillaRestRotation, bone.restRotation, turn);
            turn.set(nearestQuarterTurns(turn));
        }
        rotate(vanillaRotation, vector);
        vanillaOrigin.add(vector.x, vector.y, vector.z);
        Quaternion.mul(vanillaRotation, turn, vanillaRotation);

        // Its rotation is what's left of that past its frame at rest in its parent's.
        turn.set(bone.frameRotation);
        turn.conjugate();
        Quaternion.mul(turn, vanillaRotation, bone.rotation);
        // Its offset goes from where it sits in its parent's frame to there.
        bone.offset.set(vanillaOrigin.x - bone.frameOrigin.x, vanillaOrigin.y - bone.frameOrigin.y, vanillaOrigin.z - bone.frameOrigin.z);
        if (parent != null)
        {
            turn.set(parent.frameRotation);
            turn.conjugate();
            rotate(turn, bone.offset);
        }
        bone.frameRotation.set(vanillaRotation);
        bone.frameOrigin.set(vanillaOrigin.x, vanillaOrigin.y, vanillaOrigin.z);
    }

    /** Sets the frame {@code rotation}, {@code origin} to that of a bone at x, y, z in its parent's, with no pose of its own. */
    private static void toFrameIn(Quaternion rotation, Vec3f origin, @Nullable Quaternion parentRotation, @Nullable Vec3f parentOrigin,
                                  float x, float y, float z, boolean inherits, @Nullable Quaternion rest)
    {
        origin.set(x, y, z);
        rotation.setIdentity();
        if (parentRotation != null)
        {
            rotate(parentRotation, origin);
            origin.add(parentOrigin.x, parentOrigin.y, parentOrigin.z);
            if (inherits)
            {
                rotation.set(parentRotation);
            }
        }
        if (rest != null)
        {
            Quaternion.mul(rotation, rest, rotation);
        }
    }

    /**
     * Takes the frame {@code rotation}, {@code origin} on into a vanilla part's in it, as
     * {@code ModelRenderer.render} does: to {@code point} (which is overwritten), then turned about Z,
     * Y and X; or as {@code renderWithRotation} does, about Y, X and Z.
     */
    private static void append(Quaternion rotation, Vec3f origin, Vec3f point, float angleX, float angleY, float angleZ, boolean yawFirst)
    {
        rotate(rotation, point);
        origin.add(point.x, point.y, point.z);
        if (!yawFirst)
        {
            turnAbout(rotation, 0, 0, 1, angleZ);
        }
        turnAbout(rotation, 0, 1, 0, angleY);
        turnAbout(rotation, 1, 0, 0, angleX);
        if (yawFirst)
        {
            turnAbout(rotation, 0, 0, 1, angleZ);
        }
    }

    private static void turnAbout(Quaternion rotation, float x, float y, float z, float radians)
    {
        if (radians != 0)
        {
            float sin = (float) Math.sin(radians / 2);
            Quaternion.mul(rotation, new Quaternion(x * sin, y * sin, z * sin, (float) Math.cos(radians / 2)), rotation);
        }
    }

    /** Turns {@code v} by {@code q}, as GL does. */
    private static void rotate(Quaternion q, Vec3f v)
    {
        // v + 2w(q x v) + 2(q x (q x v))
        float cx = 2 * (q.y * v.z - q.z * v.y), cy = 2 * (q.z * v.x - q.x * v.z), cz = 2 * (q.x * v.y - q.y * v.x);
        v.set(v.x + q.w * cx + q.y * cz - q.z * cy, v.y + q.w * cy + q.z * cx - q.x * cz, v.z + q.w * cz + q.x * cy - q.y * cx);
    }

    /** The 24 turns that take the axes onto the axes. */
    private static final List<Quaternion> QUARTER_TURNS = quarterTurns();

    private static List<Quaternion> quarterTurns()
    {
        List<Quaternion> turns = new ArrayList<>();
        float quarter = (float) (Math.PI / 2);
        for (int i = 0; i < 64; i++)
        {
            Quaternion turn = new Quaternion();
            turn.setIdentity();
            turnAbout(turn, 1, 0, 0, (i & 3) * quarter);
            turnAbout(turn, 0, 1, 0, (i >> 2 & 3) * quarter);
            turnAbout(turn, 0, 0, 1, (i >> 4) * quarter);
            if (turns.stream().noneMatch(other -> Math.abs(dot(other, turn)) > 0.999F))
            {
                turns.add(turn);
            }
        }
        return turns;
    }

    /** The turn of {@link #QUARTER_TURNS} nearest {@code turn}. */
    private static Quaternion nearestQuarterTurns(Quaternion turn)
    {
        Quaternion nearest = QUARTER_TURNS.get(0);
        float best = -1;
        for (Quaternion candidate : QUARTER_TURNS)
        {
            float dot = Math.abs(dot(candidate, turn));
            if (dot > best)
            {
                best = dot;
                nearest = candidate;
            }
        }
        return nearest;
    }

    private static float dot(Quaternion a, Quaternion b)
    {
        return a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
    }

}
