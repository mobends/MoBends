package goblinbob.mobends.mixin;

//? if >=26.1 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import goblinbob.mobends.core.client.BendsLayers;
import goblinbob.mobends.core.client.BentRenderState;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.standard.client.renderer.entity.SwordTrail;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Bends living entities, on 26.x, where a renderer fills a render state from the entity, then submits
 * the state, and the models it submitted are drawn later in the frame: the entity's animation runs
 * once its state is filled ({@code EntityRendererMixin}), which carries the data it's bent by
 * ({@link BentRenderState}); the entity's frame is kept as it's submitted, and its layers run in
 * the bent body's frames, its sword trail after them. The models are drawn bent by {@code ModelFeatureRendererMixin}.
 ^/
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    /^* The pose as vanilla's {@code setupRotations} starts: the entity's frame, which the bent model is drawn in. ^/
    @WrapOperation(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V"
        )
    )
    private void mobends$keepEntityFrame(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state, PoseStack poseStack, float bodyYaw,
                                         float scale, Operation<Void> original) {
        BentRenderState bent = (BentRenderState) state;
        if (bent.mobends$bent() != null) {
            bent.mobends$entityFrame().set(poseStack.last().pose());
            bent.mobends$setBodyYaw(bodyYaw);
        }
        original.call(renderer, state, poseStack, bodyYaw, scale);
    }

    /^* Each layer submits in the frame of the bent part it's drawn on, kept with what it submits ({@code SubmitNodeCollectionMixin}). ^/
    @WrapOperation(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"
        )
    )
    private void mobends$submitLayerBent(RenderLayer<?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                         EntityRenderState state, float yRot, float xRot, Operation<Void> original) {
        BentRenderState bent = (BentRenderState) state;
        DefinedEntityData<?> data = bent.mobends$bent();
        if (data == null || bent.mobends$model() == null) {
            original.call(layer, poseStack, collector, lightCoords, state, yRot, xRot);
            return;
        }
        BendsLayers.Frame outer = BendsLayers.begin(data, bent.mobends$model(), layer, poseStack, bent.mobends$entityFrame(), bent.mobends$bodyYaw());
        try {
            original.call(layer, poseStack, collector, lightCoords, state, yRot, xRot);
        } finally {
            BendsLayers.end(outer);
        }
    }

    /^* Submits a bent entity's sword trail, after the entity and its layers. ^/
    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("TAIL")
    )
    private void mobends$submitTrail(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
                                     CallbackInfo ci) {
        BentRenderState bent = (BentRenderState) state;
        if (bent.mobends$bent() != null) {
            SwordTrail.submit(bent.mobends$bent(), bent.mobends$entityFrame(), bent.mobends$bodyYaw(), collector);
        }
    }
}
*///?} else {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import goblinbob.mobends.core.client.BendingEntityRenderer;
import goblinbob.mobends.core.client.BendsLayers;
import goblinbob.mobends.core.client.BendsRenderer;
import goblinbob.mobends.core.client.VanillaDraw;
import goblinbob.mobends.core.client.preview.PreviewWorld;
import goblinbob.mobends.core.definition.DefinedEntityData;
import goblinbob.mobends.standard.client.renderer.entity.SwordTrail;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

