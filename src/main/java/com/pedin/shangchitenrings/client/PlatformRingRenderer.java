package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.entity.PlatformRingEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

public class PlatformRingRenderer extends EntityRenderer<PlatformRingEntity, LaunchedRingRenderState> {
    private final ItemModelResolver itemModelResolver;

    public PlatformRingRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public LaunchedRingRenderState createRenderState() {
        return new LaunchedRingRenderState();
    }

    @Override
    public void extractRenderState(PlatformRingEntity entity, LaunchedRingRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.spinDeg = ((entity.tickCount + partialTick) * 14.0F) % 360.0F;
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
        // Original 1:1 Blockbench ring size ("dont change the ring size"), flat underfoot
        poseStack.translate(0.0F, 0.12F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDeg));
        state.ringState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraRenderState);
    }
}
