package goblinbob.mobends.core.client.definition;

import goblinbob.mobends.MoBends;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.core.definition.EntityModelDefinition;
import goblinbob.mobends.core.definition.ModelDefinitions;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * The entities Mo' Bends animates, each made from a model definition (1.12's benders) that a type
 * file names ({@link #forTypeFile}). Which one an entity gets is its type's choice
 * ({@code core.types.EntityTypeRegistry}).
 */
public final class DefinedEntities {
    /** The folder of the model definitions, which their keys leave out. */
    private static final String MODELS = "bends/models/";

    /** Made for the type files since the last reload, in the order they were first named. */
    private static final List<DefinedEntity> FROM_TYPES = new ArrayList<>();

    private DefinedEntities() {
    }

    /** Every defined entity, made for the type files since the last reload. */
    public static List<DefinedEntity> all() {
        return new ArrayList<>(FROM_TYPES);
    }

    /**
     * The defined entity of the model definition at {@code location}, which a type file names:
     * the one already made under the same key (for another type), else a new one, which lives
     * until the next reload.
     *
     * @throws Exception if the definition can't be loaded
     */
    public static DefinedEntity forTypeFile(ResourceLocation location) throws Exception {
        DefinedEntity made = new DefinedEntity(location.getNamespace(), location);
        made.loadOrThrow();
        DefinedEntity existing = byKey(made.key());
        if (existing != null) {
            return existing;
        }
        FROM_TYPES.add(made);
        return made;
    }

    /** The defined entity with this key ({@code mobends:zombie}), or null if none (that loads) has it. */
    @Nullable
    public static DefinedEntity byKey(String key) {
        for (DefinedEntity defined : FROM_TYPES) {
            if (key.equals(defined.key())) {
                return defined;
            }
        }
        return null;
    }

    /** Forgets the entities made for type files: they're made again, their definitions read anew (after a resource reload). */
    public static void clearCache() {
        FROM_TYPES.clear();
    }

    /** An entity made from a model definition, which is read when it is first needed. */
    public static final class DefinedEntity {
        private final String namespace;
        private final ResourceLocation location;
        /** Makes the entity's data from its definition. */
        private final IEntityDataFactory<LivingEntity> dataFactory;
        @Nullable
        private EntityModelDefinition definition;
        @Nullable
        private String key;
        /** Whether the definition failed to load (logged once), until the next reload. */
        private boolean failed;
        /** Whether it was said that the definition's model has no counterpart here, until the next reload. */
        private boolean warnedModel;

        private DefinedEntity(String namespace, ResourceLocation location) {
            this.namespace = namespace;
            this.location = location;
            this.dataFactory = entity -> new DefinedEntityData<>(definition(), entity);
        }

        public ResourceLocation location() {
            return location;
        }

        /** The factory of the entity's data when its type keeps the definition's animator. */
        public IEntityDataFactory<LivingEntity> dataFactory() {
            return dataFactory;
        }

        /** The definition; only called once {@link #key()} has loaded it. */
        public EntityModelDefinition definition() {
            if (definition == null) {
                throw new IllegalStateException("The model definition " + location + " isn't loaded.");
            }
            return definition;
        }

        /**
         * Its key, shared by all types using this model: the namespace of its definition, and the
         * definition's {@code key}, or else the path of its file
         * ({@code mobends:bends/models/zombie.json} is {@code mobends:zombie}); null if the
         * definition can't be loaded.
         */
        @Nullable
        public String key() {
            ensureLoaded();
            return key;
        }

        /**
         * Whether the definition bends {@code model}, the entity's renderer's: any model if it names
         * none, else one of the class it names ({@link EntityModelDefinition#modelClass()}). A class
         * not loaded here (a 1.12 model without a counterpart on this version, or a mod's that isn't
         * installed) is said once; the entity is drawn as vanilla.
         */
        public boolean bends(EntityModel<?> model) {
            EntityModelDefinition loaded = definition();
            if (loaded.model == null) {
                return true;
            }
            Class<?> modelClass = loaded.modelClass();
            if (modelClass == null && !warnedModel) {
                warnedModel = true;
                MoBends.LOGGER.warn("Model definition {}: its model {} isn't a model class of Minecraft {} or an installed mod; the entity is drawn as vanilla.",
                        location, loaded.model, MoBends.MINECRAFT);
            }
            return modelClass != null && modelClass.isInstance(model);
        }

        private void ensureLoaded() {
            if (definition == null && !failed) {
                try {
                    loadOrThrow();
                } catch (Exception e) {
                    failed = true;
                    MoBends.LOGGER.error("Mo' Bends: could not load the model definition {}: {}", location, e.getMessage(), e);
                }
            }
        }

        private void loadOrThrow() throws Exception {
            definition = ModelDefinitions.INSTANCE.load(location);
            key = namespace + ":" + (definition.key != null ? definition.key : defaultKey(location));
        }

        /** The name in the key of a definition without one: its file's path in {@code bends/models/}, without the extension. */
        private static String defaultKey(ResourceLocation location) {
            String path = location.getPath();
            if (path.startsWith(MODELS)) {
                path = path.substring(MODELS.length());
            }
            return path.endsWith(".json") ? path.substring(0, path.length() - ".json".length()) : path;
        }
    }
}
