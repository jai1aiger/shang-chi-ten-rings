package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.entity.LaunchedRingEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

public class LaunchedRingRenderer extends EntityRenderer<LaunchedRingEntity, LaunchedRingRenderState> {
    private final ItemModelResolver itemModelResolver;

    public LaunchedRingRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public LaunchedRingRenderState createRenderState() {
        return new LaunchedRingRenderState();
    }

    @Override
    public void extractRenderState(LaunchedRingEntity entity, LaunchedRingRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.mode = entity.getMode();
        state.yRot = entity.getYRot(partialTick);
        state.spinDeg = ((entity.tickCount + partialTick) * (state.mode == LaunchedRingEntity.MODE_FINAL_BARRAGE ? 42.0F : 34.0F)) % 360.0F;
        this.itemModelResolver.updateForNonLiving(
                state.ringState,
                TenRingsClientUtil.getSingleRingStack(),
                ItemDisplayContext.FIXED,
                entity
        );
    }

    @Override
    public void submit(
            LaunchedRingRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState
    ) {
        if (state.ringState.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));

        if (state.mode == LaunchedRingEntity.MODE_FINAL_BARRAGE) {
            // Render all 10 vertical/tilted supersonic rings flying together in tight spiral formation
            for (int i = 0; i < 10; i++) {
                poseStack.pushPose();
                float a = (float) ((Math.PI * 2.0D * i) / 10.0D + Math.toRadians(state.spinDeg * 0.65F));
                float r = 0.28F;
                float depthOffset = (i - 4.5F) * 0.14F;
                poseStack.translate(Mth.cos(a) * r, Mth.sin(a) * r, depthOffset);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F + Mth.sin(a) * 14.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDeg + i * 36.0F));
                poseStack.scale(0.95F, 0.95F, 0.95F);
                state.ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
        } else if (state.mode == LaunchedRingEntity.MODE_WIND_BURST) {
            // Horizontal slam ring downward into ground
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDeg));
            poseStack.scale(1.30F, 1.30F, 1.30F);
            state.ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        } else {
            // Long-range thrown ring slicing horizontally with crisp aerodynamic roll
            poseStack.mulPose(Axis.ZP.rotationDegrees(10.0F * Mth.sin((float) Math.toRadians(state.spinDeg * 0.5F))));
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDeg));
            poseStack.scale(1.10F, 1.10F, 1.10F);
            state.ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraRenderState);
    }
}
