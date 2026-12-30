package goblinbob.mobends.lab;

import goblinbob.mobends.core.compat.EntityIds;
import goblinbob.mobends.lab.sim.LabBootstrap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PreviewVariantsTest
{
    @Test
    void zombieVillagerPreviewSelectsTheVillagerModel() throws Exception
    {
        EntityZombie preview = (EntityZombie) preview("zombie_villager");
        assertTrue(preview.isVillager());
        assertEquals(new ResourceLocation("minecraft:zombie_villager"), EntityIds.of(preview));
    }

    @Test
    void witherSkeletonPreviewSelectsTheWitherSkinAndSize() throws Exception
    {
        EntitySkeleton preview = (EntitySkeleton) preview("wither_skeleton");
        assertEquals(1, preview.getSkeletonType());
        assertEquals(new ResourceLocation("minecraft:wither_skeleton"), EntityIds.of(preview));
    }

    @Test
    void everyVariantIsMadeAsTheTypeItIsMadeFor() throws Exception
    {
        for (String type : new String[] { "elder_guardian", "donkey", "mule", "zombie_horse", "skeleton_horse" })
        {
            assertEquals(new ResourceLocation("minecraft", type), EntityIds.of(preview(type)));
        }
    }

    @Test
    void ordinaryPreviewsKeepTheirOriginalVariant() throws Exception
    {
        assertFalse(((EntityZombie) preview("zombie")).isVillager());
        assertEquals(0, ((EntitySkeleton) preview("skeleton")).getSkeletonType());
    }

    /** The mob the shipped type previews, as EntityPreview makes it. */
    private static EntityLivingBase preview(String type) throws Exception
    {
        LabBootstrap.ensure();
        ResourceLocation mob = new ResourceLocation("minecraft", type);
        EntityLivingBase entity = (EntityLivingBase) EntityIds.classOf(mob).getConstructor(World.class).newInstance(new World());
        EntityIds.makeVariant(mob, entity);
        return entity;
    }
}
