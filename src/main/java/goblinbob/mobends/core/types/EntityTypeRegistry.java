package goblinbob.mobends.core.types;

import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.CoreClient;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.configuration.CoreClientConfig;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.core.client.AnimationPolicy;
import goblinbob.mobends.core.kumo.MinecraftKumoOperations;
import goblinbob.mobends.core.network.ResourcePackPolicy;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Every entity type, one for each type file found in {@code assets/<namespace>/bends/types/} of
 * every mod and resource pack, Mo' Bends' own mobs included. Decides which type animates an entity
 * (see {@code docs/guide/kumo/reference/types-and-extensions.md} on main).
 */
public class EntityTypeRegistry
{

    public static final EntityTypeRegistry INSTANCE = new EntityTypeRegistry();

    private final Map<String, EntityType> types = new LinkedHashMap<>();
    private final Map<String, Extension> extensions = new LinkedHashMap<>();
    private boolean loaded;

    /** What a type does to an entity: the bender (null: vanilla) and the factory of the entity's data. */
    public static final class Selection
    {
        public final EntityType type;
        @Nullable
        public final EntityBender<?> bender;
        @Nullable
        public final IEntityDataFactory<?> dataFactory;

        Selection(EntityType type, @Nullable EntityBender<?> bender, @Nullable IEntityDataFactory<?> dataFactory)
        {
            this.type = type;
            this.bender = bender;
            this.dataFactory = dataFactory;
        }
    }

    /**
     * The types that can apply to one entity: the stable ones whose selector held (decided once),
     * and the unstable ones, asked again every frame.
     */
    public static final class Candidates
    {
        public static final Candidates NONE = new Candidates(Collections.emptyList(), Collections.emptyList());

        private final List<EntityType> unstable;
        /** The first of the stable types whose selector held. */
        @Nullable
        private final EntityType bestStable;

        Candidates(List<EntityType> matched, List<EntityType> unstable)
        {
            this.unstable = unstable;
            this.bestStable = TypeOrder.first(matched);
        }

        /** The selection of the type that applies to the entity, or null if it stays vanilla. */
        @Nullable
        public Selection select(EntityLivingBase entity)
        {
            EntityType winner = bestStable;
            for (EntityType type : unstable)
            {
                if (type.matches(entity) && (winner == null || TypeOrder.PRECEDENCE.compare(type, winner) < 0))
                {
                    winner = type;
                }
            }
            if (winner == null)
            {
                return null;
            }
            Selection selection = winner.selection();
            return selection.bender == null ? null : selection;
        }
    }

    /** Finds the types that can apply to the entity. */
    public Candidates candidatesFor(EntityLivingBase entity)
    {
        ensureLoaded();
        List<EntityType> matched = new ArrayList<>();
        List<EntityType> unstable = new ArrayList<>();
        for (EntityType type : types.values())
        {
            if (!type.isStable())
            {
                unstable.add(type);
            }
            else if (type.matches(entity))
            {
                matched.add(type);
            }
        }
        return matched.isEmpty() && unstable.isEmpty() ? Candidates.NONE : new Candidates(matched, unstable);
    }

    /** The types no longer match the registered benders: they load again on next use. */
    public void markStale()
    {
        loaded = false;
        EntityBenderRegistry.instance.clearCache();
    }

    public void ensureLoaded()
    {
        if (!loaded)
        {
            reload();
        }
    }

