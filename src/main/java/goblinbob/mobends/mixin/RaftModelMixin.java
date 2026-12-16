package goblinbob.mobends.mixin;

//? if <26.1 {
import goblinbob.mobends.standard.kumo.Rowing;
import net.minecraft.client.model.RaftModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RaftModel.class)
public abstract class RaftModelMixin {
    @Shadow
    @Final
    private ModelPart leftPaddle;

    @Shadow
    @Final
    private ModelPart rightPaddle;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/vehicle/Boat;FFFFF)V", at = @At("TAIL"))
    private void mobends$placeOars(Boat boat, float partialTicks, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
                                   CallbackInfo ci) {
        Rowing.place(Rowing.oarsOf(boat, partialTicks), leftPaddle, rightPaddle);
    }
}
//?}
