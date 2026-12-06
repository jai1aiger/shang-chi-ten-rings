package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.LivingEntityCageAccess;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements LivingEntityCageAccess {
    @Unique
    private float cageProgress = -1.0F;

    @Unique
    private float cageSpinAngle = 0.0F;

    @Unique
    private int entityId = -1;

    @Unique
    private final ItemStackRenderState cageRingState = new ItemStackRenderState();

    @Override
    public float shang_chi_ten_rings$getCageProgress() {
        return cageProgress;
    }

    @Override
    public void shang_chi_ten_rings$setCageProgress(float progress) {
        this.cageProgress = progress;
    }

    @Override
    public float shang_chi_ten_rings$getCageSpinAngle() {
        return cageSpinAngle;
    }

    @Override
    public void shang_chi_ten_rings$setCageSpinAngle(float angle) {
        this.cageSpinAngle = angle;
    }

    @Override
    public int shang_chi_ten_rings$getEntityId() {
        return entityId;
    }

    @Override
    public void shang_chi_ten_rings$setEntityId(int id) {
        this.entityId = id;
    }

    @Override
    public ItemStackRenderState shang_chi_ten_rings$getCageRingState() {
        return cageRingState;
    }
}
