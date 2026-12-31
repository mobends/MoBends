package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.data.RemoteFlight;
import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.data.EntityData;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.math.vector.Vec3f;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.player.EntityPlayer;

import java.util.function.Supplier;

/** The mutated renderer of a defined mob: the default one with the definition's child scale and sneak offset. */
public class DefinedRenderer<E extends EntityLivingBase> extends MutatedRenderer<E>
{

    private final Supplier<EntityModelDefinition> definition;

    public DefinedRenderer(Supplier<EntityModelDefinition> definition)
    {
        this.definition = definition;
    }

    @Override
    protected float getChildScale()
    {
        return definition.get().childScale;
    }

    @Override
    protected void transformLocally(E entity, EntityData<?> data, float partialTicks)
    {
        EntityModelDefinition.RendererSettings settings = definition.get().renderer;
        float offset = sneakOffset(entity, settings);
        if (offset != 0)
        {
            GlStateManager.translate(0F, offset * scale, 0F);
        }
        float rock = undoneRock(entity, settings, partialTicks);
        if (rock != 0)
        {
            GlStateManager.rotate(rock, 0.0F, 0.0F, 1.0F);
        }
    }

    /** How far a sneaking entity is raised, in model units. */
    private static float sneakOffset(EntityLivingBase entity, EntityModelDefinition.RendererSettings settings)
    {
        if (!entity.isSneaking())
        {
            return 0;
        }
        boolean flying = entity instanceof EntityPlayer && RemoteFlight.isFlying((EntityPlayer) entity);
        return flying && settings.flyingSneakOffset != null ? settings.flyingSneakOffset : settings.sneakOffset;
    }

    /**
     * The pose of the root bone that draws the bent entity in vanilla's frame for it: without what
     * {@link #transformLocally} does right after the root and the center, the sneak offset and then the
     * rock undone. For a {@code core:vanilla_pose} node to give the entity; as the root's pose, it
     * blends into and out of the animator's like any bone's.
     */
    static void vanillaFrameAsRoot(EntityLivingBase entity, EntityModelDefinition definition, float partialTicks, Quaternion rotation, Vec3f position)
    {
        rotation.setFromAxisAngle(0, 0, 1, (float) Math.toRadians(-undoneRock(entity, definition.renderer, partialTicks)));
        // Undone right after the root turned: along the axis it turned to. A baby's root moves less.
        float rootScale = entity.isChild() ? definition.childScale : 1;
        float raised = rootScale == 0 ? 0 : sneakOffset(entity, definition.renderer) / rootScale;
        position.set(2 * rotation.z * rotation.w * raised, -(1 - 2 * rotation.z * rotation.z) * raised, 0);
    }

    /**
     * The turn about Z (degrees) that undoes the rock RenderIronGolem gives the model while it walks, if
     * the definition asks for it (applyRotations: 6.5 degrees about Z on a triangle wave of the limb swing), right before vanilla applies it.
     * Between here and there vanilla turns the model by 180 degrees about Y (this renderer's turn by
     * the body's yaw and vanilla's by 180 minus it), which turns a rotation about Z into one the
     * other way: so the same angle, here, undoes it.
     */
    private static float undoneRock(EntityLivingBase entity, EntityModelDefinition.RendererSettings settings, float partialTicks)
    {
        if (!settings.undoVanillaRock || !(entity instanceof EntityIronGolem) || entity.limbSwingAmount < 0.01D)
        {
            return 0;
        }
        float swing = entity.limbSwing - entity.limbSwingAmount * (1.0F - partialTicks) + 6.0F;
        float wave = (Math.abs(swing % 13.0F - 6.5F) - 3.25F) / 3.25F;
        return 6.5F * wave;
    }

}
