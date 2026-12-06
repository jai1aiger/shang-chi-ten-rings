package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.TenRingsAvatarRenderStateAccess;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends HumanoidRenderState> {
    @Shadow
    @Final
    public ModelPart head;

    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Shadow
    @Final
    public ModelPart rightLeg;

    @Shadow
    @Final
    public ModelPart leftLeg;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL")
    )
    private void onSetupAnim(T state, CallbackInfo ci) {
        TenRingsAvatarRenderStateAccess access = (TenRingsAvatarRenderStateAccess) state;

        float slamAge = access.shang_chi_ten_rings$getSlamAgeTicks();
        if (slamAge >= 0.0F) {
            applyGroundSlamPose(slamAge);
            return;
        }

        float stanceAge = access.shang_chi_ten_rings$getStanceAgeTicks();
        if (stanceAge >= 0.0F) {
            applyCombatPunchStance(stanceAge, access.shang_chi_ten_rings$isStanceLeftHand());
        }
    }

    @Unique
    private void applyCombatPunchStance(float t, boolean leftPunch) {
        float punchProgress = Mth.clamp(t / 5.0F, 0.0F, 1.0F);
        float retract = Mth.clamp((t - 6.0F) / 6.0F, 0.0F, 1.0F);
        float armPunch = t <= 6.0F
                ? Mth.lerp(easeOutCubic(punchProgress), -0.35F, -1.62F)
                : Mth.lerp(easeOutCubic(retract), -1.62F, -0.45F);

        if (leftPunch) {
            this.rightArm.xRot = -1.48F;
            this.rightArm.yRot = -0.16F;
            this.rightArm.zRot = 0.08F;

            this.leftArm.xRot = armPunch;
            this.leftArm.yRot = 0.14F;
            this.leftArm.zRot = -0.08F;

            this.rightLeg.xRot = -0.38F;
            this.leftLeg.xRot = 0.42F;
        } else {
            this.leftArm.xRot = -1.48F;
            this.leftArm.yRot = 0.16F;
            this.leftArm.zRot = -0.08F;

            this.rightArm.xRot = armPunch;
            this.rightArm.yRot = -0.14F;
            this.rightArm.zRot = 0.08F;

            this.leftLeg.xRot = -0.38F;
            this.rightLeg.xRot = 0.42F;
        }
        this.leftLeg.zRot = -0.08F;
        this.rightLeg.zRot = 0.08F;
    }

    @Unique
    private void applyGroundSlamPose(float t) {
        float armX;
        float armYMag;
        float armZ;
        float headX;
        float legSplit;

        if (t < 6.0F) {
            float u = easeOutCubic(t / 6.0F);
            armX = Mth.lerp(u, -0.60F, -2.92F);
            armYMag = Mth.lerp(u, 0.25F, 0.0F);
            armZ = Mth.lerp(u, 0.05F, 0.32F);
            headX = Mth.lerp(u, 0.0F, -0.25F);
            legSplit = Mth.lerp(u, 0.0F, 0.16F);
        } else if (t < 9.0F) {
            float c = easeInQuad((t - 6.0F) / 3.0F);
            armX = Mth.lerp(c, -2.92F, -0.52F);
            armYMag = Mth.lerp(c, 0.0F, 0.42F);
            armZ = Mth.lerp(c, 0.32F, -0.16F);
            headX = Mth.lerp(c, -0.25F, 0.48F);
            legSplit = Mth.lerp(c, 0.16F, 0.40F);
        } else if (t < 13.0F) {
            float vib = t < 11.2F ? Mth.sin((t - 9.0F) * 8.0F) * 0.04F * (1.0F - (t - 9.0F) / 2.2F) : 0.0F;
            armX = -0.52F + vib;
            armYMag = 0.42F;
            armZ = -0.16F;
            headX = 0.48F;
            legSplit = 0.40F;
        } else {
            float r = easeOutCubic(Mth.clamp((t - 13.0F) / 3.0F, 0.0F, 1.0F));
            armX = Mth.lerp(r, -0.52F, -0.25F);
            armYMag = Mth.lerp(r, 0.42F, 0.0F);
            armZ = Mth.lerp(r, -0.16F, 0.0F);
            headX = Mth.lerp(r, 0.48F, 0.0F);
            legSplit = Mth.lerp(r, 0.40F, 0.0F);
        }

        this.head.xRot = Mth.clamp(this.head.xRot + headX, -1.2F, 1.2F);
        this.rightArm.xRot = armX;
        this.leftArm.xRot = armX;
        this.rightArm.yRot = -armYMag;
        this.leftArm.yRot = armYMag;
        this.rightArm.zRot = armZ;
        this.leftArm.zRot = -armZ;
        this.leftLeg.xRot = -legSplit;
        this.rightLeg.xRot = legSplit;
    }

    @Unique
    private static float easeOutCubic(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv;
    }

    @Unique
    private static float easeInQuad(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t;
    }
}
