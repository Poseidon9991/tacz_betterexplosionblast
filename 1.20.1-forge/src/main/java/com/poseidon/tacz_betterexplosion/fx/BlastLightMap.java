package com.poseidon.tacz_betterexplosion.fx;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe table of transient client-side explosion flash light sources keyed by packed {@code BlockPos} long.
 * Lives in the common {@code fx} package with zero client-only imports so {@code BlockLightEngineMixin} stays
 * dedicated-server safe. On a dedicated server the map stays empty and {@link #hasActive()} returns {@code false}
 * in a single field read.
 */
public final class BlastLightMap {

    private static final ConcurrentHashMap<Long, Integer> EMISSIONS = new ConcurrentHashMap<>();
    private static volatile boolean active;

    private BlastLightMap() {
    }

    /** Fast-path guard checked by the light engine before doing any map lookup. */
    public static boolean hasActive() {
        return active;
    }

    /** Sets or raises the transient block-light emission at {@code packedPos} (clamped to 1..15). */
    public static void put(long packedPos, int emission) {
        int clamped = Math.max(1, Math.min(15, emission));
        EMISSIONS.merge(packedPos, clamped, Math::max);
        active = true;
    }

    /** Removes any transient emission at {@code packedPos}. */
    public static void remove(long packedPos) {
        EMISSIONS.remove(packedPos);
        if (EMISSIONS.isEmpty()) {
            active = false;
        }
    }

    /** Returns the transient light emission at {@code packedPos}, or {@code 0} when none is active there. */
    public static int emissionAt(long packedPos) {
        if (!active) {
            return 0;
        }
        Integer v = EMISSIONS.get(packedPos);
        return v == null ? 0 : v;
    }

    /** Number of active transient light positions. */
    public static int size() {
        return EMISSIONS.size();
    }

    /** Removes all transient light sources (world unload / logout). */
    public static void clear() {
        EMISSIONS.clear();
        active = false;
    }
}
