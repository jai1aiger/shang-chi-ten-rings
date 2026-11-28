package com.pedin.shangchitenrings.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.client.BarrageCageManager;
import com.pedin.shangchitenrings.client.LivingEntityCageAccess;
import com.pedin.shangchitenrings.client.TenRingsAvatarRenderStateAccess;
import com.pedin.shangchitenrings.client.TenRingsClientUtil;
import com.pedin.shangchitenrings.network.TenRingsStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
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
    private void onSubmitTenRingsFormations(
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        // 1. Final Barrage 10-Ring Cage constricting around targeted LivingEntity!
        LivingEntityCageAccess cage = (LivingEntityCageAccess) state;
        float cageProg = cage.shang_chi_ten_rings$getCageProgress();
        if (cageProg >= 0.0F) {
            ItemStackRenderState cageRing = cage.shang_chi_ten_rings$getCageRingState();
            if (!cageRing.isEmpty()) {
                renderFinalBarrageCage(poseStack, collector, state, cageRing, cageProg, cage.shang_chi_ten_rings$getCageSpinAngle());
            }
        }

        if (!(state instanceof AvatarRenderState avatarState)) {
            return;
        }
        TenRingsAvatarRenderStateAccess access = (TenRingsAvatarRenderStateAccess) avatarState;
        if (!access.shang_chi_ten_rings$isAwakened()) {
            return;
        }

        int mode = access.shang_chi_ten_rings$getVisualMode();
        ItemStackRenderState ringState = access.shang_chi_ten_rings$getSingleRingState();
        if (ringState.isEmpty()) {
            return;
        }

        float time = access.shang_chi_ten_rings$getAnimTick();
        if (mode == TenRingsStatePayload.MODE_DEFENSE_DOME) {
            renderDefenseHalfCircleDome(poseStack, collector, avatarState, ringState, time);
        } else if (mode == TenRingsStatePayload.MODE_GOD_DUST) {
            renderGodDustRandomOrbits(poseStack, collector, avatarState, ringState, time);
        } else if (mode == TenRingsStatePayload.MODE_GOD_HALO) {
            renderGodVerticalBackHalo(poseStack, collector, avatarState, ringState, time);
        }
    }

    @Unique
    private static void renderDefenseHalfCircleDome(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            AvatarRenderState state,
            ItemStackRenderState ringState,
            float time
    ) {
        // Ability 1: All 10 rings rotate around the player forming a half-circle / dome protective shield
        float spin = time * 10.0F;
        for (int i = 0; i < 10; i++) {
            float theta = (float) (i * (Math.PI / 5.0D) + Math.toRadians(spin));
            float arcPitch = (i % 5) * 28.0F - 56.0F;
            float domeRadius = 1.48F;
            float ringY = 0.85F + 0.55F * Mth.sin((float) (theta * 1.5F + i));

            poseStack.pushPose();
            poseStack.translate(
                    Mth.cos(theta) * domeRadius,
                    ringY,
                    Mth.sin(theta) * domeRadius
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(-Mth.RAD_TO_DEG * theta + 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(72.0F + arcPitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(spin * 1.4F));
            poseStack.scale(0.88F, 0.88F, 0.88F);
            ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    @Unique
    private static void renderGodDustRandomOrbits(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            AvatarRenderState state,
            ItemStackRenderState ringState,
            float time
    ) {
        // Ability 4A: 10 glowing rings spinning rapidly in varied 3D circular trajectories through dark dust cloud
        for (int i = 0; i < 10; i++) {
            float speed = 14.0F + (i % 3) * 5.0F;
            float phase = (float) (i * 0.628318D + Math.toRadians(time * speed));
            float tiltX = (i * 37) % 180 - 90.0F;
            float tiltZ = (i * 53) % 140 - 70.0F;
            float radius = 1.55F + (i % 3) * 0.24F;

            poseStack.pushPose();
            poseStack.translate(0.0F, 1.05F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(tiltX));
            poseStack.mulPose(Axis.ZP.rotationDegrees(tiltZ));
            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.RAD_TO_DEG * phase));
            poseStack.translate(radius, 0.0F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 22.0F + i * 36.0F));
            poseStack.scale(0.85F, 0.85F, 0.85F);
            ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    @Unique
    private static void renderGodVerticalBackHalo(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            AvatarRenderState state,
            ItemStackRenderState ringState,
            float time
    ) {
        // Ability 4B: Slow-motion vertical circular clockwise halo behind player's lower back
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.94F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
        poseStack.translate(0.0F, 0.0F, -0.44F);

        float haloAngleOffset = -(time * 2.2F) % 360.0F; // Slow clockwise rotation
        float haloRadius = 0.86F;

        for (int i = 0; i < 10; i++) {
            float theta = (float) Math.toRadians(i * 36.0F + haloAngleOffset);
            float x = Mth.cos(theta) * haloRadius;
            float y = Mth.sin(theta) * haloRadius;

            poseStack.pushPose();
            poseStack.translate(x, y, 0.0F);
            // Each ring aligned cleanly tangent/facing along the vertical circular ring halo
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees((time * 4.0F + i * 36.0F) % 360.0F));
            poseStack.scale(0.68F, 0.68F, 0.68F);
            ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        poseStack.popPose();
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
