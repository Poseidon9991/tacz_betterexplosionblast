package com.poseidon.tacz_betterexplosion.client.fx;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Broad physical material category of the block hit by an explosion, driving material-specific sparks,
 * dust density/tint, debris weight, and lingering smolder behaviour across vanilla and modded blocks.
 */
public enum ImpactMaterial {
    /** Iron, copper, anvil, netherite, chains — bright ricochet spark showers, minimal dust. */
    METAL(1.75, 0.55, 0.75, 0, 0, false, null),
    /** Stone, deepslate, concrete, basalt, terracotta, glass — heavy debris + rock-strike sparks. */
    STONE(1.25, 1.10, 1.20, 0, 0, false, null),
    /** Logs, planks, leaves, wool — splinters, burning embers, and extra lingering smolder. */
    WOOD(1.15, 0.85, 1.15, 5, 1, false, null),
    /** Snow and ice — cold white powder plume, snowflakes/mist, suppressed sparks and no smolder. */
    SNOW_ICE(0.45, 1.35, 1.05, 0, -10, true, new float[] {0.90F, 0.94F, 0.98F}),
    /** Sand, gravel, dirt, grass, mud — thick billowing dust cloud and clumps, fewer sparks. */
    SOIL_SAND(0.75, 1.35, 1.25, 0, 0, false, null),
    /** Open air or uncategorized blocks — neutral baseline multipliers. */
    DEFAULT(1.0, 1.0, 1.0, 0, 0, false, null);

    private final double sparkScale;
    private final double dustScale;
    private final double debrisScale;
    private final int emberBonus;
    private final int aftermathWaveDelta;
    private final boolean snowMist;
    private final float[] dustTintOverride;

    ImpactMaterial(
            double sparkScale,
            double dustScale,
            double debrisScale,
            int emberBonus,
            int aftermathWaveDelta,
            boolean snowMist,
            float[] dustTintOverride) {
        this.sparkScale = sparkScale;
        this.dustScale = dustScale;
        this.debrisScale = debrisScale;
        this.emberBonus = emberBonus;
        this.aftermathWaveDelta = aftermathWaveDelta;
        this.snowMist = snowMist;
        this.dustTintOverride = dustTintOverride;
    }

    public double sparkScale() {
        return sparkScale;
    }

    public double dustScale() {
        return dustScale;
    }

    public double debrisScale() {
        return debrisScale;
    }

    public int emberBonus() {
        return emberBonus;
    }

    public int aftermathWaveDelta() {
        return aftermathWaveDelta;
    }

    public boolean snowMist() {
        return snowMist;
    }

    /** Optional RGB override for dust colour (e.g. crisp white snow powder), or {@code null} to use map colour. */
    public float[] dustTintOverride() {
        return dustTintOverride == null ? null : dustTintOverride.clone();
    }

    /** Classifies any vanilla or modded {@link BlockState} using block tags first and {@link SoundType} fallback. */
    public static ImpactMaterial of(BlockState state) {
        if (state == null || state.isAir()) {
            return DEFAULT;
        }
        if (state.is(BlockTags.SNOW) || state.is(BlockTags.ICE)) {
            return SNOW_ICE;
        }
        if (state.is(BlockTags.LOGS)
                || state.is(BlockTags.PLANKS)
                || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.WOOL)) {
            return WOOD;
        }
        if (state.is(BlockTags.SAND)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.SOUL_FIRE_BASE_BLOCKS)) {
            return SOIL_SAND;
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.TERRACOTTA)) {
            return STONE;
        }

        SoundType sound = state.getSoundType();
        if (sound == SoundType.METAL
                || sound == SoundType.ANVIL
                || sound == SoundType.COPPER
                || sound == SoundType.CHAIN
                || sound == SoundType.NETHERITE_BLOCK
                || sound == SoundType.LODESTONE
                || sound == SoundType.LANTERN) {
            return METAL;
        }
        if (sound == SoundType.SNOW || sound == SoundType.POWDER_SNOW) {
            return SNOW_ICE;
        }
        if (sound == SoundType.WOOD
                || sound == SoundType.BAMBOO_WOOD
                || sound == SoundType.CHERRY_WOOD
                || sound == SoundType.NETHER_WOOD
                || sound == SoundType.STEM
                || sound == SoundType.WOOL
                || sound == SoundType.BAMBOO
                || sound == SoundType.SCAFFOLDING) {
            return WOOD;
        }
        if (sound == SoundType.SAND
                || sound == SoundType.GRAVEL
                || sound == SoundType.GRASS
                || sound == SoundType.MUD
                || sound == SoundType.ROOTED_DIRT
                || sound == SoundType.SOUL_SAND
                || sound == SoundType.SOUL_SOIL
                || sound == SoundType.WET_GRASS
                || sound == SoundType.NYLIUM
                || sound == SoundType.SUSPICIOUS_SAND
                || sound == SoundType.SUSPICIOUS_GRAVEL) {
            return SOIL_SAND;
        }
        if (sound == SoundType.STONE
                || sound == SoundType.DEEPSLATE
                || sound == SoundType.DEEPSLATE_BRICKS
                || sound == SoundType.DEEPSLATE_TILES
                || sound == SoundType.POLISHED_DEEPSLATE
                || sound == SoundType.BASALT
                || sound == SoundType.NETHER_BRICKS
                || sound == SoundType.NETHERRACK
                || sound == SoundType.TUFF
                || sound == SoundType.CALCITE
                || sound == SoundType.AMETHYST
                || sound == SoundType.DRIPSTONE_BLOCK
                || sound == SoundType.GLASS
                || sound == SoundType.GILDED_BLACKSTONE) {
            return STONE;
        }
        return DEFAULT;
    }
}
