package com.pedin.shangchitenrings.client;

import com.pedin.shangchitenrings.network.TenRingsStatePayload;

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
            int slamTicksRemaining,
            int stanceTicksRemaining,
            boolean godModeActive,
            long receivedMs
    ) {
        public static final ClientEntry EMPTY = new ClientEntry(
                TenRingsStatePayload.MODE_HANDS, 0, false, 0, 0, 0, 0, false, 0L
        );

        public float slamAgeTicks() {
            if (slamTicksRemaining <= 0) {
                return -1.0F;
            }
            float elapsedSinceUpdate = Math.min(2.0F, (System.currentTimeMillis() - receivedMs) / 50.0F);
            float approxRemaining = Math.max(0.0F, slamTicksRemaining - elapsedSinceUpdate);
            return 16.0F - approxRemaining;
        }
    }

    private static final Map<UUID, ClientEntry> ENTRIES = new ConcurrentHashMap<>();
    private static long lastLeftPressMs = 0L;
    private static long lastRightPressMs = 0L;
    private static long lastGodTriggerMs = 0L;

    private ClientRingStateStore() {}

    public static void update(TenRingsStatePayload p) {
        ENTRIES.put(p.playerId(), new ClientEntry(
                p.visualMode(),
                p.modeAgeTicks(),
                p.awakened(),
                p.rightCountVisible(),
                p.leftCountVisible(),
                p.slamTicksRemaining(),
                p.stanceTicksRemaining(),
                p.godModeActive(),
                System.currentTimeMillis()
        ));
    }

    public static ClientEntry get(UUID id) {
        return ENTRIES.getOrDefault(id, ClientEntry.EMPTY);
    }

    public static void recordLeftPress() {
        lastLeftPressMs = System.currentTimeMillis();
    }

    public static void recordRightPress() {
        lastRightPressMs = System.currentTimeMillis();
    }

    public static boolean tryConsumeLeftRightCombo(boolean otherButtonCurrentlyDown) {
        long now = System.currentTimeMillis();
        if (now - lastGodTriggerMs < 600L) {
            return false;
        }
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
        lastLeftPressMs = 0L;
        lastRightPressMs = 0L;
        lastGodTriggerMs = 0L;
    }
}
