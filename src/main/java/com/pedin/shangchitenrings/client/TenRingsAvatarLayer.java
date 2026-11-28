package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;

public class TenRingsAvatarLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public TenRingsAvatarLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            AvatarRenderState state,
            float yRot,
            float xRot
    ) {
        if (state.isInvisible) {
            return;
        }
        TenRingsAvatarRenderStateAccess access = (TenRingsAvatarRenderStateAccess) state;

        if (access.shang_chi_ten_rings$getRightCount() > 0) {
            ItemStackRenderState rightState = access.shang_chi_ten_rings$getRightForearmState();
            if (!rightState.isEmpty()) {
                renderForearmStack(poseStack, collector, state, rightState, HumanoidArm.RIGHT);
            }
        }

        if (access.shang_chi_ten_rings$getLeftCount() > 0) {
            ItemStackRenderState leftState = access.shang_chi_ten_rings$getLeftForearmState();
            if (!leftState.isEmpty()) {
                renderForearmStack(poseStack, collector, state, leftState, HumanoidArm.LEFT);
            }
        }
    }

    private void renderForearmStack(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            AvatarRenderState state,
            ItemStackRenderState itemState,
            HumanoidArm arm
    ) {
        poseStack.pushPose();
        getParentModel().translateToHand(state, arm, poseStack);
        // Shift from arm shoulder pivot down to the lower forearm/wrist center (-1/+1px X, +6.8px Y)
        float armOffsetX = (arm == HumanoidArm.RIGHT ? -1.0F : 1.0F) / 16.0F;
        poseStack.translate(armOffsetX, 6.8F / 16.0F, 0.0F);
        poseStack.scale(0.95F, 0.95F, 0.95F);
        // Fullbright light so the cyan mystical glyphs & sparks glow brightly along both arms
        itemState.submit(poseStack, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
