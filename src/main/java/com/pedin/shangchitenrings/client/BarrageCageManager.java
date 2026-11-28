package com.pedin.shangchitenrings.client;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BarrageCageManager {
    public record CageEntry(long startMs, int durationTicks) {}

    private static final Map<Integer, CageEntry> CAGES = new ConcurrentHashMap<>();

    private BarrageCageManager() {}

    public static void addCage(int entityId, int durationTicks) {
        CAGES.put(entityId, new CageEntry(System.currentTimeMillis(), Math.max(10, durationTicks)));
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Integer, CageEntry>> it = CAGES.entrySet().iterator();
        while (it.hasNext()) {
            CageEntry e = it.next().getValue();
            if ((now - e.startMs()) > e.durationTicks() * 50L) {
                it.remove();
            }
        }
    }

    public static float getCageProgress(int entityId) {
        CageEntry e = CAGES.get(entityId);
        if (e == null) {
            return -1.0F;
        }
        float elapsedTicks = (System.currentTimeMillis() - e.startMs()) / 50.0F;
        if (elapsedTicks >= e.durationTicks()) {
            CAGES.remove(entityId, e);
            return -1.0F;
        }
        return elapsedTicks / (float) e.durationTicks();
    }

    public static void clear() {
        CAGES.clear();
    }
}
