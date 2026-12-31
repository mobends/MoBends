package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.Core;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.logging.Level;

/**
 * What a renderer poses its model with as the entity's age: the ticks it has existed, or what the
 * renderer has it be instead (a wolf's tail angle, how far a chicken's wings are out).
 */
final class AnimationAge
{

    private static final Method HANDLE_ROTATION_FLOAT = ReflectionHelper.findMethod(RendererLivingEntity.class, null,
            new String[] { "handleRotationFloat", "func_77044_a" }, EntityLivingBase.class, float.class);
    private static boolean warned;

    private AnimationAge()
    {
    }

    static float of(RendererLivingEntity<?> renderer, EntityLivingBase entity, float partialTicks)
    {
        try
        {
            return (Float) HANDLE_ROTATION_FLOAT.invoke(renderer, entity, partialTicks);
        }
        catch (IllegalAccessException | InvocationTargetException e)
        {
            if (!warned)
            {
                warned = true;
                Core.LOG.log(Level.WARNING, "Couldn't ask " + renderer + " for the age it animates " + entity + " with", e);
            }
            return entity.ticksExisted + partialTicks;
        }
    }

}
