package com.pedin.shangchitenrings.client;

import net.minecraft.client.renderer.item.ItemStackRenderState;

public interface LivingEntityCageAccess {
    float shang_chi_ten_rings$getCageProgress();
    void shang_chi_ten_rings$setCageProgress(float progress);

    float shang_chi_ten_rings$getCageSpinAngle();
    void shang_chi_ten_rings$setCageSpinAngle(float angle);

    int shang_chi_ten_rings$getEntityId();
    void shang_chi_ten_rings$setEntityId(int id);

    ItemStackRenderState shang_chi_ten_rings$getCageRingState();
}
