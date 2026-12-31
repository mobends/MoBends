package goblinbob.mobends.core.types;

import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.data.EntityData;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.core.kumo.MinecraftKumoOperations;
import goblinbob.mobends.core.kumo.option.OptionSet;
import goblinbob.mobends.core.types.selector.ISelectorCondition;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * A loaded type: while its selector holds for an entity, the entity is animated with this model
 * and animator (unless a type with precedence also holds, see {@link TypeOrder}).
 */
public class EntityType implements TypeOrder.Ranked
{

    private final String id;
    private final String source;
    @Nullable
    private final ISelectorCondition selector;
    /** The entity ids the selector names outside a negation, in file order: only a hint for the Settings window. */
    private final List<ResourceLocation> entityTypes;
    private final int specificity;
    /** The model; null for a type that keeps its entities vanilla. */
    @Nullable
    private final EntityBender<?> model;
    private final boolean vanilla;
    @Nullable
    private final ResourceLocation animator;
    /** The options the type file declares (besides its model definition's, which come through the entity's data). */
    private final OptionSet options;
    /** The resource pack it comes from, or null if it's a mod's. */
    @Nullable
    private final String resourcePack;
    private int rank;
    /** Off: the type is left out when picking the one that animates an entity. */
    private boolean enabled = true;
    /** The animators of the extensions of this type, in the order their layers go on top, and their options. */
    private final List<ResourceLocation> extensions = new ArrayList<>();
    private final List<OptionSet> extensionOptions = new ArrayList<>();

    /** Made when first asked for, and again when the extensions change. */
    @Nullable
    private EntityTypeRegistry.Selection selection;

    EntityType(String id, String source, @Nullable ISelectorCondition selector, int specificity, @Nullable EntityBender<?> model,
               boolean vanilla, @Nullable ResourceLocation animator, OptionSet options, @Nullable String resourcePack)
    {
        List<ResourceLocation> named = new ArrayList<>();
        if (selector != null)
        {
            selector.collectEntityTypes(named);
        }
        this.entityTypes = Collections.unmodifiableList(named);
        this.resourcePack = resourcePack;
        this.options = options;
        this.id = id;
        this.source = source;
        this.selector = selector;
        this.specificity = specificity;
        this.model = model;
        this.vanilla = vanilla;
        this.animator = animator;
    }

    @Override
    public String getId()
    {
        return id;
    }

    /** Where the type came from: the pack and the file. */
    public String getSource()
    {
        return source;
    }

    /** The resource pack it comes from, or null if it's a mod's. */
    @Nullable
    public String getResourcePack()
    {
        return resourcePack;
    }

    /** Whether the type is considered at all (its switch in the Settings window). */
    public boolean isEnabled()
    {
        return enabled;
    }

    void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    /** The key versions before 2.0 saved the mob's switch under ({@code mobends-minecraft:zombie}), or null if it has no mob. */
    @Nullable
    public String getLegacyKey()
    {
        ResourceLocation mob = getMob();
        if (mob == null)
        {
            return null;
        }
        String modId = new ResourceLocation(id).getResourceDomain();
        return modId + "-" + (MinecraftKumoOperations.PLAYER.equals(mob) ? "player" : mob.toString());
    }

    @Override
    public int getRank()
    {
        return rank;
    }

    public void setRank(int rank)
    {
        this.rank = rank;
    }

    @Override
    public int getSpecificity()
    {
        return specificity;
    }

    public boolean isVanilla()
    {
        return vanilla;
    }

    @Nullable
    public EntityBender<?> getModel()
    {
        return model;
    }

    @Nullable
    public ResourceLocation getAnimator()
    {
        return animator;
    }

    /** The options the type file declares. */
    public OptionSet getOptions()
    {
        return options;
    }

    public boolean matches(EntityLivingBase entity)
    {
        return selector == null || selector.test(entity);
    }

