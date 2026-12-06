package com.pedin.shangchitenrings.registry;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import com.pedin.shangchitenrings.item.TenRingsItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public final class ModItems {
    public static final ResourceKey<Item> TEN_RINGS_RIGHT_KEY = ResourceKey.create(
            Registries.ITEM,
            ShangChiTenRingsMod.id("ten_rings_right")
    );
    public static final ResourceKey<Item> TEN_RINGS_LEFT_KEY = ResourceKey.create(
            Registries.ITEM,
            ShangChiTenRingsMod.id("ten_rings_left")
    );

    public static final Item TEN_RINGS_RIGHT = Registry.register(
            BuiltInRegistries.ITEM,
            TEN_RINGS_RIGHT_KEY,
            new TenRingsItem(true, new Item.Properties()
                    .setId(TEN_RINGS_RIGHT_KEY)
                    .stacksTo(1)
                    .fireResistant()
                    .rarity(Rarity.EPIC)
                    // Exact Sword attack speed (4.0 - 2.4 = 1.6 attacks/s = 12.5t cooldown)
                    .attributes(ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_SPEED,
                                    new AttributeModifier(ShangChiTenRingsMod.id("sword_cooldown_speed"), -2.4D, AttributeModifier.Operation.ADD_VALUE),
                                    EquipmentSlotGroup.MAINHAND)
                            .build()))
    );

    public static final Item TEN_RINGS_LEFT = Registry.register(
            BuiltInRegistries.ITEM,
            TEN_RINGS_LEFT_KEY,
            new TenRingsItem(false, new Item.Properties()
                    .setId(TEN_RINGS_LEFT_KEY)
                    .stacksTo(1)
                    .fireResistant()
                    .rarity(Rarity.EPIC))
    );

    private ModItems() {}

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.accept(new ItemStack(TEN_RINGS_RIGHT));
            entries.accept(new ItemStack(TEN_RINGS_LEFT));
        });
    }

    public static boolean isTenRingsItem(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(TEN_RINGS_RIGHT) || stack.is(TEN_RINGS_LEFT));
    }

    /**
     * Powers unlock ONLY when 5 rings are in Hotbar Slot 1 (index 0) AND 5 rings are in Offhand (Totem slot).
     */
    public static boolean hasAwakenedTenRings(Player player) {
        if (player == null) {
            return false;
        }
        ItemStack slot1 = player.getInventory().getItem(0);
        ItemStack offhand = player.getOffhandItem();
        return isTenRingsItem(slot1) && isTenRingsItem(offhand);
    }

    public static boolean isSelectingSlot1Rings(Player player) {
        return player != null && player.getInventory().getSelectedSlot() == 0 && isTenRingsItem(player.getMainHandItem());
    }
}
