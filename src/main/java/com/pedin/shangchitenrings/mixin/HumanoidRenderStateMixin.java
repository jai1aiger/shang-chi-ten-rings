package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.TenRingsAvatarRenderStateAccess;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(HumanoidRenderState.class)
public class HumanoidRenderStateMixin implements TenRingsAvatarRenderStateAccess {
    @Unique
    private int visualMode = 0;

    @Unique
    private int rightCount = 0;

    @Unique
    private int leftCount = 0;

    @Unique
    private boolean awakened = false;

    @Unique
    private float slamAgeTicks = -1.0F;

    @Unique
    private float stanceAgeTicks = -1.0F;

    @Unique
    private boolean stanceLeftHand = false;

    @Unique
    private float animTick = 0.0F;

    @Unique
    private final ItemStackRenderState rightForearmState = new ItemStackRenderState();

    @Unique
    private final ItemStackRenderState leftForearmState = new ItemStackRenderState();

    @Override
    public int shang_chi_ten_rings$getVisualMode() {
        return visualMode;
    }

    @Override
    public void shang_chi_ten_rings$setVisualMode(int mode) {
        this.visualMode = mode;
    }

    @Override
    public int shang_chi_ten_rings$getRightCount() {
        return rightCount;
    }

    @Override
    public void shang_chi_ten_rings$setRightCount(int count) {
        this.rightCount = count;
    }

    @Override
    public int shang_chi_ten_rings$getLeftCount() {
        return leftCount;
    }

    @Override
    public void shang_chi_ten_rings$setLeftCount(int count) {
        this.leftCount = count;
    }

    @Override
    public boolean shang_chi_ten_rings$isAwakened() {
        return awakened;
    }

    @Override
    public void shang_chi_ten_rings$setAwakened(boolean awakened) {
        this.awakened = awakened;
    }

    @Override
    public float shang_chi_ten_rings$getSlamAgeTicks() {
        return slamAgeTicks;
    }

    @Override
    public void shang_chi_ten_rings$setSlamAgeTicks(float ticks) {
        this.slamAgeTicks = ticks;
    }

    @Override
    public float shang_chi_ten_rings$getStanceAgeTicks() {
        return stanceAgeTicks;
    }

    @Override
    public void shang_chi_ten_rings$setStanceAgeTicks(float ticks) {
        this.stanceAgeTicks = ticks;
    }

    @Override
    public boolean shang_chi_ten_rings$isStanceLeftHand() {
        return stanceLeftHand;
    }

    @Override
    public void shang_chi_ten_rings$setStanceLeftHand(boolean left) {
        this.stanceLeftHand = left;
    }

    @Override
    public float shang_chi_ten_rings$getAnimTick() {
        return animTick;
    }

    @Override
    public void shang_chi_ten_rings$setAnimTick(float tick) {
        this.animTick = tick;
    }

    @Override
    public ItemStackRenderState shang_chi_ten_rings$getRightForearmState() {
        return rightForearmState;
    }

    @Override
    public ItemStackRenderState shang_chi_ten_rings$getLeftForearmState() {
        return leftForearmState;
    }
}
