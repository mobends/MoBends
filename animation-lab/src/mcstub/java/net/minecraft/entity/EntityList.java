package net.minecraft.entity;

import net.minecraft.entity.monster.*;
import net.minecraft.entity.passive.*;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** The registry ids of the lab's entities. */
public class EntityList
{
    private static final Map<Class<? extends Entity>, ResourceLocation> IDS = new HashMap<>();
    private static final Map<ResourceLocation, Class<? extends Entity>> CLASSES = new HashMap<>();

    static
    {
        register("zombie", EntityZombie.class);
        register("zombie_villager", EntityZombieVillager.class);
        register("zombie_pigman", EntityPigZombie.class);
        register("skeleton", EntitySkeleton.class);
        register("stray", EntityStray.class);
        register("spider", EntitySpider.class);
        register("squid", EntitySquid.class);
        register("wolf", EntityWolf.class);
        register("chicken", EntityChicken.class);
        register("villager_golem", EntityIronGolem.class);
    }

    private static void register(String name, Class<? extends Entity> type)
    {
        ResourceLocation id = new ResourceLocation("minecraft", name);
        IDS.put(type, id);
        CLASSES.put(id, type);
    }

    public static ResourceLocation getKey(Entity entity)
    {
        return IDS.get(entity.getClass());
    }

    public static Class<? extends Entity> getClass(ResourceLocation id)
    {
        return CLASSES.get(id);
    }
}
