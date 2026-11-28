package com.pedin.shangchitenrings.mixin;

import com.pedin.shangchitenrings.client.ClientRingStateStore;
import com.pedin.shangchitenrings.client.TenRingsAvatarLayer;
import com.pedin.shangchitenrings.client.TenRingsAvatarRenderStateAccess;
import com.pedin.shangchitenrings.client.TenRingsClientUtil;
import com.pedin.shangchitenrings.network.TenRingsStatePayload;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin<AvatarlikeEntity extends Avatar & ClientAvatarEntity>
        extends LivingEntityRenderer<AvatarlikeEntity, AvatarRenderState, PlayerModel> {

    protected AvatarRendererMixin(EntityRendererProvider.Context context, PlayerModel model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Z)V", at = @At("TAIL"))
    private void onInitAddTenRingsLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        this.addLayer(new TenRingsAvatarLayer((AvatarRenderer<AvatarlikeEntity>) (Object) this));
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL")
    )
    private void onExtractRenderState(AvatarlikeEntity entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(entity.getUUID());
        TenRingsAvatarRenderStateAccess access = (TenRingsAvatarRenderStateAccess) state;

        boolean hasOffhandRings = ModItems.isTenRingsItem(entity.getOffhandItem());
        boolean hasMainRings = ModItems.isTenRingsItem(entity.getMainHandItem());
        boolean localAwakened = entry.awakened();
        if (!localAwakened && entity instanceof Player p) {
            localAwakened = ModItems.hasAwakenedTenRings(p);
        }

        int mode = entry.visualMode();
        int rightCount = localAwakened
                ? (mode == TenRingsStatePayload.MODE_HANDS ? entry.rightCountVisible() : 0)
                : (hasMainRings ? 5 : 0);
        int leftCount = localAwakened
                ? (mode == TenRingsStatePayload.MODE_HANDS ? entry.leftCountVisible() : 0)
                : (hasOffhandRings ? 5 : 0);

        access.shang_chi_ten_rings$setVisualMode(mode);
        access.shang_chi_ten_rings$setAwakened(localAwakened);
        access.shang_chi_ten_rings$setRightCount(rightCount);
        access.shang_chi_ten_rings$setLeftCount(leftCount);
        access.shang_chi_ten_rings$setSlamAgeTicks(entry.slamAgeTicks());
        access.shang_chi_ten_rings$setStanceAgeTicks(entry.stanceTicksRemaining() > 0 ? (12.0F - entry.stanceTicksRemaining()) : -1.0F);
        access.shang_chi_ten_rings$setAnimTick(entity.tickCount + partialTick);

        var resolver = Minecraft.getInstance().getItemModelResolver();
        if (mode != TenRingsStatePayload.MODE_HANDS && mode != TenRingsStatePayload.MODE_BARRAGE_OUT && localAwakened) {
            resolver.updateForNonLiving(
                    access.shang_chi_ten_rings$getSingleRingState(),
                    TenRingsClientUtil.getSingleRingStack(),
                    ItemDisplayContext.FIXED,
                    entity
            );
        } else {
            access.shang_chi_ten_rings$getSingleRingState().clear();
        }

        if (rightCount > 0) {
            resolver.updateForNonLiving(
                    access.shang_chi_ten_rings$getRightForearmState(),
                    TenRingsClientUtil.getRightForearmStack(),
                    ItemDisplayContext.FIXED,
                    entity
            );
        } else {
            access.shang_chi_ten_rings$getRightForearmState().clear();
        }

        if (leftCount > 0) {
            resolver.updateForNonLiving(
                    access.shang_chi_ten_rings$getLeftForearmState(),
                    TenRingsClientUtil.getLeftForearmStack(),
                    ItemDisplayContext.FIXED,
                    entity
            );
        } else {
            access.shang_chi_ten_rings$getLeftForearmState().clear();
        }
    }
}
