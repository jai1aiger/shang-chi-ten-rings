package com.pedin.shangchitenrings.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.client.BarrageCageManager;
import com.pedin.shangchitenrings.client.LivingEntityCageAccess;
import com.pedin.shangchitenrings.client.TenRingsClientUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void onExtractLivingCageState(T entity, S state, float partialTick, CallbackInfo ci) {
        LivingEntityCageAccess cage = (LivingEntityCageAccess) state;
        float progress = BarrageCageManager.getCageProgress(entity.getId());
        cage.shang_chi_ten_rings$setCageProgress(progress);
        cage.shang_chi_ten_rings$setCageSpinAngle(((entity.tickCount + partialTick) * 28.0F) % 360.0F);
        cage.shang_chi_ten_rings$setEntityId(entity.getId());

        if (progress >= 0.0F) {
            Minecraft.getInstance().getItemModelResolver().updateForNonLiving(
                    cage.shang_chi_ten_rings$getCageRingState(),
                    TenRingsClientUtil.getSingleRingStack(),
                    ItemDisplayContext.FIXED,
                    entity
            );
        } else {
            cage.shang_chi_ten_rings$getCageRingState().clear();
        }
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("TAIL")
    )
    private void onSubmitTargetEffects(
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        LivingEntityCageAccess cage = (LivingEntityCageAccess) state;
        ItemStackRenderState cageRing = cage.shang_chi_ten_rings$getCageRingState();
        if (cageRing.isEmpty()) return;

        float cageProg = cage.shang_chi_ten_rings$getCageProgress();
        if (cageProg >= 0.0F) {
            renderFinalBarrageCage(poseStack, collector, state, cageRing, cageProg, cage.shang_chi_ten_rings$getCageSpinAngle());
        }
    }

    @Unique
    private static void renderFinalBarrageCage(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LivingEntityRenderState state,
            ItemStackRenderState ringState,
            float progress,
            float spinAngle
    ) {
        float constrictRadius = Mth.lerp(Mth.clamp(progress * 2.2F, 0.0F, 1.0F), 1.34F, 0.52F);
        float centerHeight = Math.max(0.7F, state.boundingBoxHeight * 0.52F);

        for (int i = 0; i < 10; i++) {
            float yOff = ((i / 9.0F) - 0.5F) * Math.max(1.2F, state.boundingBoxHeight * 0.95F);
            float theta = (float) Math.toRadians(spinAngle * (i % 2 == 0 ? 1.0F : -1.0F) + i * 36.0F);

            poseStack.pushPose();
            poseStack.translate(0.0F, centerHeight + yOff, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.RAD_TO_DEG * theta));
            poseStack.mulPose(Axis.ZP.rotationDegrees((i % 3 - 1) * 18.0F));
            poseStack.scale(constrictRadius, 1.05F, constrictRadius);
            ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }
}
