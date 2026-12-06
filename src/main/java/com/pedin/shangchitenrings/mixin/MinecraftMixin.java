package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.ClientRingStateStore;
import com.pedin.shangchitenrings.client.TenRingsClientUtil;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.network.SlotActionPayload;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    @Final
    public Options options;

    @Shadow
    protected int missTime;

    @Unique
    private boolean shangChi$prevUseDown = false;

    @Unique
    private boolean shangChi$prevAttackDown = false;

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void onEndClientTickUpdateMouseEdges(CallbackInfo ci) {
        this.shangChi$prevUseDown = this.options.keyUse.isDown();
        this.shangChi$prevAttackDown = this.options.keyAttack.isDown();
    }

    @Inject(method = "startAttack()Z", at = @At("HEAD"), cancellable = true)
    private void onStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (this.player == null || !ModItems.hasAwakenedTenRings(this.player)) {
            return;
        }
        int slot = this.player.getInventory().getSelectedSlot();

        // Slot 4 (index 3): Left-Click attaches 1 free-will ring (<=50m) / 2nd Left-Click forcefully pulls entity
        if (slot == 3) {
            if (!this.shangChi$prevAttackDown) {
                ModNetworking.sendSlotAction(SlotActionPayload.ACTION_SLOT4_LEFT_TETHER, -1);
                this.player.swing(InteractionHand.MAIN_HAND);
                this.missTime = 4;
            }
            cir.setReturnValue(false);
            return;
        }

        if (!ModItems.isSelectingSlot1Rings(this.player)) {
            return;
        }

        ClientRingStateStore.recordLeftPress();
        ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(this.player.getUUID());

        if (!entry.godModeActive() && ClientRingStateStore.tryConsumeLeftRightCombo(this.options.keyUse.isDown())) {
            ModNetworking.sendGodModeTrigger();
            this.missTime = 6;
            cir.setReturnValue(false);
            return;
        }

        if (this.hitResult instanceof EntityHitResult ehr
                && ehr.getEntity().getBoundingBox().distanceToSqr(this.player.getEyePosition()) <= 3.35D * 3.35D) {
            return;
        }

        Entity distantTarget = TenRingsClientUtil.findClientLookTarget((Minecraft) (Object) this, 36.0D, 0.85F);
        if (distantTarget != null) {
            ModNetworking.sendRingLeftClick(distantTarget.getId());
            this.player.swing(InteractionHand.MAIN_HAND);
            this.missTime = 2;
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
    private void onStartUseItem(CallbackInfo ci) {
        if (this.player == null || !ModItems.hasAwakenedTenRings(this.player)) {
            return;
        }
        int slot = this.player.getInventory().getSelectedSlot();

        if (slot == 2) {
            if (!this.shangChi$prevUseDown) {
                ModNetworking.sendSlotAction(SlotActionPayload.ACTION_SLOT3_AIR_STEP, -1);
            }
            ci.cancel();
            return;
        }

        // Slot 4 (index 3): 1st R-Click connects rings to object/entity; 2nd R-Click pulls player in Spider-Man arc
        if (slot == 3) {
            if (!this.shangChi$prevUseDown) {
                ModNetworking.sendSlotAction(SlotActionPayload.ACTION_SLOT4_RIGHT_TETHER, -1);
            }
            ci.cancel();
            return;
        }

        if (!ModItems.isSelectingSlot1Rings(this.player)) {
            return;
        }

        ClientRingStateStore.recordRightPress();
        ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(this.player.getUUID());

        if (!entry.godModeActive() && ClientRingStateStore.tryConsumeLeftRightCombo(this.options.keyAttack.isDown())) {
            ModNetworking.sendGodModeTrigger();
            ci.cancel();
        }
    }
}
