package goblinbob.mobends.core.client.preview;

import goblinbob.mobends.core.compat.EntityIds;
import goblinbob.mobends.core.compat.RenderPartialTicks;
import goblinbob.mobends.core.compat.Living;
import goblinbob.mobends.core.Core;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.types.EntityType;
import goblinbob.mobends.core.types.EntityTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A type's mob, animated in a frame of the Settings window: the one that stands for the type
 * (see {@link EntityType#getMob}; the player's own copy for players), standing in a
 * {@link PreviewWorld}, drawn orthographically from three quarters above and fit to the frame by its hitbox. It idles, or walks in place while
 * {@link #tick(boolean) asked to}, and carries an arm swing through when made to swing. A mob that
 * can't be made or drawn shows its spawn egg instead.
 */
public class EntityPreview
{

    /** How far the mob is turned from facing the viewer, and how far the view looks down at it. */
    private static final float YAW = 35F;
    private static final float TILT = 20F;
    /** Blocks per tick, about a mob's walking pace. */
    private static final double WALK_SPEED = 0.2D;
    /** Ticks an arm swing takes, as EntityLivingBase#getArmSwingAnimationEnd without haste or fatigue. */
    private static final int SWING_TICKS = 6;

    @Nullable
    private final PreviewWorld world;
    /** What it shows, for the log. */
    private final String name;
    @Nullable
    private final ResourceLocation mob;
    private final Function<EntityLivingBase, EntityTypeRegistry.Selection> selection;
    /** Called with the entity once it is made, before it is first drawn. */
    private final Consumer<EntityLivingBase> setUp;

    private boolean made;
    @Nullable
    private EntityLivingBase entity;
    /** Drawn when there is no entity: the mob's spawn egg, or nothing (a question mark) if it has none. */
    @Nullable
    private ItemStack fallbackIcon;

    /**
     * The type's own animation, even where its selector doesn't hold for the preview (a type for one player's name).
     *
     * @param world Where the mob stands; null to always show the fallback.
     */
    public EntityPreview(@Nullable PreviewWorld world, EntityType type)
    {
        this.world = world;
        this.name = type.getId();
        this.mob = type.getMob();
        this.selection = entity -> type.selection();
        this.setUp = entity -> {};
    }

    /**
     * A mob on the bender's model, animated by whichever of its types suits it.
     *
     * @param setUp Called with the entity once it is made, before it is first drawn.
     */
    public EntityPreview(@Nullable PreviewWorld world, EntityBender<?> bender, Consumer<EntityLivingBase> setUp)
    {
        this.world = world;
        this.name = bender.getKey();
        this.mob = bender.getMob();
        this.selection = entity -> EntityTypeRegistry.INSTANCE.selectionAs(bender, entity);
        this.setUp = setUp;
    }

    /** The entity shown, once it is made (on the first draw); null before, or if it can't be. */
    @Nullable
    public EntityLivingBase getEntity()
    {
        return entity;
    }

    /** Advances the mob by a tick: walking forward if {@code walking}, else standing still. */
    public void tick(boolean walking)
    {
        if (entity == null)
        {
            return;
        }

        entity.ticksExisted++;
        entity.prevPosX = entity.lastTickPosX = entity.posX;
        entity.prevPosY = entity.lastTickPosY = entity.posY;
        entity.prevPosZ = entity.lastTickPosZ = entity.posZ;

        // Forward is where the mob faces (yaw 0: +z), as the animators tell from the motion.
        final double speed = walking ? WALK_SPEED : 0D;
        entity.setPosition(entity.posX, entity.posY, entity.posZ + speed);
        entity.onGround = true;

        // As EntityLivingBase#onLivingUpdate swings the limbs.
        entity.prevLimbSwingAmount = entity.limbSwingAmount;
        final float swing = Math.min((float) speed * 4F, 1F);
        entity.limbSwingAmount += (swing - entity.limbSwingAmount) * 0.4F;
        entity.limbSwing += entity.limbSwingAmount;

        // As EntityLivingBase#updateArmSwingProgress carries a swing (begun by swingArm) through.
        entity.prevSwingProgress = entity.swingProgress;
        if (entity.isSwingInProgress && ++entity.swingProgressInt >= SWING_TICKS)
        {
            entity.isSwingInProgress = false;
        }
        if (!entity.isSwingInProgress)
        {
            entity.swingProgressInt = 0;
        }
        entity.swingProgress = (float) entity.swingProgressInt / SWING_TICKS;

        if (entity instanceof EntityPlayer)
        {
            // The cape follows these; left behind, it would fly up.
            final EntityPlayer player = (EntityPlayer) entity;
            player.prevChasingPosX = player.chasingPosX = player.posX;
            player.prevChasingPosY = player.chasingPosY = player.posY;
            player.prevChasingPosZ = player.chasingPosZ = player.posZ;
        }
    }

    /**
     * Draws the mob centered on the origin, fit in a square {@code size} wide. Clears the depth
     * buffer before and after, so it is to be drawn clipped to its frame (see UIScissorHelper).
     */
    public void draw(int size, float partialTicks)
    {
        if (!made)
        {
            made = true;
            entity = world != null ? make(world) : null;
            if (entity == null)
            {
                fallbackIcon = spawnEggOf(mob);
            }
        }

        GlStateManager.depthMask(true);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        if (entity != null)
        {
            final int matrixDepth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
            try
            {
                drawEntity(entity, size, partialTicks);
            }
            catch (Throwable e)
            {
                Core.LOG.warning("Unable to draw the preview of " + name + ": " + e);
                world.remove(entity);
                entity = null;
                fallbackIcon = spawnEggOf(mob);
                // The render stopped halfway: what it pushed is left on the stack.
                while (GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH) > matrixDepth)
                {
                    GlStateManager.popMatrix();
                }
                finishEntityDraw();
            }
        }
        else
        {
            drawFallback(size);
        }
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    private static void drawEntity(EntityLivingBase entity, int size, float partialTicks)
    {
        final RenderManager renderManager = Minecraft.getMinecraft().getRenderManager();

        // The hitbox's outline from the view, an upright box turned by YAW and seen from TILT above.
        final float spread = Math.abs(MathHelper.cos(YAW * 0.017453292F)) + Math.abs(MathHelper.sin(YAW * 0.017453292F));
        final float width = entity.width * spread;
        final float height = entity.height * MathHelper.cos(TILT * 0.017453292F) + width * MathHelper.sin(TILT * 0.017453292F);
        final float scale = size / Math.max(Math.max(width, height), 0.1F);

        GlStateManager.enableDepth();
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        // In front of the frame, and up the right way (as GuiInventory#drawEntityOnScreen).
        GlStateManager.translate(0F, 0F, 100F);
        GlStateManager.scale(-scale, scale, scale);
        GlStateManager.rotate(180F, 0F, 0F, 1F);
        GlStateManager.rotate(135F, 0F, 1F, 0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135F, 0F, 1F, 0F);
        GlStateManager.rotate(TILT, 1F, 0F, 0F);
        GlStateManager.rotate(YAW, 0F, 1F, 0F);
        // Turned about the hitbox's center, which lands on the origin.
        GlStateManager.translate(0F, -entity.height / 2F, 0F);

        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        renderManager.setPlayerViewY(180F);
        renderManager.setRenderShadow(false);
        try
        {
            RenderPartialTicks.drawingWith(partialTicks, () -> renderManager.doRenderEntity(entity, 0D, 0D, 0D, 0F, partialTicks, false));
        }
        finally
        {
            renderManager.setRenderShadow(true);
        }

        GlStateManager.popMatrix();
        finishEntityDraw();
    }

    private static void finishEntityDraw()
    {
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private void drawFallback(int size)
    {
        final Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.pushMatrix();
        if (fallbackIcon != null)
        {
            final float scale = size / 16F;
            GlStateManager.scale(scale, scale, 1F);
            GlStateManager.translate(-8F, -8F, 0F);
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(fallbackIcon, 0, 0);
            RenderHelper.disableStandardItemLighting();
        }
        else
        {
            GlStateManager.scale(2F, 2F, 1F);
            mc.fontRendererObj.drawStringWithShadow("?", -mc.fontRendererObj.getStringWidth("?") / 2F + 0.5F, -3.5F, 0x808080);
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** The entity shown, registered with the preview world; null if one can't be made. */
    @Nullable
    private EntityLivingBase make(PreviewWorld world)
    {
        try
        {
            final EntityLivingBase made = mob == null ? null : construct(world, mob);
            if (made == null)
            {
                Core.LOG.warning("Unable to preview " + name + ": " + (mob == null ? "it names no mob this version has." : "no " + mob + " can be made."));
                return null;
            }
            world.register(made, selection.apply(made));
            setUp.accept(made);
            return made;
        }
        catch (Throwable e)
        {
            Core.LOG.warning("Unable to preview " + name + ": " + e);
            return null;
        }
    }

    @Nullable
    private static EntityLivingBase construct(PreviewWorld world, ResourceLocation mob) throws ReflectiveOperationException
    {
        if (EntityIds.PLAYER.equals(mob))
        {
            final EntityPlayer player = Minecraft.getMinecraft().thePlayer;
            return player == null ? null : new PreviewPlayer(world, player);
        }
        final Class<? extends Entity> type = EntityIds.classOf(mob);
        if (type == null)
        {
            return null;
        }
        final EntityLivingBase made = (EntityLivingBase) type.getConstructor(World.class).newInstance(world);
        EntityIds.makeVariant(mob, made);
        return made;
    }

    @Nullable
    private static ItemStack spawnEggOf(@Nullable ResourceLocation mob)
    {
        final Class<? extends Entity> type = mob == null ? null : EntityIds.classOf(mob);
        final String name = type == null ? null : EntityList.classToStringMapping.get(type);
        if (name == null || !EntityList.isStringValidEntityName(name))
        {
            return null;
        }
        // 1.8.9's spawn eggs are told apart by damage: the entity's numeric id.
        final int id = EntityList.getIDFromString(name);
        if (!EntityList.entityEggs.containsKey(id))
        {
            return null;
        }
        return new ItemStack(Items.spawn_egg, 1, id);
    }

    /** A copy of the player: their skin, the parts of it they show, their hand and what they hold and wear. */
    private static class PreviewPlayer extends EntityOtherPlayerMP
    {

        PreviewPlayer(World world, EntityPlayer source)
        {
            super(world, source.getGameProfile());
            // The parts of the skin shown (EntityPlayer's watched byte 10).
            this.getDataWatcher().updateObject(10, source.getDataWatcher().getWatchableObjectByte(10));
            // 0 is the held item, 1 to 4 the armour from the feet up.
            for (int slot = 0; slot <= 4; ++slot)
            {
                this.setCurrentItemOrArmor(slot, ItemStack.copyItemStack(source.getEquipmentInSlot(slot)));
            }
        }

    }

}
