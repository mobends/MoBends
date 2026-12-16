package goblinbob.mobends.mixin;

//? if >=26.1 {
/*import goblinbob.mobends.standard.kumo.Rowing;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoatRenderer.class)
public abstract class BoatRendererMixin {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V",
        at = @At("TAIL")
    )
    private void mobends$extractOars(AbstractBoat boat, BoatRenderState state, float partialTicks, CallbackInfo ci) {
        ((Rowing.Holder) state).mobends$setOars(Rowing.oarsOf(boat, partialTicks));
    }
}
*///?}
