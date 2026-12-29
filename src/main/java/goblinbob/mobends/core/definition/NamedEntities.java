package goblinbob.mobends.core.definition;

import goblinbob.mobends.core.compat.EntityIds;
import goblinbob.mobends.core.compat.SharedAssets;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The entities a model definition names ({@link EntityModelDefinition#entity}), those this version has. */
public final class NamedEntities
{

    private final List<Class<? extends EntityLivingBase>> classes = new ArrayList<>();
    private final Set<ResourceLocation> types = new HashSet<>();
    private Class<? extends EntityLivingBase> first;
    private String firstName;

    public NamedEntities(List<String> names) throws MalformedKumoTemplateException
    {
        for (String name : names)
        {
            boolean isId = name.indexOf(':') >= 0;
            Class<?> type = isId ? EntityIds.classOf(new ResourceLocation(name)) : classNamed(name);
            if (type == null || !EntityLivingBase.class.isAssignableFrom(type))
            {
                continue;
            }
            Class<? extends EntityLivingBase> living = type.asSubclass(EntityLivingBase.class);
            if (isId) types.add(new ResourceLocation(name));
            else classes.add(living);
            if (first == null)
            {
                first = living;
                firstName = name;
            }
        }
        if (first == null)
        {
            throw new MalformedKumoTemplateException("Its entity " + String.join(", ", names) + " is no living entity this version knows.");
        }
    }

    /** Looked up without initialising it, as a resource pack may name any class. */
    private static Class<?> classNamed(String name)
    {
        try
        {
            return Class.forName(SharedAssets.entityClass(name), false, NamedEntities.class.getClassLoader());
        }
        catch (ClassNotFoundException | LinkageError e)
        {
            return null;
        }
    }

    /** The class of the first of them, which the definition's key and its preview are of. */
    public Class<? extends EntityLivingBase> first()
    {
        return first;
    }

    /** The first of them, as the definition names it: 1.8.9 may have it as a variant of {@link #first()}. */
    public String firstName()
    {
        return firstName;
    }

    /** Whether it names {@code entity}: its type by id, or its class or a superclass of it. */
    public boolean contains(EntityLivingBase entity)
    {
        if (!types.isEmpty() && types.contains(EntityIds.of(entity)))
        {
            return true;
        }
        for (Class<? extends EntityLivingBase> type : classes)
        {
            if (type.isInstance(entity)) return true;
        }
        return false;
    }

}
