package com.pedin.shangchitenrings.client;

import com.pedin.shangchitenrings.ShangChiTenRingsMod;
import com.pedin.shangchitenrings.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class TenRingsClientUtil {
    private static ItemStack singleRingStack;
    private static final ItemStack[] RIGHT_FOREARM_STACKS = new ItemStack[6];
    private static final ItemStack[] LEFT_FOREARM_STACKS = new ItemStack[6];

    private TenRingsClientUtil() {}

    public static ItemStack getSingleRingStack() {
        if (singleRingStack == null) {
            ItemStack stack = new ItemStack(ModItems.TEN_RINGS_RIGHT);
            stack.set(DataComponents.ITEM_MODEL, ShangChiTenRingsMod.id("ten_ring_single"));
            singleRingStack = stack;
        }
        return singleRingStack;
    }

    public static ItemStack getRightForearmStack(int count) {
        int c = Math.max(1, Math.min(5, count));
        if (RIGHT_FOREARM_STACKS[c] == null) {
            ItemStack stack = new ItemStack(ModItems.TEN_RINGS_RIGHT);
            String modelName = (c == 5) ? "ten_rings_right" : ("ten_rings_right_" + c);
            stack.set(DataComponents.ITEM_MODEL, ShangChiTenRingsMod.id(modelName));
            RIGHT_FOREARM_STACKS[c] = stack;
        }
        return RIGHT_FOREARM_STACKS[c];
    }

    public static ItemStack getLeftForearmStack(int count) {
        int c = Math.max(1, Math.min(5, count));
        if (LEFT_FOREARM_STACKS[c] == null) {
            ItemStack stack = new ItemStack(ModItems.TEN_RINGS_LEFT);
            String modelName = (c == 5) ? "ten_rings_left" : ("ten_rings_left_" + c);
            stack.set(DataComponents.ITEM_MODEL, ShangChiTenRingsMod.id(modelName));
            LEFT_FOREARM_STACKS[c] = stack;
        }
        return LEFT_FOREARM_STACKS[c];
    }

    public static Entity findClientLookTarget(Minecraft mc, double maxRange, float inflate) {
        if (mc.player == null || mc.level == null) {
            return null;
        }
        Entity cam = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        Vec3 eye = cam.getEyePosition(1.0F);
        Vec3 look = cam.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(maxRange));
        AABB box = cam.getBoundingBox().expandTowards(look.scale(maxRange)).inflate(1.5D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                cam,
                eye,
                end,
                box,
                e -> e instanceof LivingEntity && e.isAlive() && e != mc.player && !e.isSpectator(),
                maxRange * maxRange
        );
        if (hit == null && inflate > 0.0F) {
            hit = ProjectileUtil.getEntityHitResult(
                    mc.level,
                    mc.player,
                    eye,
                    end,
                    box,
                    e -> e instanceof LivingEntity && e.isAlive() && e != mc.player && !e.isSpectator(),
                    inflate
            );
        }
        return hit != null ? hit.getEntity() : null;
    }
}