    /**
     * (Re)loads every type, from the type files. They are read first, the bender of every model one names by path made, and only then
     * are the types built: a type naming a model by key finds it whichever type file named its
     * definition, before or after it.
     */
    public void reload()
    {
        loaded = true;
        CoreClientConfig config = CoreClient.getInstance() != null ? CoreClient.getInstance().getConfiguration() : null;
        EntityBenderRegistry benders = EntityBenderRegistry.instance;
        benders.removeTypeBenders();
        types.clear();

        ResourcePackPolicy policy = AnimationPolicy.INSTANCE.current();
        List<TypeFiles.Read> read = new ArrayList<>();
        for (TypeFileDiscovery.TypeFile file : TypeFileDiscovery.discover("types"))
        {
            if (!file.trusted && policy == ResourcePackPolicy.DENY)
            {
                Core.LOG.info("The server denies resource packs' animation: ignoring the type " + file.source);
                continue;
            }
            try
            {
                TypeFiles.Read type = TypeFiles.read(file, policy);
                if (type != null)
                {
                    read.add(type);
                }
            }
            catch (Exception | StackOverflowError e)
            {
                Core.LOG.log(Level.SEVERE, "Could not load the type " + file.source, e);
            }
        }
        for (TypeFiles.Read type : read)
        {
            try
            {
                add(TypeFiles.build(type));
            }
            catch (Exception | StackOverflowError e)
            {
                Core.LOG.log(Level.SEVERE, "Could not load the type " + type.file.source, e);
            }
        }

        settleBenders();
        if (config != null)
        {
            // Now that they have their mobs, which settings from before 2.0 are found by.
            benders.applyConfiguration(config);
            for (EntityType type : types.values())
            {
                type.setRank(config.getTypeRank(type.getId()));
            }
        }
        int extensionCount = loadExtensions(config);
        benders.clearCache();
        Core.LOG.info(String.format("Loaded %d entity types and %d extensions", types.size(), extensionCount));
    }

    /**
     * Gives each model the type its switch is saved under (the one that brought it, unless another
     * type with its id took its place) and the mob that stands for it in the Settings window, and
     * removes the models no type uses.
     */
    private void settleBenders()
    {
        for (EntityBender<?> bender : new ArrayList<>(EntityBenderRegistry.instance.getRegistered()))
        {
            List<EntityType> users = new ArrayList<>();
            for (EntityType type : types.values())
            {
                if (type.getModel() == bender)
                {
                    users.add(type.getId().equals(bender.getTypeId()) ? 0 : users.size(), type);
                }
            }
            if (users.isEmpty())
            {
                EntityBenderRegistry.instance.removeTypeBender(bender);
                continue;
            }
            bender.setTypeId(users.get(0).getId());
            bender.setMob(users.stream().flatMap(type -> type.getEntityTypes().stream())
                    .filter(EntityTypeRegistry::isKnownMob).findFirst().orElse(null));
        }
    }

    private static boolean isKnownMob(ResourceLocation id)
    {
        if (MinecraftKumoOperations.PLAYER.equals(id))
        {
            return true;
        }
        Class<? extends Entity> type = EntityList.getClass(id);
        return type != null && EntityLivingBase.class.isAssignableFrom(type);
    }

    /** Loads every extension, with its rank, and gives each type its own; returns how many there are. */
    private int loadExtensions(@Nullable CoreClientConfig config)
    {
        extensions.clear();
        ResourcePackPolicy policy = AnimationPolicy.INSTANCE.current();
        for (TypeFileDiscovery.TypeFile file : TypeFileDiscovery.discover("extensions"))
        {
            if (!file.trusted && policy == ResourcePackPolicy.DENY)
            {
                Core.LOG.info("The server denies resource packs' animation: ignoring the extension " + file.source);
                continue;
            }
            try
            {
                Extension extension = TypeFiles.loadExtension(file, config);
                if (extension == null)
                {
                    continue;
                }
                if (!types.containsKey(extension.getTypeId()))
                {
                    Core.LOG.warning(String.format("The extension '%s' (%s) extends the type '%s', which doesn't exist.", extension.getId(), file.source, extension.getTypeId()));
                    continue;
                }
                Extension overridden = extensions.put(extension.getId(), extension);
                if (overridden != null)
                {
                    Core.LOG.warning(String.format("Two extensions have the id '%s': using %s, ignoring %s", extension.getId(), extension.getSource(), overridden.getSource()));
                }
            }
            catch (Exception | StackOverflowError e)
            {
                Core.LOG.log(Level.SEVERE, "Could not load the extension " + file.source, e);
            }
        }
        applyExtensions();
        return extensions.size();
    }

    /** Gives every type its extensions, in the order their layers go on. */
    private void applyExtensions()
    {
        for (EntityType type : types.values())
        {
            List<Extension> own = new ArrayList<>();
            for (Extension extension : extensions.values())
            {
                if (extension.getTypeId().equals(type.getId())) own.add(extension);
            }
            type.setExtensions(Extension.inLayerOrder(own));
        }
    }

