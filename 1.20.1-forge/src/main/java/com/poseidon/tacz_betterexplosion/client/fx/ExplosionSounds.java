package com.poseidon.tacz_betterexplosion.client.fx;

import com.poseidon.tacz_betterexplosion.ModSounds;
import com.poseidon.tacz_betterexplosion.client.sound.EarMuffle;
import com.poseidon.tacz_betterexplosion.config.ClientConfig;
import com.poseidon.tacz_betterexplosion.fx.ExplosionFx;
import com.poseidon.tacz_betterexplosion.fx.ExplosionTier;
import com.poseidon.tacz_betterexplosion.fx.ExplosionType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Distance-banded 3D explosion audio with wall occlusion muffling, indoor reverb tail, and near-miss shrapnel whiz.
 * Uses {@link SoundInstance.Attenuation#NONE} with world-space coordinates (matching TaCZ's {@code GunSoundInstance})
 * so OpenAL preserves full 3D stereo panning while distance falloff is driven by {@link #computeGain} all the way
 * out to {@link #audibleRange} instead of OpenAL's 16-block linear cutoff.
 */
public final class ExplosionSounds {

    static final double CLOSE_BAND = 0.35;
    static final double BLEND_BAND = 0.52;
    static final double MID_BAND = 0.75;
    static final float EAR_MUFFLE_OCCLUSION_CUTOFF = 0.60F;
    private static final double OCCLUSION_MAX_DIST = 64.0;
    private static final double OCCLUSION_STEP = 0.5;
    private static final double TICKS_PER_BLOCK = 1.0 / 17.0;
    private static final int MAX_DELAY = 100;
    private static final double CENTERED_DISTANCE = 1.5;
    private static final float UNDERWATER_PITCH = 0.75F;
    private static final float UNDERWATER_VOLUME = 0.85F;
    private static final float MIN_PITCH = 0.55F;
    private static final float MAX_PITCH = 1.80F;
    private static final float HORIZON_FLOOR = 0.10F;

    private static final int[][] HORIZ_DIRS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private ExplosionSounds() {}

    public static void play(ExplosionFx fx, ClientLevel level, double distance, boolean underwater) {
        double configVol = ClientConfig.soundVolume();
        if (configVol <= 0.0) {
            return;
        }
        ExplosionTier tier = ExplosionTier.fromRadius(fx.radius());
        ExplosionType type = fx.type();
        double maxRange = audibleRange(tier, type);
        if (distance > maxRange * 1.15) {
            return;
        }

        RandomSource rand = RandomSource.create(fx.seed());
        int ordinal = tier.ordinal();
        float jitter = (rand.nextFloat() - 0.5F) * 0.08F;
        float occlusion = (ClientConfig.soundOcclusion() && distance > CENTERED_DISTANCE)
                ? measureOcclusion(level, fx.x(), fx.y(), fx.z())
                : 0.0F;
        float pitchScale = (float) type.look.pitch()
                * (underwater ? UNDERWATER_PITCH : 1.0F)
                * occlusionPitchScale(occlusion);
        float baseGain = computeGain(distance, tier, type)
                * (float) configVol
                * (underwater ? UNDERWATER_VOLUME : 1.0F)
                * occlusionGainScale(occlusion);
        if (baseGain <= 0.005F) {
            return;
        }

        double pRange = tier.particleRange();
        int delay = travelDelayTicks(distance);
        boolean relative = distance < CENTERED_DISTANCE;

        if (underwater) {
            if (distance < MID_BAND * pRange) {
                float pitch = clampPitch((1.02F - 0.03F * ordinal + jitter) * (float) type.look.pitch() * occlusionPitchScale(occlusion));
                scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_UNDERWATER.get(),
                        baseGain, pitch, delay, relative, rand.nextLong());
            } else {
                float pitch = clampPitch((0.90F - 0.02F * ordinal + jitter) * pitchScale);
                scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_FAR.get(),
                        baseGain, pitch, delay, relative, rand.nextLong());
            }
        } else if (distance < CLOSE_BAND * pRange) {
            float pitch = clampPitch((1.08F - 0.04F * ordinal + jitter) * pitchScale);
            float crackWeight = occlusion >= 0.35F ? (1.0F - 0.65F * occlusion) : 1.0F;
            scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_CLOSE.get(), baseGain * crackWeight, pitch, delay, relative, rand.nextLong());
            if (occlusion >= 0.35F) {
                float thumpPitch = clampPitch((0.86F - 0.02F * ordinal + jitter) * pitchScale);
                scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_FAR.get(),
                        baseGain * 0.68F * occlusion, thumpPitch, delay, relative, rand.nextLong());
            }
            if (ordinal >= 2) {
                float tailPitch = clampPitch((0.92F - 0.02F * ordinal + jitter) * pitchScale);
                scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_FAR.get(), baseGain * 0.42F, tailPitch, delay + 3, relative, rand.nextLong());
            }
        } else if (distance < MID_BAND * pRange) {
            float pitch = clampPitch((0.98F - 0.03F * ordinal + jitter) * pitchScale);
            scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_MID.get(), baseGain, pitch, delay, relative, rand.nextLong());
            if (distance < BLEND_BAND * pRange) {
                float crackScale = 1.0F - 0.75F * occlusion;
                if (crackScale > 0.10F) {
                    float crackPitch = clampPitch((1.02F - 0.04F * ordinal + jitter) * pitchScale);
                    scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_CLOSE.get(), baseGain * 0.40F * crackScale, crackPitch, delay, relative, rand.nextLong());
                }
            }
        } else {
            float pitch = clampPitch((0.94F - 0.02F * ordinal + jitter) * pitchScale);
            scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_FAR.get(), baseGain, pitch, delay, relative, rand.nextLong());
        }

        if (!underwater) {
            if (distance < 0.80 * maxRange) {
                float enclosure = measureEnclosure(level, fx.x(), fx.y(), fx.z());
                if (enclosure >= 0.30F) {
                    float earlyPitch = clampPitch((0.86F - 0.02F * ordinal + jitter) * pitchScale);
                    float latePitch = clampPitch((0.76F - 0.02F * ordinal + jitter) * pitchScale);
                    scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_MID.get(),
                            baseGain * 0.42F * enclosure, earlyPitch, delay + 4, relative, rand.nextLong());
                    scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.EXPLOSION_FAR.get(),
                            baseGain * 0.34F * enclosure, latePitch, delay + 9, relative, rand.nextLong());
                }
            }

            float debrisGain = debrisFallGain(distance, fx.radius(), fx.surface(), type)
                    * (float) configVol
                    * (1.0F - 0.75F * occlusion);
            if (debrisGain >= 0.04F) {
                float debrisPitch = clampPitch(0.90F + rand.nextFloat() * 0.22F);
                int debrisDelay = delay + 11 + rand.nextInt(7);
                scheduleAt(fx.x(), fx.y(), fx.z(), ModSounds.DEBRIS_FALL.get(),
                        debrisGain, debrisPitch, debrisDelay, false, rand.nextLong());
            }

            float whizGain = shrapnelWhizGain(distance, fx.radius(), type) * (float) configVol;
            if (whizGain >= 0.04F) {
                maybePlayShrapnelWhiz(fx, level, whizGain, rand);
            }
        }

        if (ClientConfig.earMuffle()
                && occlusion < EAR_MUFFLE_OCCLUSION_CUTOFF
                && distance <= fx.radius() * 1.5 + 2.0) {
            int muffleTicks = 35 + ordinal * 15;
            EarMuffle.start(muffleTicks, (float) ClientConfig.earMuffleDuck());
            float ringPitch = clampPitch(0.95F + rand.nextFloat() * 0.1F);
            scheduleAt(0.0, 0.0, 0.0, ModSounds.EAR_RING.get(),
                    0.9F * (float) configVol, ringPitch, 0, true, rand.nextLong());
        }
    }

    static double audibleRange(ExplosionTier tier, ExplosionType type) {
        double minByType = (type == ExplosionType.ROCKET || type == ExplosionType.HEAVY) ? 384.0 : 192.0;
        return Math.max(tier.packetRange(), minByType);
    }

    static float computeGain(double distance, ExplosionTier tier, ExplosionType type) {
        double maxRange = audibleRange(tier, type);
        if (distance > maxRange * 1.15) {
            return 0.0F;
        }
        double fullRange = 18.0 + 6.0 * tier.ordinal();
        if (distance <= fullRange) {
            return 1.0F;
        }
        if (distance >= maxRange) {
            double tail = 1.0 - (distance - maxRange) / (maxRange * 0.15);
            return (float) Math.max(0.0, HORIZON_FLOOR * tail);
        }
        double t = (distance - fullRange) / (maxRange - fullRange);
        double curve = Math.pow(1.0 - t, 1.35);
        return (float) (HORIZON_FLOOR + (1.0 - HORIZON_FLOOR) * curve);
    }

    static float computeEnclosure(boolean hasRoof, int walledRays, int totalRays) {
        if (totalRays <= 0) {
            return 0.0F;
        }
        double wallFrac = Math.max(0.0, Math.min(1.0, (double) walledRays / totalRays));
        if (hasRoof) {
            return walledRays >= 2 ? (float) Math.min(1.0, 0.35 + 0.75 * wallFrac) : 0.0F;
        }
        return walledRays >= 5 ? (float) (0.45 * wallFrac) : 0.0F;
    }

    static float shrapnelWhizGain(double distance, float radius, ExplosionType type) {
        if (radius <= 0.0F || distance < 2.5) {
            return 0.0F;
        }
        double reach = Math.min(48.0, Math.max(8.0, radius * (3.5 + 2.2 * type.look.shrapnel())));
        if (distance > reach) {
            return 0.0F;
        }
        double t = (distance - 2.5) / (reach - 2.5);
        return (float) (0.75 * Math.pow(1.0 - t, 1.15));
    }

    static float debrisFallGain(double distance, float radius, int surface, ExplosionType type) {
        if (surface == 0 || radius < 2.0F) {
            return 0.0F;
        }
        double reach = Math.min(40.0, Math.max(12.0, radius * (3.2 + 1.4 * type.look.debris())));
        if (distance > reach) {
            return 0.0F;
        }
        double t = Math.max(0.0, distance) / reach;
        return (float) (0.58 * Math.pow(1.0 - t, 1.25));
    }

    static float clampPitch(float pitch) {
        return Math.max(MIN_PITCH, Math.min(MAX_PITCH, pitch));
    }

    static int travelDelayTicks(double distance) {
        if (distance <= 0.0) {
            return 0;
        }
        return Math.min(MAX_DELAY, Math.round((float) (distance * TICKS_PER_BLOCK)));
    }

    /** Maps accumulated solid-block thickness along the blast-to-listener ray into [0, 1] occlusion. */
    static float occlusionFactor(double solidBlocks) {
        if (solidBlocks <= 0.0) {
            return 0.0F;
        }
        return (float) Math.min(1.0, 1.0 - Math.exp(-0.42 * solidBlocks));
    }

    /** Volume multiplier for an occlusion value in [0, 1] (never fully silent: thick walls still transmit bass). */
    static float occlusionGainScale(float occlusion) {
        float c = Math.max(0.0F, Math.min(1.0F, occlusion));
        return 1.0F - 0.58F * c;
    }

    /** Pitch multiplier for an occlusion value in [0, 1] (darker, lower-frequency thud behind solid walls). */
    static float occlusionPitchScale(float occlusion) {
        float c = Math.max(0.0F, Math.min(1.0F, occlusion));
        return 1.0F - 0.22F * c;
    }

    private static float measureOcclusion(ClientLevel level, double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null) {
            return 0.0F;
        }
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 origin = new Vec3(x, y + 0.35, z);
        Vec3 delta = camPos.subtract(origin);
        double len = delta.length();
        if (len <= 1.2) {
            return 0.0F;
        }
        double invLen = 1.0 / len;
        double dx = delta.x * invLen;
        double dy = delta.y * invLen;
        double dz = delta.z * invLen;
        double maxDist = Math.min(len - 0.35, OCCLUSION_MAX_DIST);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        long lastPacked = Long.MIN_VALUE;
        double solidBlocks = 0.0;
        for (double t = 0.65; t < maxDist; t += OCCLUSION_STEP) {
            int bx = Mth.floor(origin.x + dx * t);
            int by = Mth.floor(origin.y + dy * t);
            int bz = Mth.floor(origin.z + dz * t);
            long packed = BlockPos.asLong(bx, by, bz);
            if (packed == lastPacked) {
                continue;
            }
            lastPacked = packed;
            pos.set(bx, by, bz);
            if (!level.isLoaded(pos)) {
                break;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            solidBlocks += state.canOcclude() ? 1.0 : 0.35;
            if (solidBlocks >= 8.0) {
                break;
            }
        }
        return occlusionFactor(solidBlocks);
    }

    private static float measureEnclosure(ClientLevel level, double x, double y, double z) {
        int bx = Mth.floor(x);
        int by = Mth.floor(y + 0.5);
        int bz = Mth.floor(z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        boolean hasRoof = false;
        for (int dy = 1; dy <= 10; dy++) {
            pos.set(bx, by + dy, bz);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                hasRoof = true;
                break;
            }
        }

        int walled = 0;
        for (int[] dir : HORIZ_DIRS) {
            for (int step = 1; step <= 9; step++) {
                pos.set(bx + dir[0] * step, by, bz + dir[1] * step);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    walled++;
                    break;
                }
            }
        }
        return computeEnclosure(hasRoof, walled, HORIZ_DIRS.length);
    }

    private static void maybePlayShrapnelWhiz(ExplosionFx fx, ClientLevel level, float whizGain, RandomSource rand) {
        Minecraft mc = Minecraft.getInstance();
        Entity viewer = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        if (viewer == null || mc.gameRenderer == null) {
            return;
        }
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 blastOrigin = new Vec3(fx.x(), fx.y() + 0.35, fx.z());
        HitResult hit = level.clip(new ClipContext(
                blastOrigin, camPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return;
        }

        // Offset ~1.4 blocks past the player's left or right ear perpendicular to the incoming blast vector.
        Vec3 toCam = camPos.subtract(blastOrigin);
        double horizLen = Math.hypot(toCam.x, toCam.z);
        double perpX = horizLen > 1.0e-3 ? -toCam.z / horizLen : 1.0;
        double perpZ = horizLen > 1.0e-3 ? toCam.x / horizLen : 0.0;
        double side = rand.nextBoolean() ? 1.35 : -1.35;
        double wx = camPos.x + perpX * side;
        double wy = camPos.y + 0.15 + rand.nextDouble() * 0.45;
        double wz = camPos.z + perpZ * side;

        float whizPitch = clampPitch(0.92F + rand.nextFloat() * 0.24F);
        int whizDelay = 1 + rand.nextInt(2);
        scheduleAt(wx, wy, wz, ModSounds.SHRAPNEL_WHIZ.get(), whizGain, whizPitch, whizDelay, false, rand.nextLong());
    }

    private static void scheduleAt(double x, double y, double z, SoundEvent event, float gain, float pitch,
                                    int delayTicks, boolean relative, long seed) {
        float clampedGain = Math.max(0.0F, Math.min(2.0F, gain));
        Runnable task = () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            double sx = relative ? 0.0 : x;
            double sy = relative ? 0.0 : y;
            double sz = relative ? 0.0 : z;
            SimpleSoundInstance instance = new SimpleSoundInstance(
                    event.getLocation(),
                    SoundSource.PLAYERS,
                    clampedGain,
                    pitch,
                    RandomSource.create(seed),
                    false,
                    0,
                    SoundInstance.Attenuation.NONE,
                    sx, sy, sz,
                    relative);
            mc.getSoundManager().play(instance);
        };
        if (delayTicks <= 0) {
            task.run();
        } else {
            FxState.schedule(delayTicks, task);
        }
    }
}
