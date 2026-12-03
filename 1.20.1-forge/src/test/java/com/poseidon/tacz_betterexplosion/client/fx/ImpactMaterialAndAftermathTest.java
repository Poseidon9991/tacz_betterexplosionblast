package com.poseidon.tacz_betterexplosion.client.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.poseidon.tacz_betterexplosion.fx.ExplosionTier;
import com.poseidon.tacz_betterexplosion.fx.ExplosionType;
import com.poseidon.tacz_betterexplosion.fx.Quality;
import org.junit.jupiter.api.Test;

class ImpactMaterialAndAftermathTest {

    @Test
    void flashLightEmissionAndDurationScaleWithTierAndUnderwater() {
        assertEquals(11, BlastFlashLight.emissionFor(ExplosionTier.MINI, false));
        assertEquals(13, BlastFlashLight.emissionFor(ExplosionTier.SMALL, false));
        assertEquals(15, BlastFlashLight.emissionFor(ExplosionTier.MEDIUM, false));
        assertEquals(15, BlastFlashLight.emissionFor(ExplosionTier.HUGE, false));
        assertEquals(11, BlastFlashLight.emissionFor(ExplosionTier.HUGE, true));

        assertTrue(BlastFlashLight.durationFor(ExplosionTier.MINI) < BlastFlashLight.durationFor(ExplosionTier.MEDIUM));
        assertTrue(BlastFlashLight.durationFor(ExplosionTier.MEDIUM) < BlastFlashLight.durationFor(ExplosionTier.HUGE));
    }

    @Test
    void impactMaterialTuningDifferentiatesMetalSnowWoodAndSoil() {
        assertTrue(ImpactMaterial.METAL.sparkScale() > ImpactMaterial.DEFAULT.sparkScale());
        assertTrue(ImpactMaterial.METAL.dustScale() < ImpactMaterial.DEFAULT.dustScale());

        assertTrue(ImpactMaterial.SOIL_SAND.dustScale() > ImpactMaterial.DEFAULT.dustScale());
        assertTrue(ImpactMaterial.SOIL_SAND.debrisScale() > ImpactMaterial.DEFAULT.debrisScale());

        assertTrue(ImpactMaterial.WOOD.emberBonus() > 0);
        assertTrue(ImpactMaterial.WOOD.aftermathWaveDelta() > 0);

        assertTrue(ImpactMaterial.SNOW_ICE.snowMist());
        assertTrue(ImpactMaterial.SNOW_ICE.sparkScale() < 0.6);
        assertNotNull(ImpactMaterial.SNOW_ICE.dustTintOverride());
        assertNull(ImpactMaterial.DEFAULT.dustTintOverride());
    }

    @Test
    void aftermathWavesRespectQualityTierMaterialAndUnderwater() {
        assertEquals(0, ExplosionVfx.aftermathWaves(
                ExplosionTier.HUGE, ExplosionType.HEAVY, ImpactMaterial.WOOD, Quality.LOW, false));
        assertEquals(0, ExplosionVfx.aftermathWaves(
                ExplosionTier.HUGE, ExplosionType.HEAVY, ImpactMaterial.SNOW_ICE, Quality.HIGH, false));
        assertEquals(0, ExplosionVfx.aftermathWaves(
                ExplosionTier.SMALL, ExplosionType.STANDARD, ImpactMaterial.STONE, Quality.HIGH, false));
        assertEquals(1, ExplosionVfx.aftermathWaves(
                ExplosionTier.SMALL, ExplosionType.STANDARD, ImpactMaterial.WOOD, Quality.HIGH, false));
        assertEquals(2, ExplosionVfx.aftermathWaves(
                ExplosionTier.MEDIUM, ExplosionType.STANDARD, ImpactMaterial.STONE, Quality.HIGH, false));
        assertEquals(3, ExplosionVfx.aftermathWaves(
                ExplosionTier.MEDIUM, ExplosionType.ROCKET, ImpactMaterial.STONE, Quality.HIGH, false));
        assertEquals(4, ExplosionVfx.aftermathWaves(
                ExplosionTier.HUGE, ExplosionType.HEAVY, ImpactMaterial.WOOD, Quality.HIGH, false));
        assertEquals(2, ExplosionVfx.aftermathWaves(
                ExplosionTier.HUGE, ExplosionType.HEAVY, ImpactMaterial.WOOD, Quality.MEDIUM, false));

        // Underwater produces delayed bubble streams even for SMALL+, capped at 2 on HIGH and 1 on MEDIUM
        assertEquals(0, ExplosionVfx.aftermathWaves(
                ExplosionTier.MINI, ExplosionType.STANDARD, ImpactMaterial.DEFAULT, Quality.HIGH, true));
        assertEquals(1, ExplosionVfx.aftermathWaves(
                ExplosionTier.SMALL, ExplosionType.STANDARD, ImpactMaterial.DEFAULT, Quality.HIGH, true));
        assertEquals(2, ExplosionVfx.aftermathWaves(
                ExplosionTier.LARGE, ExplosionType.ROCKET, ImpactMaterial.DEFAULT, Quality.HIGH, true));
        assertEquals(1, ExplosionVfx.aftermathWaves(
                ExplosionTier.LARGE, ExplosionType.ROCKET, ImpactMaterial.DEFAULT, Quality.MEDIUM, true));
    }
}
