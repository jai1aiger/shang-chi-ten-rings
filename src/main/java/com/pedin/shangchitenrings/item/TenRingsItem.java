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
        tooltip.accept(Component.literal("§8• §bDefense (<6♥): §7Half-circle barrier + Resistance + Regen + 2x Damage Reflect"));
        tooltip.accept(Component.literal("§8• §bSlot 1 Punch (≤3m): §7Right/Left alternating (+1 dmg/ring), Sword speed"));
        tooltip.accept(Component.literal("§8• §bSlot 1 Throw (>3m): §7Rapid vertical rings (1s return each, armor-piercing)"));
        tooltip.accept(Component.literal("§8• §bSlot 1 God Mode (L+R): §710s Dust/Axis → 6m Halo | Slot-1 Use: Silent Leap | Ctrl: 1000♥"));
        tooltip.accept(Component.literal("§8• §bSlot 3 Air-Walk (≥5m drop): §7R-Click solid stepping rings (Slot 1 recalls)"));
        tooltip.accept(Component.literal("§8• §bSlot 4 Right-Click (≤50m): §71st attaches rings (5m/ring); 2nd pulls you toward target in Spider-Man arc"));
        tooltip.accept(Component.literal("§8• §bSlot 4 Left-Click (≤50m): §71st attaches 1 free-will ring on mob/player; 2nd yanks target to you"));
    }
}