/**
 * Poses the entities Mo' Bends animates before vanilla turns them (with the vanilla model's pose for
 * {@code core:vanilla_pose} to read, {@link #mobends$poseVanilla}), and asks for Mo' Bends' parts to be
 * drawn in place of the vanilla model (by the model itself, see {@link BendsRenderer#markBentDraw}).
 * Each layer of a bent entity is drawn inside {@link BendsLayers#begin}, so the layers' mixins can
 * move what they draw onto the bent parts.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin implements BendingEntityRenderer {
    /**
     * The data of the entity this renderer is drawing, posed for this frame; null while it draws
     * one as vanilla does. A renderer draws one entity at a time, on the render thread.
     */
    @Unique
    @Nullable
    private DefinedEntityData<?> mobends$bent;

    /**
     * The pose as {@code setupRotations} starts, this render (the entity's position and scale), and
     * the body yaw vanilla turns it by: where 1.12's frame for the root and center bones is found again.
     */
    @Unique
    private final Matrix4f mobends$entityFrame = new Matrix4f();
    @Unique
    private float mobends$bodyYaw;

    @Override
    @Nullable
    public DefinedEntityData<?> mobends$bentData() {
        return mobends$bent;
    }

    /**
     * Turns {@code poseStack} as this render will turn the entity's frame further on: the renderer's
     * {@code setupRotations}, the flip, its {@code scale} and the shift down to the model's origin.
     */
    @Unique
    private void mobends$turn(LivingEntity entity, float partialTicks, float bob, float bodyYaw, PoseStack poseStack) {
        //? if >=1.21 {
        setupRotations(entity, poseStack, bob, bodyYaw, partialTicks, entity.getScale());
        //?} else {
        /*setupRotations(entity, poseStack, bob, bodyYaw, partialTicks);
        *///?}
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        scale(entity, poseStack, partialTicks);
        poseStack.translate(0.0F, -1.501F, 0.0F);
    }

    /** Vanilla has already set attackTime, riding and young, and computed the renderer's bob. */
    @Unique
    private static void mobends$poseVanilla(LivingEntity entity, EntityModel<LivingEntity> model, float partialTicks,
                                             float bob, BendsRenderer.RenderArguments args) {
        model.prepareMobModel(entity, args.limbSwing(), args.limbSwingAmount(), partialTicks);
        model.setupAnim(entity, args.limbSwing(), args.limbSwingAmount(), bob, args.netHeadYaw(), args.headPitch());
    }

    // An early read must not run a model's animation hooks twice. Only skip the ordinary calls
    // for the same model, in this render, after both early calls succeeded.
    @WrapWithCondition(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;prepareMobModel(Lnet/minecraft/world/entity/Entity;FFF)V")
    )
    private boolean mobends$needsPreparation(EntityModel<?> model, Entity entity, float swing, float amount, float partialTicks,
                                             @Share("posed") LocalRef<EntityModel<?>> posed) {
        return posed.get() != model;
    }

    @WrapWithCondition(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V")
    )
    private boolean mobends$needsAnimation(EntityModel<?> model, Entity entity, float swing, float amount, float bob, float yaw, float pitch,
                                           @Share("posed") LocalRef<EntityModel<?>> posed) {
        return posed.get() != model;
    }

    //? if >=1.21 {
    @Shadow
    protected abstract void setupRotations(LivingEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTicks, float scale);
    //?} else {
    /*@Shadow
    protected abstract void setupRotations(LivingEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTicks);
    *///?}

    @Shadow
    protected abstract void scale(LivingEntity entity, PoseStack poseStack, float partialTicks);

    /** A preview of the Mo' Bends menu has no name tag (the player's copy would show the player's name over it). */
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void mobends$hidePreviewName(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (PreviewWorld.isPreview(entity)) {
            cir.setReturnValue(false);
        }
    }

    /** Draws a bent entity's sword trail, after the entity and its layers. */
    @Inject(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("TAIL")
    )
    private void mobends$drawTrail(LivingEntity entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                                   CallbackInfo ci) {
        if (mobends$bent != null) {
            SwordTrail.draw(mobends$bent, mobends$entityFrame, mobends$bodyYaw, buffers);
        }
    }

    /** Animate after the renderer has prepared its model, in time to blend the swimming tilt and golem rock. */
    @WrapOperation(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(
            value = "INVOKE",
            //? if >=1.21 {
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"
            //?} else {
            /*target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"
            *///?}
        )
    )
    @SuppressWarnings("unchecked")
    //? if >=1.21 {
    private void mobends$keepEntityFrame(LivingEntityRenderer<?, ?> renderer, LivingEntity entity, PoseStack poseStack, float bob, float bodyYaw,
                                         float partialTicks, float scale, Operation<Void> original, @Share("posed") LocalRef<EntityModel<?>> posed) {
    //?} else {
    /*private void mobends$keepEntityFrame(LivingEntityRenderer<?, ?> renderer, LivingEntity entity, PoseStack poseStack, float bob, float bodyYaw,
                                         float partialTicks, Operation<Void> original, @Share("posed") LocalRef<EntityModel<?>> posed) {
    *///?}
        EntityModel<LivingEntity> model = (EntityModel<LivingEntity>) renderer.getModel();
        mobends$bent = BendsRenderer.beforeRender(entity, model, partialTicks, args -> new BendsRenderer.VanillaModel(() -> {
            mobends$poseVanilla(entity, model, partialTicks, bob, args);
            posed.set(model);
        }, turned -> mobends$turn(entity, partialTicks, bob, bodyYaw, turned), bodyYaw));
        if (mobends$bent != null) {
            mobends$entityFrame.set(poseStack.last().pose());
            mobends$bodyYaw = bodyYaw;
        }
        //? if >=1.21 {
        original.call(renderer, entity, poseStack, bob, bodyYaw, partialTicks, scale);
        //?} else {
        /*original.call(renderer, entity, poseStack, bob, bodyYaw, partialTicks);
        *///?}
    }

    /**
     * Marks the model's draw as bent for the model's own {@code renderToBuffer} to take
     * (mixin.AgeableListModelMixin), and always goes on with the call: other mods wrapping it run as
     * usual, whatever their order, and the bent parts draw with what they finally pass the model.
     */
    @WrapOperation(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(
            value = "INVOKE",
            //? if >=1.21 {
            target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            //?} else {
            /*target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"
            *///?}
        )
    )
    //? if >=1.21 {
    private void mobends$drawBent(EntityModel<?> model, PoseStack poseStack, VertexConsumer consumer, int packedLight, int packedOverlay, int color,
                                  Operation<Void> original) {
    //?} else {
    /*private void mobends$drawBent(EntityModel<?> model, PoseStack poseStack, VertexConsumer consumer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha, Operation<Void> original) {
        int color = VanillaDraw.argb(red, green, blue, alpha);
    *///?}
        DefinedEntityData<?> bent = mobends$bent;
        if (bent == null) {
            //? if >=1.21 {
            original.call(model, poseStack, consumer, packedLight, packedOverlay, color);
            //?} else {
            /*original.call(model, poseStack, consumer, packedLight, packedOverlay, red, green, blue, alpha);
            *///?}
            return;
        }
        BendsRenderer.markBentDraw(bent, model, mobends$entityFrame, mobends$bodyYaw);
        try {
            //? if >=1.21 {
            original.call(model, poseStack, consumer, packedLight, packedOverlay, color);
            //?} else {
            /*original.call(model, poseStack, consumer, packedLight, packedOverlay, red, green, blue, alpha);
            *///?}
            // A model that draws its parts its own way didn't take the mark: drawn bent now.
            BendsRenderer.drawIfSkipped(model, poseStack, consumer, packedLight, packedOverlay, color);
        } finally {
            BendsRenderer.clearBentDraw();
        }
    }

    /**
     * Lets each layer of a bent entity know where the bent parts are ({@link BendsLayers#begin}),
     * while it draws. The layer always runs, as do other mods' wrappers around it.
     */
    @WrapOperation(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"
        )
    )
    private void mobends$renderLayerBent(RenderLayer<?, ?> layer, PoseStack poseStack, MultiBufferSource buffers, int packedLight, Entity entity,
                                         float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                         Operation<Void> original) {
        DefinedEntityData<?> bent = mobends$bent;
        if (bent == null) {
            original.call(layer, poseStack, buffers, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            return;
        }
        EntityModel<?> model = ((LivingEntityRenderer<?, ?>) (Object) this).getModel();
        BendsLayers.Frame outer = BendsLayers.begin(bent, model, layer, poseStack, mobends$entityFrame, mobends$bodyYaw);
        try {
            original.call(layer, poseStack, buffers, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
        } finally {
            BendsLayers.end(outer);
        }
    }
}
//?}
