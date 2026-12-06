package com.pedin.shangchitenrings.ability;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Shared physics and phase constants for Slot 4 Right-Click Spider-Man pull-swing.
 * Why: Active only after 2nd Right-Click ("PULLING"), pulling the player toward the attached target
 * in a smooth gravity-assisted Spider-Man arc with zero passive drag interference.
 */
public final class GrapplePhysics {
    public static final int PHASE_OFF = 0;
    public static final int PHASE_SHOOT = 1;
    public static final int PHASE_ATTACH = 2;
    public static final int PHASE_PULL = 3;
    public static final int PHASE_RETURN = 4;
    public static final int RETURN_DURATION_TICKS = 10;

    private GrapplePhysics() {}

    /**
     * Pulls the player toward the attached anchor along a Spider-Man pendulum curve on 2nd Right-Click.
     */
    public static void applyRightPullPendulum(Entity player, Vec3 anchor, boolean kickOff, boolean clientPreTravel) {
        Vec3 eye = player.getEyePosition();
        double dx = anchor.x - eye.x;
        double dy = anchor.y - eye.y;
        double dz = anchor.z - eye.z;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq < 0.04D) {
            return;
        }
        double dist = Math.sqrt(distSq);
        double inv = 1.0D / dist;
        double ux = dx * inv;
        double uy = dy * inv;
        double uz = dz * inv;

        Vec3 vel = player.getDeltaMovement();
        double vx = vel.x;
        double vy = vel.y;
        double vz = vel.z;

        if (kickOff && (player.onGround() || player.isInWater())) {
            vx += ux * 0.45D;
            vy = Math.max(vy, 0.46D) + Math.max(0.0D, uy * 0.35D);
            vz += uz * 0.45D;
            player.setOnGround(false);
        }

        // Remove velocity component receding away from the target so fall converts into forward swing
        double vToward = vx * ux + vy * uy + vz * uz;
        if (vToward < 0.0D) {
            vx -= ux * vToward * 0.85D;
            vy -= uy * vToward * 0.85D;
            vz -= uz * vToward * 0.85D;
        }

        // Physics-driven reel acceleration + pendulum swoop lift toward target
        double pullAccel = Mth.clamp(0.18D + dist * 0.015D, 0.18D, 0.44D);
        vx += ux * pullAccel;
        vy += uy * pullAccel + 0.072D; // Offsets most of -0.08 gravity for swooping arc
        vz += uz * pullAccel;

        if (clientPreTravel) {
            vx *= 1.065D;
            vz *= 1.065D;
        }

        double maxSpeed = 1.85D;
        double speedSq = vx * vx + vy * vy + vz * vz;
        if (speedSq > maxSpeed * maxSpeed) {
            double s = maxSpeed / Math.sqrt(speedSq);
            vx *= s;
            vy *= s;
            vz *= s;
        }
        player.setDeltaMovement(vx, vy, vz);
    }
}
