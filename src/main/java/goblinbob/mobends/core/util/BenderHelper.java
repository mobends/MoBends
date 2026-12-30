package goblinbob.mobends.core.util;

import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.data.LivingEntityData;
import goblinbob.mobends.core.mutators.Mutator;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;

public class BenderHelper
{

    /**
     * Whether a type that is switched on animates the entity.
     */
    public static boolean isEntityAnimated(EntityLivingBase entity)
    {
        return EntityBenderRegistry.instance.getSelection(entity) != null;
    }

    public static <D extends LivingEntityData<E>, E extends EntityLivingBase> D getData(E entity, RendererLivingEntity<? extends EntityLivingBase> renderer)
    {
        final EntityBender<EntityLivingBase> entityBender = EntityBenderRegistry.instance.getForEntity(entity);

        if (entityBender == null)
            return null;

        final Mutator<D, E, ?> mutator = (Mutator<D, E, ?>) entityBender.getMutator(renderer);

        if (mutator == null)
            return null;

        return mutator.getData(entity);
    }

}