    /** False if the selector's answer for an entity can change, so it has to be asked every frame. */
    public boolean isStable()
    {
        return selector == null || selector.isStable();
    }

    /** The entity ids the selector names outside a negation, in file order; empty if it names none. */
    public Collection<ResourceLocation> getEntityTypes()
    {
        return entityTypes;
    }

    /**
     * The mob that stands for the type in the Settings window: the first its selector names that
     * this version has. A type that names none ({@code {"core:player_name": ["Notch"]}}) gets its
     * model's. Null if every mob it names is missing here.
     */
    @Nullable
    public ResourceLocation getMob()
    {
        for (ResourceLocation entityType : entityTypes)
        {
            if (isKnownMob(entityType)) return entityType;
        }
        return entityTypes.isEmpty() && model != null ? model.getMob() : null;
    }

    /** Whether every mob the selector names is one this version (or the installed mods) doesn't have, so it can't apply. */
    public boolean isForMissingMobs()
    {
        return !entityTypes.isEmpty() && getMob() == null;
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

    /** The name of its mob, or its id if it has none. */
    public String getLocalizedName()
    {
        ResourceLocation mob = getMob();
        if (mob == null)
        {
            return id;
        }
        if (model != null && model.getUnlocalizedName() != null && mob.equals(model.getMob()))
        {
            return I18n.format(model.getUnlocalizedName());
        }
        if (MinecraftKumoOperations.PLAYER.equals(mob))
        {
            return I18n.format("mobends.player");
        }
        return I18n.format("entity." + EntityList.getTranslationName(mob) + ".name");
    }

    /** Whether the Order window shows the two together: they can apply to the same entity, as far as their selectors say. */
    boolean mayCompeteWith(EntityType other)
    {
        if (entityTypes.isEmpty() || other.entityTypes.isEmpty())
        {
            return vanilla || other.vanilla || model == other.model;
        }
        return !Collections.disjoint(entityTypes, other.entityTypes);
    }

    /** What this type does to an entity it applies to. */
    public EntityTypeRegistry.Selection selection()
    {
        if (selection == null)
        {
            selection = new EntityTypeRegistry.Selection(this, model, model == null ? null : dataFactoryFor(model));
        }
        return selection;
    }

    /** This type's extensions, in the order their layers go on (see {@link Extension#inLayerOrder}). */
    void setExtensions(List<Extension> ordered)
    {
        List<ResourceLocation> animators = new ArrayList<>();
        List<OptionSet> options = new ArrayList<>();
        for (Extension extension : ordered)
        {
            animators.add(extension.getAnimator());
            options.add(extension.getOptions());
        }
        if (!animators.equals(extensions) || !sameOptions(options))
        {
            extensions.clear();
            extensions.addAll(animators);
            extensionOptions.clear();
            extensionOptions.addAll(options);
            selection = null;
        }
    }

    private boolean sameOptions(List<OptionSet> options)
    {
        if (options.size() != extensionOptions.size())
        {
            return false;
        }
        for (int i = 0; i < options.size(); i++)
        {
            if (options.get(i) != extensionOptions.get(i)) return false;
        }
        return true;
    }

    public List<ResourceLocation> getExtensions()
    {
        return Collections.unmodifiableList(extensions);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private IEntityDataFactory<?> dataFactoryFor(EntityBender<?> bender)
    {
        IEntityDataFactory defaultFactory = bender.getDefaultDataFactory();
        if (animator == null && extensions.isEmpty() && options.isEmpty())
        {
            // Types that keep the model's animator share the entity's data.
            return defaultFactory;
        }
        List<ResourceLocation> overlays = new ArrayList<>(extensions);
        List<OptionSet> overlayOptions = new ArrayList<>(extensionOptions);
        return (IEntityDataFactory) entity -> {
            EntityData<?> data = defaultFactory.createEntityData(entity);
            data.setAnimator(animator, overlays, options, overlayOptions);
            return data;
        };
    }

}
