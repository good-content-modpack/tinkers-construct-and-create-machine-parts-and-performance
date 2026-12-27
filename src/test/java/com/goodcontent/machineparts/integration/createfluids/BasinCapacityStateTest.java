package com.goodcontent.machineparts.integration.createfluids;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BasinCapacityStateTest {
    @Test void clearingRatingBlocksNewFillsUntilExcessIsDrainedThenRestoresNativeCapacity() {
        var segment = new BasinCapacityState(1000);
        segment.setRatedCapacity(1500);
        assertEquals(1500, segment.capacity(1400));
        segment.setRatedCapacity(null);
        assertEquals(1400, segment.capacity(1400));
        assertEquals(1200, segment.capacity(1200));
        assertEquals(1000, segment.capacity(900));
    }

    @Test void excessLoadedWithoutRatingRemainsDrainable() {
        var segment = new BasinCapacityState(1000);
        assertEquals(1200, segment.capacity(1200));
        assertEquals(1000, segment.capacity(0));
    }
}
