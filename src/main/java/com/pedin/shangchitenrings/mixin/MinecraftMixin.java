package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.ClientRingStateStore;
import com.pedin.shangchitenrings.client.TenRingsClientUtil;
import com.pedin.shangchitenrings.network.ModNetworking;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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

    @Inject(method = "startAttack()Z", at = @At("HEAD"), cancellable = true)
    private void onStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (this.player == null) {
            return;
        }
        if (!ModItems.hasAwakenedTenRings(this.player) || !ModItems.isSelectingSlot1Rings(this.player)) {
            return;
        }

        ClientRingStateStore.recordLeftPress();

        // Check simultaneous Left + Right click -> God Mode Ground Slam (5m cooldown, 6m active)
        if (ClientRingStateStore.tryConsumeLeftRightCombo(this.options.keyUse.isDown())) {
            ModNetworking.sendGodModeTrigger();
            this.missTime = 6;
            cir.setReturnValue(false);
            return;
        }

        // If looking beyond vanilla melee range at a distant entity, launch a single ring!
        boolean isCloseEntity = this.hitResult != null && this.hitResult.getType() == HitResult.Type.ENTITY;
        if (!isCloseEntity) {
            Entity distantTarget = TenRingsClientUtil.findClientLookTarget((Minecraft) (Object) this, 36.0D, 0.75F);
            if (distantTarget != null) {
                ModNetworking.sendRingLeftClick(distantTarget.getId());
                this.player.swing(InteractionHand.MAIN_HAND);
                this.missTime = 4;
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
    private void onStartUseItem(CallbackInfo ci) {
        if (this.player == null) {
            return;
        }
        if (!ModItems.hasAwakenedTenRings(this.player) || !ModItems.isSelectingSlot1Rings(this.player)) {
            return;
        }

        ClientRingStateStore.recordRightPress();

        // Simultaneous Left + Right click -> God Mode Ground Slam (suppress Wind-Burst leap on activation)
        if (ClientRingStateStore.tryConsumeLeftRightCombo(this.options.keyAttack.isDown())) {
            ModNetworking.sendGodModeTrigger();
            ci.cancel();
        }
    }
}
