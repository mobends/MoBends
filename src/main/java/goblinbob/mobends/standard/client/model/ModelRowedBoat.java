package goblinbob.mobends.standard.client.model;

import goblinbob.mobends.standard.kumo.Rowing;
import net.minecraft.client.model.ModelBoat;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderBoat;
import net.minecraft.entity.item.EntityBoat;

/** Vanilla's boat, whose oars are drawn where the hands of an animated rower hold them ({@link Rowing}). */
public class ModelRowedBoat extends ModelBoat
{

    /** Where vanilla has the oarlocks along the boat. */
    private final float vanillaOarlock = paddles[0].rotationPointX;

    /** Gives vanilla's boat renderer this model, unless another mod replaced the renderer or its model. */
    public static void install(Render<?> renderer)
    {
        if (renderer instanceof RenderBoat && ((RenderBoat) renderer).modelBoat.getClass() == ModelBoat.class)
        {
            ((RenderBoat) renderer).modelBoat = new ModelRowedBoat();
        }
    }

    @Override
    protected void renderPaddle(EntityBoat boat, int side, float scale, float partialTicks)
    {
        ModelRenderer oar = paddles[side];
        if (!Rowing.holdsOars(boat))
        {
            oar.rotationPointX = vanillaOarlock;
            super.renderPaddle(boat, side, scale, partialTicks);
            return;
        }
        float rowingTime = boat.getRowingTime(side, partialTicks);
        oar.rotationPointX = Rowing.oarlock(boat);
        oar.rotateAngleX = Rowing.pitch(rowingTime);
        oar.rotateAngleY = side == 0 ? Rowing.yaw(rowingTime) : (float) Math.PI - Rowing.yaw(rowingTime);
        oar.render(scale);
    }

}
