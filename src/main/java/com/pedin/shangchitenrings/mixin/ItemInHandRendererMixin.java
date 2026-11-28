package com.pedin.shangchitenrings.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.client.ClientRingStateStore;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow
    @Final
    private EntityRenderDispatcher entityRenderDispatcher;

    @Shadow
    public abstract void renderItem(
            LivingEntity entity,
            ItemStack itemStack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    );

    @Inject(
            method = "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onSubmitHandsWithItems(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!ModItems.hasAwakenedTenRings(player)) {
            return;
        }
        ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(player.getUUID());
        float slamAge = entry.slamAgeTicks();
        if (slamAge < 0.0F) {
            return;
        }

        // First-person God Mode Double-Arm Overhead Ground Slam!
        ci.cancel();

        float xBob = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float yBob = Mth.lerp(partialTick, player.yBobO, player.yBob);
        poseStack.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partialTick) - xBob) * 0.1F));
        poseStack.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partialTick) - yBob) * 0.1F));

        float ty;
        float tz;
        float xDeg;

        if (slamAge < 6.0F) {
            float u = 1.0F - (float) Math.pow(1.0F - Mth.clamp(slamAge / 6.0F, 0.0F, 1.0F), 3.0D);
            ty = Mth.lerp(u, -0.52F, 0.18F);
            tz = Mth.lerp(u, -0.82F, -0.72F);
            xDeg = Mth.lerp(u, -14.0F, 28.0F);
        } else if (slamAge < 9.0F) {
            float c = Mth.clamp((slamAge - 6.0F) / 3.0F, 0.0F, 1.0F);
            c = c * c;
            ty = Mth.lerp(c, 0.18F, -0.72F);
            tz = Mth.lerp(c, -0.72F, -1.05F);
            xDeg = Mth.lerp(c, 28.0F, -92.0F);
        } else if (slamAge < 13.0F) {
            float vib = slamAge < 11.2F ? Mth.sin((slamAge - 9.0F) * 9.0F) * 0.03F : 0.0F;
            ty = -0.72F + vib;
            tz = -1.05F;
            xDeg = -92.0F;
        } else {
            float r = 1.0F - (float) Math.pow(1.0F - Mth.clamp((slamAge - 13.0F) / 3.0F, 0.0F, 1.0F), 3.0D);
            ty = Mth.lerp(r, -0.72F, -0.52F);
            tz = Mth.lerp(r, -1.05F, -0.82F);
            xDeg = Mth.lerp(r, -92.0F, -20.0F);
        }

        renderSlamArm(poseStack, collector, packedLight, player, HumanoidArm.RIGHT, ty, tz, xDeg);
        renderSlamArm(poseStack, collector, packedLight, player, HumanoidArm.LEFT, ty, tz, xDeg);
    }

    @Unique
    private void renderSlamArm(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            LocalPlayer player,
            HumanoidArm arm,
            float ty,
            float tz,
            float xDeg
    ) {
        if (player.isInvisible()) {
            return;
        }
        AvatarRenderer<?> renderer = this.entityRenderDispatcher.getPlayerRenderer(player);
        Identifier skinTexture = player.getSkin().body().texturePath();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;

        poseStack.pushPose();
        poseStack.translate(side * 0.28F, ty, tz);
        poseStack.mulPose(Axis.XP.rotationDegrees(xDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -14.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * -5.729578F));
        poseStack.translate(side * (6.0F / 16.0F), -4.0F / 16.0F, 0.0F);

        if (arm == HumanoidArm.RIGHT) {
            renderer.renderRightHand(poseStack, collector, packedLight, skinTexture, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        } else {
            renderer.renderLeftHand(poseStack, collector, packedLight, skinTexture, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        }
        poseStack.popPose();
    }
}
