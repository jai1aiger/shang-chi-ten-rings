package com.pedin.shangchitenrings.client;

import com.pedin.shangchitenrings.ability.GrapplePhysics;
import com.pedin.shangchitenrings.network.GrappleStatePayload;
import com.pedin.shangchitenrings.network.TenRingsStatePayload;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientRingStateStore {
    public record ClientEntry(
            int visualMode,
            int modeAgeTicks,
            boolean awakened,
            int rightCountVisible,
            int leftCountVisible,
            int totalAvailable,
            int slamTicksRemaining,
            int stanceTicksRemaining,
            boolean godModeActive,
            boolean inTenSecGodWindow,
            boolean stanceLeftHand,
            long receivedMs
    ) {
        public static final ClientEntry EMPTY = new ClientEntry(
                TenRingsStatePayload.MODE_HANDS, 0, false, 0, 0, 0, 0, 0, false, false, false, 0L
        );

        public float slamAgeTicks() {
            if (slamTicksRemaining <= 0) return -1.0F;
            float elapsed = Math.min(2.0F, (System.currentTimeMillis() - receivedMs) / 50.0F);
            return 16.0F - Math.max(0.0F, slamTicksRemaining - elapsed);
        }
    }

    public record GrappleEntry(
            UUID playerId,
            int phase,
            int ringsCount,
            int targetEntityId,
            int durationTicks,
            double anchorX,
            double anchorY,
            double anchorZ,
            int leftTagEntityId,
            long phaseStartMs
    ) {
        public boolean rightActive() {
            return phase != GrapplePhysics.PHASE_OFF;
        }

        public boolean hasAny() {
            return phase != GrapplePhysics.PHASE_OFF || leftTagEntityId >= 0;
        }

        public float phaseProgress() {
            if (durationTicks <= 0) return 1.0F;
            float elapsedTicks = (System.currentTimeMillis() - phaseStartMs) / 50.0F;
            return Math.max(0.0F, Math.min(1.0F, elapsedTicks / durationTicks));
        }
    }

    private static final Map<UUID, ClientEntry> ENTRIES = new ConcurrentHashMap<>();
    private static final Map<UUID, GrappleEntry> GRAPPLES = new ConcurrentHashMap<>();

    private static long lastLeftPressMs = 0L;
    private static long lastRightPressMs = 0L;
    private static long lastGodTriggerMs = 0L;

    private ClientRingStateStore() {}

    public static void update(TenRingsStatePayload p) {
        ENTRIES.put(p.playerId(), new ClientEntry(
                p.visualMode(), p.modeAgeTicks(), p.awakened(),
                p.rightCountVisible(), p.leftCountVisible(), p.totalAvailable(),
                p.slamTicksRemaining(), p.stanceTicksRemaining(),
                p.godModeActive(), p.inTenSecGodWindow(), p.stanceLeftHand(),
                System.currentTimeMillis()
        ));
    }

    public static void updateGrapple(GrappleStatePayload p) {
        if (p.phase() == GrapplePhysics.PHASE_OFF && p.leftTagEntityId() < 0) {
            GRAPPLES.remove(p.playerId());
            return;
        }
        GrappleEntry prev = GRAPPLES.get(p.playerId());
        long startMs = (prev != null && prev.phase() == p.phase()) ? prev.phaseStartMs() : System.currentTimeMillis();
        GRAPPLES.put(p.playerId(), new GrappleEntry(
                p.playerId(), p.phase(), p.ringsCount(), p.targetEntityId(), p.durationTicks(),
                p.anchorX(), p.anchorY(), p.anchorZ(), p.leftTagEntityId(), startMs
        ));
    }

    public static ClientEntry get(UUID id) {
        return ENTRIES.getOrDefault(id, ClientEntry.EMPTY);
    }

    public static Collection<GrappleEntry> getActiveGrapples() {
        return GRAPPLES.values();
    }

    public static GrappleEntry getGrapple(UUID id) {
        return GRAPPLES.get(id);
    }

    public static void recordLeftPress() {
        lastLeftPressMs = System.currentTimeMillis();
    }

    public static void recordRightPress() {
        lastRightPressMs = System.currentTimeMillis();
    }

    public static boolean tryConsumeLeftRightCombo(boolean otherButtonCurrentlyDown) {
        long now = System.currentTimeMillis();
        if (now - lastGodTriggerMs < 600L) return false;
        boolean combo = otherButtonCurrentlyDown
                || (Math.abs(lastLeftPressMs - now) <= 220L && Math.abs(lastRightPressMs - now) <= 220L);
        if (combo) {
            lastGodTriggerMs = now;
            lastLeftPressMs = 0L;
            lastRightPressMs = 0L;
            return true;
        }
        return false;
    }

    public static void clear() {
        ENTRIES.clear();
        GRAPPLES.clear();
        lastLeftPressMs = 0L;
        lastRightPressMs = 0L;
        lastGodTriggerMs = 0L;
    }
}
