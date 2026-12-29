package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.bender.DefaultEntityBender;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.compat.EntityIds;
import goblinbob.mobends.core.compat.SharedAssets;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.definition.ModelDefinitions;
import goblinbob.mobends.core.definition.NamedEntities;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import java.util.function.Supplier;
import java.util.logging.Level;

/** Makes the animated entity (bender) of a model definition, for the type that names it. */
public final class DefinedBenders
{

    private DefinedBenders()
    {
    }

    /**
     * The bender of the model definition at {@code location} ({@code definition} is it as loaded
     * now), not registered yet. Its key is prefixed with {@code modId}. The entity's data, model and
     * renderer read the definition again whenever they are made (after a reload, or when the server
     * changes what resource packs may do), so the geometry always comes from where it's allowed to.
     */
    @SuppressWarnings("unchecked")
    public static <E extends EntityLivingBase> EntityBender<E> createBender(String modId, ResourceLocation location, EntityModelDefinition definition) throws MalformedKumoTemplateException
    {
        NamedEntities entities = new NamedEntities(definition.entity);
        Class<E> entityClass = (Class<E>) entities.first();
        Supplier<EntityModelDefinition> current = () -> {
            try
            {
                return ModelDefinitions.INSTANCE.load(location);
            }
            catch (Exception e)
            {
                Core.LOG.log(Level.WARNING, "Could not load the model definition " + location + " again, keeping the one loaded first: " + e.getMessage());
                return definition;
            }
        };
        String key = definition.key;
        String unlocalizedName = definition.unlocalizedName;
        if (key == null && entities.firstName().indexOf(':') >= 0)
        {
            // By the id: a class can be several types here (a wither skeleton is a skeleton).
            ResourceLocation id = new ResourceLocation(entities.firstName());
            key = "minecraft".equals(id.getResourceDomain()) ? id.getResourcePath() : id.getResourceDomain() + "/" + id.getResourcePath();
            unlocalizedName = EntityIds.translationKey(entityClass);
        }
        EntityBender<E> bender = new DefaultEntityBender<E>(modId, key, unlocalizedName, entityClass,
                entity -> DefinedEntityData.create(current.get(), entity),
                () -> new DefinedMutator<>(current.get()),
                new DefinedRenderer<>(current)) {
            @Override
            public void preparePreview(EntityLivingBase entity)
            {
                SharedAssets.preparePreview(entities.firstName(), entity);
            }

            @Override
            public boolean animates(EntityLivingBase entity)
            {
                return entities.contains(entity);
            }
        };
        bender.setOptions(() -> current.get().options());
        return bender;
    }

}
