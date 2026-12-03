package com.poseidon.tacz_betterexplosion.client.fx;

import com.poseidon.tacz_betterexplosion.config.ClientConfig;
import com.poseidon.tacz_betterexplosion.fx.BlastLightMap;
import com.poseidon.tacz_betterexplosion.fx.ExplosionTier;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Brief client-only dynamic block-light flash for explosions. Registers a virtual emitter in {@link BlastLightMap}
 * and triggers exactly two light-engine checks per blast (on spawn and on expiry), capped to {@value #MAX_ACTIVE}
 * concurrent flashes so barrages never choke chunk lighting.
 */
public final class BlastFlashLight {

    /** Maximum concurrent flash lights alive at once. */
    static final int MAX_ACTIVE = 6;
    /** Maximum camera distance in blocks at which a flash light is worth updating. */
    private static final double MAX_DISTANCE = 96.0;
    /** Merge radius squared: an explosion within 4 blocks of an existing flash refreshes it instead of adding one. */
    private static final double MERGE_DIST_SQ = 16.0;

    private static final List<ActiveLight> ACTIVE = new ArrayList<>();

    private BlastFlashLight() {
    }

    /** Spawns a short-lived dynamic light flash at or just off the blast surface. */
    public static void spawn(
            ClientLevel level,
            double x,
            double y,
            double z,
            ExplosionTier tier,
            int surface,
            double distance,
            boolean underwater) {
        if (!ClientConfig.dynamicLight() || distance > MAX_DISTANCE) {
            return;
        }
        BlockPos pos = pickLightPos(level, x, y, z, ExplosionVfx.surfaceDirection(surface));
        if (pos == null || !level.isLoaded(pos)) {
            return;
        }

        int emission = emissionFor(tier, underwater);
        int duration = durationFor(tier);
        long packed = pos.asLong();

        // Refresh an existing nearby flash instead of stacking redundant light updates during rapid barrages.
        for (ActiveLight existing : ACTIVE) {
            if (existing.pos.distSqr(pos) <= MERGE_DIST_SQ) {
                existing.remaining = Math.max(existing.remaining, duration);
                if (emission > existing.emission) {
                    existing.emission = emission;
                    BlastLightMap.put(existing.packed, emission);
                    if (level.isLoaded(existing.pos)) {
                        level.getLightEngine().checkBlock(existing.pos);
                    }
                }
                return;
            }
        }

        while (ACTIVE.size() >= MAX_ACTIVE) {
            ActiveLight oldest = ACTIVE.remove(0);
            BlastLightMap.remove(oldest.packed);
            if (level.isLoaded(oldest.pos)) {
                level.getLightEngine().checkBlock(oldest.pos);
            }
        }

        BlastLightMap.put(packed, emission);
        ACTIVE.add(new ActiveLight(pos, packed, emission, duration));
        level.getLightEngine().checkBlock(pos);
    }

    /** Advances flash timers once per client tick and extinguishes expired lights. */
    public static void tick() {
        if (ACTIVE.isEmpty()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }
        Iterator<ActiveLight> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveLight light = it.next();
            if (--light.remaining <= 0) {
                it.remove();
                BlastLightMap.remove(light.packed);
                if (level.isLoaded(light.pos)) {
                    level.getLightEngine().checkBlock(light.pos);
                }
            }
        }
    }

    /** Clears all active flash lights on world unload / logout. */
    public static void clear() {
        ACTIVE.clear();
        BlastLightMap.clear();
    }

    /** Light emission level (1..15) for a blast tier. */
    static int emissionFor(ExplosionTier tier, boolean underwater) {
        int base = switch (tier) {
            case MINI -> 11;
            case SMALL -> 13;
            case MEDIUM, LARGE, HUGE -> 15;
        };
        return underwater ? Math.min(base, 11) : base;
    }

    /** Lifetime in client ticks for a blast tier's flash light. */
    static int durationFor(ExplosionTier tier) {
        return switch (tier) {
            case MINI -> 3;
            case SMALL -> 4;
            case MEDIUM -> 5;
            case LARGE -> 6;
            case HUGE -> 7;
        };
    }

    /**
     * Picks a non-occluding block at or adjacent to the blast center so the light engine can propagate outward
     * instead of getting trapped inside a solid block.
     */
    private static BlockPos pickLightPos(ClientLevel level, double x, double y, double z, Direction normal) {
        BlockPos center = BlockPos.containing(x, y, z);
        if (canEmitFrom(level, center)) {
            return center;
        }
        if (normal != null) {
            BlockPos shifted = center.relative(normal);
            if (canEmitFrom(level, shifted)) {
                return shifted;
            }
        }
        BlockPos above = center.above();
        if (canEmitFrom(level, above)) {
            return above;
        }
        for (Direction dir : Direction.values()) {
            BlockPos adj = center.relative(dir);
            if (canEmitFrom(level, adj)) {
                return adj;
            }
        }
        return center;
    }

    private static boolean canEmitFrom(ClientLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getLightBlock(level, pos) < 15;
    }

    private static final class ActiveLight {
        final BlockPos pos;
        final long packed;
        int emission;
        int remaining;

        ActiveLight(BlockPos pos, long packed, int emission, int remaining) {
            this.pos = pos;
            this.packed = packed;
            this.emission = emission;
            this.remaining = remaining;
        }
    }
}
