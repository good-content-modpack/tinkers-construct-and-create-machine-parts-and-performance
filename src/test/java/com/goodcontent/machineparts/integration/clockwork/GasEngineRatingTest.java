package com.goodcontent.machineparts.integration.clockwork;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GasEngineRatingTest {
    @Test void heatTracksTheActualCappedStressChange() {
        assertEquals(0.75f, GasEngineRating.efficiency(0.5f, 1.5));
        assertEquals(1.5, GasEngineRating.heatFactor(0.5f, 1.5));
        assertEquals(1f, GasEngineRating.efficiency(0.875f, 1.5));
        assertEquals(1 / 0.875, GasEngineRating.heatFactor(0.875f, 1.5));
        assertEquals(1, GasEngineRating.heatFactor(1f, 1.5));
        assertEquals(0.75, GasEngineRating.heatFactor(1f, 0.75));
        assertEquals(1, GasEngineRating.heatFactor(0f, 1.5));
    }
}
