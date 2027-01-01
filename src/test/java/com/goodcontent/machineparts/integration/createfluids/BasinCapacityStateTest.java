package com.goodcontent.machineparts.integration.createfluids;

import com.goodcontent.machineparts.mixin.createfluids.FluidCapacityMixins;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BasinCapacityStateTest {
    @Test void injectedSegmentInterfacesAreLoadableByCreate() {
        // Forge rejects ordinary class loads from a registered mixin package.
        var interfaces = FluidCapacityMixins.TankSegmentCapacity.class.getInterfaces();
        assertEquals(1, interfaces.length);
        assertEquals(BasinTankCapacity.class, interfaces[0]);
        assertFalse(interfaces[0].getName().startsWith("com.goodcontent.machineparts.mixin."));
    }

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
