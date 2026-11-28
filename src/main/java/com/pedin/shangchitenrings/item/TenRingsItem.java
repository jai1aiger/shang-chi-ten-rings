package com.pedin.shangchitenrings.item;

import com.pedin.shangchitenrings.ability.TenRingsStateManager;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class TenRingsItem extends Item {
    private final boolean mainArmVariant;

    public TenRingsItem(boolean mainArmVariant, Properties properties) {
        super(properties);
        this.mainArmVariant = mainArmVariant;
    }

    public boolean isMainArmVariant() {
        return mainArmVariant;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // Ability 4C: Slot 1 Totem-style air launch during God Mode (using Slot 1 directly, NOT Slot 4)
        if (hand == InteractionHand.MAIN_HAND
                && ModItems.hasAwakenedTenRings(player)
                && ModItems.isSelectingSlot1Rings(player)) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (TenRingsStateManager.tryTriggerSilentWindBurstLaunch(sp)) {
                    return InteractionResult.SUCCESS;
                }
            } else if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        if (mainArmVariant) {
            tooltip.accept(Component.literal("§b[5 Rings] §fPlace in §eHotbar Slot 1 §f(Main Hand)"));
        } else {
            tooltip.accept(Component.literal("§b[5 Rings] §fPlace in §eOffhand / Totem Slot"));
        }
        tooltip.accept(Component.literal("§3Unlocks full §b10/10 Mastery §3only when worn on BOTH hands:"));
        tooltip.accept(Component.literal("§8• §bDefense (<6♥): §7Auto half-circle barrier + Regen + Cleanse"));
        tooltip.accept(Component.literal("§8• §bLong-Range (L-Click): §7Launches piercing ring, returns to hand"));
        tooltip.accept(Component.literal("§8• §bClose Combat: §7Max Netherite Sword parity punches"));
        tooltip.accept(Component.literal("§8• §bGod Mode (L+R Click): §710s Dust Slam → 6m Halo | Slot-1 Use: Silent Leap + Density VI"));
        tooltip.accept(Component.literal("§8• §bFinal Barrage (Ctrl in God Mode): §71000♥ ring obliteration"));
    }
}
