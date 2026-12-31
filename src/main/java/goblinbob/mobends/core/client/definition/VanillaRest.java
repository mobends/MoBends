package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.definition.DefinedFields;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelWolf;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RendererLivingEntity;

import java.util.Collection;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * How vanilla's model parts stood when their models were made. Posing a model overwrites it, and a
 * model can be posed before it's first mutated (a mob drawn vanilla until its type is switched on,
 * the player's own arm in first person), so it's noted once the renderers exist.
 */
public final class VanillaRest
{

    /** Per part: {x, y, z, rotateAngleX, rotateAngleY, rotateAngleZ, offsetX, offsetY, offsetZ}, offsets in model units. */
    private static final Map<ModelRenderer, float[]> RESTS = new WeakHashMap<>();

    private VanillaRest()
    {
    }

    /** Notes how the parts of the renderers' models stand now. */
    public static void capture(Collection<? extends Render<?>> renderers)
    {
        for (Render<?> renderer : renderers)
        {
            if (renderer instanceof RendererLivingEntity && ((RendererLivingEntity<?>) renderer).getMainModel() != null)
            {
                ((RendererLivingEntity<?>) renderer).getMainModel().boxList.forEach(VanillaRest::of);
            }
        }
    }

    /**
     * Vanilla makes a wolf's body and mane upright, and only lays them down as it poses them
     * ({@code setLivingAnimations}): a standing wolf's are how they rest.
     */
    static void stand(ModelWolf model)
    {
        lieAt(model, "wolfBody", 0, 14, 2);
        lieAt(model, "wolfMane", -1, 14, -3);
    }

    private static void lieAt(ModelWolf model, String field, float x, float y, float z)
    {
        RESTS.put((ModelRenderer) DefinedFields.part(ModelWolf.class, field).apply(model),
                new float[] { x, y, z, (float) (Math.PI / 2), 0, 0, 0, 0, 0 });
    }

    /** How the part stood when it was noted: now, if it never was (a renderer made or given another model since). */
    static float[] of(ModelRenderer part)
    {
        return RESTS.computeIfAbsent(part, VanillaRest::now);
    }

    /** How the part stands now. */
    static float[] now(ModelRenderer part)
    {
        return new float[] { part.rotationPointX, part.rotationPointY, part.rotationPointZ,
                part.rotateAngleX, part.rotateAngleY, part.rotateAngleZ,
                part.offsetX * 16, part.offsetY * 16, part.offsetZ * 16 };
    }

}
