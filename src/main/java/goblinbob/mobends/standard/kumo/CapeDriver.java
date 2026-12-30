package goblinbob.mobends.standard.kumo;

import goblinbob.mobends.core.data.RemoteFlight;
import goblinbob.mobends.core.client.event.DataUpdateHandler;
import goblinbob.mobends.core.kumo.pose.IPoseItem;
import goblinbob.mobends.core.kumo.pose.ItemEffects;
import goblinbob.mobends.core.kumo.pose.Pose;
import goblinbob.mobends.core.kumo.pose.PoseMath;
import goblinbob.mobends.core.kumo.pose.Skeleton;
import goblinbob.mobends.core.kumo.state.IKumoContext;
import goblinbob.mobends.core.kumo.state.IKumoInstancingContext;
import goblinbob.mobends.core.kumo.state.template.MalformedKumoTemplateException;
import goblinbob.mobends.core.kumo.state.template.pose.DriverItemTemplate;
import goblinbob.mobends.core.math.Quaternion;
import goblinbob.mobends.core.data.LivingEntityData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

/**
 * The player's cape ({@code {"mobends:cape": {...}}}): the vanilla chasing-position physics,
 * written as the cape's rotation, for any player. Its ripple is the entity's {@code capeWave}
 * component ({@link goblinbob.mobends.standard.data.CapeWave}). It follows over
 * {@link #DEFAULT_SMOOTHING} ticks unless the item's {@code @smoothing} says otherwise.
 */
public class CapeDriver implements IPoseItem
{

    public static final float DEFAULT_SMOOTHING = 2F;

    private final int slot;
    private final int[] written;
    private final ItemEffects effects;
    private final Quaternion rotation = new Quaternion();
    private final Quaternion temp = new Quaternion();

    public CapeDriver(int slot, ItemEffects effects)
    {
        this.slot = slot;
        this.written = new int[] { slot };
        this.effects = effects;
    }

    public static IPoseItem create(IKumoInstancingContext context, Skeleton skeleton, Template template) throws MalformedKumoTemplateException
    {
        ItemEffects effects = new ItemEffects(context.getExpressionScope(), skeleton, template.smoothing, template.vectorModes, template.snap);
        String bone = template.bone == null ? "cape" : template.bone;
        int slot = skeleton.indexOf(bone);
        // It writes the cape's rotation: its @smoothing and @snap go to that.
        effects.writes(slot, true, false);
        effects.requireWritten("mobends:cape '" + bone + "'");
        return new CapeDriver(slot, effects.isEmpty() ? null : effects);
    }

    @Override
    public void apply(Pose pose, IKumoContext context, float elapsedTicks) throws MalformedKumoTemplateException
    {
        if (!(context.getSubject() instanceof LivingEntityData) || !(((LivingEntityData<?>) context.getSubject()).getEntity() instanceof EntityPlayer))
        {
            return;
        }
        EntityPlayer player = (EntityPlayer) ((LivingEntityData<?>) context.getSubject()).getEntity();

        final double partialTicks = DataUpdateHandler.partialTicks;
        double d0 = player.prevChasingPosX + (player.chasingPosX - player.prevChasingPosX) * partialTicks - (player.prevPosX + (player.posX - player.prevPosX) * partialTicks);
        double d1 = player.prevChasingPosY + (player.chasingPosY - player.prevChasingPosY) * partialTicks - (player.prevPosY + (player.posY - player.prevPosY) * partialTicks);
        double d2 = player.prevChasingPosZ + (player.chasingPosZ - player.prevChasingPosZ) * partialTicks - (player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks);
        double f = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
        double d3 = Math.sin(f * 0.017453292);
        double d4 = -Math.cos(f * 0.017453292);
        double f1 = d1 * 10.0;
        f1 = MathHelper.clamp_double(f1, -6.0F, 32.0F);
        float f2 = (float) (d0 * d3 + d2 * d4) * 100.0F;
        float f3 = (float) (d0 * d4 - d2 * d3) * 100.0F;

        if (f2 < 0.0F)
        {
            f2 = 0.0F;
        }

        double f4 = player.prevCameraYaw + (player.cameraYaw - player.prevCameraYaw) * partialTicks;
        f1 = f1 + Math.sin((player.prevDistanceWalkedModified + (player.distanceWalkedModified - player.prevDistanceWalkedModified) * partialTicks) * 6.0F) * 32.0F * f4;

        if (player.isSneaking())
        {
            f1 += 25.0F;
        }

        if (RemoteFlight.isFlying(player) && player.isSprinting())
        {
            // Streams straight back.
            rotation.setIdentity();
        }
        else
        {
            // Lifted about X, then swayed about Z and Y by the sideways motion.
            PoseMath.axisAngleDegrees(1, 0, 0, (float) (6.0F + f2 / 2.0F + f1), rotation);
            PoseMath.axisAngleDegrees(0, 0, 1, f3 / 2.0F, temp);
            Quaternion.mul(temp, rotation, rotation);
            PoseMath.axisAngleDegrees(0, 1, 0, -f3 / 2.0F, temp);
            Quaternion.mul(temp, rotation, rotation);
        }

        pose.composeRotation(slot, rotation, Pose.Space.OVERRIDE);
        pose.get(slot).smoothing = DEFAULT_SMOOTHING;
        if (effects != null)
        {
            effects.apply(pose, written, context);
        }
    }

    @Override
    public void onNodeStarted(IKumoContext context)
    {
    }

    @Override
    public void advance(IKumoContext context, float deltaTime)
    {
    }

    public static class Template extends DriverItemTemplate
    {
        /** The cape's bone; null for "cape". */
        public String bone;
    }

}