    /** Adds a type; one found later (in a higher-priority pack) replaces one with the same id. */
    private void add(EntityType type)
    {
        EntityType overridden = types.put(type.getId(), type);
        if (overridden != null)
        {
            Core.LOG.warning(String.format("Two types have the id '%s': using %s, ignoring %s", type.getId(), type.getSource(), overridden.getSource()));
        }
    }

    public List<EntityType> getTypes()
    {
        ensureLoaded();
        return new ArrayList<>(types.values());
    }

    /**
     * The types that can animate the entities of this bender, in precedence order: those with it as
     * the model, and those that keep entities vanilla where they could get it: for an entity type
     * one of its types names, or for any entity, if they name no entity type.
     */
    public List<EntityType> getTypesFor(EntityBender<?> bender)
    {
        ensureLoaded();
        List<EntityType> found = new ArrayList<>();
        Set<ResourceLocation> entityTypes = new HashSet<>();
        for (EntityType type : types.values())
        {
            if (type.getModel() == bender)
            {
                found.add(type);
                entityTypes.addAll(type.getEntityTypes());
            }
        }
        for (EntityType type : types.values())
        {
            if (!type.isVanilla())
            {
                continue;
            }
            Collection<ResourceLocation> named = type.getEntityTypes();
            if (named.isEmpty() || !Collections.disjoint(named, entityTypes))
            {
                found.add(type);
            }
        }
        found.sort(TypeOrder.PRECEDENCE);
        return found;
    }

    /**
     * The selection that animates the entity with {@code bender}: of the bender's types (see
     * {@link #getTypesFor}), the first whose selector holds for the entity, or else the first that
     * can apply to it at all. Null if none gives it that bender. For previews, which show a bender
     * whatever type would win for the entity.
     */
    @Nullable
    public Selection selectionAs(EntityBender<?> bender, EntityLivingBase entity)
    {
        Selection fallback = null;
        for (EntityType type : getTypesFor(bender))
        {
            Selection selection = type.selection();
            if (selection.bender != bender)
            {
                continue;
            }
            if (type.matches(entity))
            {
                return selection;
            }
            if (fallback == null)
            {
                fallback = selection;
            }
        }
        return fallback;
    }

    /** Ranks the types so {@code order} holds (the first gets precedence) and stores the ranks in the config. */
    public void setOrder(List<EntityType> order)
    {
        CoreClientConfig config = CoreClient.getInstance().getConfiguration();
        for (EntityType type : TypeOrder.rankInOrder(order))
        {
            config.setTypeRank(type.getId(), type.getRank());
        }
        EntityBenderRegistry.instance.clearCache();
    }

    /** Puts the types back to rank 0, so specificity and ids decide again. */
    public void resetRanks(List<EntityType> types)
    {
        CoreClientConfig config = CoreClient.getInstance().getConfiguration();
        for (EntityType type : types)
        {
            type.setRank(0);
            config.clearTypeRank(type.getId());
        }
        EntityBenderRegistry.instance.clearCache();
    }

    /** The extensions of the types that can animate this bender's entities, in precedence order (the first goes on top). */
    public List<Extension> getExtensionsFor(EntityBender<?> bender)
    {
        Set<String> typeIds = new HashSet<>();
        for (EntityType type : getTypesFor(bender))
        {
            typeIds.add(type.getId());
        }
        List<Extension> found = new ArrayList<>();
        for (Extension extension : extensions.values())
        {
            if (typeIds.contains(extension.getTypeId())) found.add(extension);
        }
        found.sort(TypeOrder.PRECEDENCE);
        return found;
    }

    /** Ranks the extensions so {@code order} holds (the first one highest, so on top) and stores the ranks. */
    public void setExtensionOrder(List<Extension> order)
    {
        CoreClientConfig config = CoreClient.getInstance().getConfiguration();
        for (Extension extension : TypeOrder.rankInOrder(order))
        {
            config.setExtensionRank(extension.getId(), extension.getRank());
        }
        applyExtensions();
        EntityBenderRegistry.instance.clearCache();
    }

    /** Puts the extensions back to rank 0, so their ids decide the order again. */
    public void resetExtensionRanks(List<Extension> order)
    {
        CoreClientConfig config = CoreClient.getInstance().getConfiguration();
        for (Extension extension : order)
        {
            extension.setRank(0);
            config.clearExtensionRank(extension.getId());
        }
        applyExtensions();
        EntityBenderRegistry.instance.clearCache();
    }

}
