package com.pedin.shangchitenrings.client;

import net.minecraft.client.renderer.item.ItemStackRenderState;

public interface TenRingsAvatarRenderStateAccess {
    int shang_chi_ten_rings$getVisualMode();
    void shang_chi_ten_rings$setVisualMode(int mode);

    int shang_chi_ten_rings$getRightCount();
    void shang_chi_ten_rings$setRightCount(int count);

    int shang_chi_ten_rings$getLeftCount();
    void shang_chi_ten_rings$setLeftCount(int count);

    boolean shang_chi_ten_rings$isAwakened();
    void shang_chi_ten_rings$setAwakened(boolean awakened);

    float shang_chi_ten_rings$getSlamAgeTicks();
    void shang_chi_ten_rings$setSlamAgeTicks(float ticks);

    float shang_chi_ten_rings$getStanceAgeTicks();
    void shang_chi_ten_rings$setStanceAgeTicks(float ticks);

    boolean shang_chi_ten_rings$isStanceLeftHand();
    void shang_chi_ten_rings$setStanceLeftHand(boolean left);

    float shang_chi_ten_rings$getAnimTick();
    void shang_chi_ten_rings$setAnimTick(float tick);

    ItemStackRenderState shang_chi_ten_rings$getRightForearmState();
    ItemStackRenderState shang_chi_ten_rings$getLeftForearmState();
}
