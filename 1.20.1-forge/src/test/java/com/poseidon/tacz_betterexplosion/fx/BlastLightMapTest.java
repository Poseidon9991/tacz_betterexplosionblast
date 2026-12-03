package com.poseidon.tacz_betterexplosion.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BlastLightMapTest {

    @AfterEach
    void cleanup() {
        BlastLightMap.clear();
    }

    @Test
    void tracksEmissionsAndResetsFastPathWhenEmpty() {
        assertFalse(BlastLightMap.hasActive());
        assertEquals(0, BlastLightMap.emissionAt(1234L));

        BlastLightMap.put(1234L, 12);
        assertTrue(BlastLightMap.hasActive());
        assertEquals(12, BlastLightMap.emissionAt(1234L));
        assertEquals(0, BlastLightMap.emissionAt(9999L));

        // Putting a higher value raises it; lower value keeps the brighter flash; >15 clamps to 15.
        BlastLightMap.put(1234L, 9);
        assertEquals(12, BlastLightMap.emissionAt(1234L));
        BlastLightMap.put(1234L, 20);
        assertEquals(15, BlastLightMap.emissionAt(1234L));

        BlastLightMap.remove(1234L);
        assertFalse(BlastLightMap.hasActive());
        assertEquals(0, BlastLightMap.emissionAt(1234L));
    }
}
