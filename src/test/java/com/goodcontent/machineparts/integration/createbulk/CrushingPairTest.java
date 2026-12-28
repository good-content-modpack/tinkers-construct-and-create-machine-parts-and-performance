package com.goodcontent.machineparts.integration.createbulk;

import java.util.EnumMap;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CrushingPairTest {
    @Test void unrelatedWheelDoesNotCancelOrDiluteTheOpposingPair() {
        var wheels = new EnumMap<Direction, CrushingPair.Wheel>(Direction.class);
        wheels.put(Direction.EAST, new CrushingPair.Wheel(Axis.Z, 64, .8));
        wheels.put(Direction.WEST, new CrushingPair.Wheel(Axis.Z, -64, 1.2));
        wheels.put(Direction.UP, new CrushingPair.Wheel(Axis.X, 32, .75));
        assertEquals(.8, CrushingPair.rate(Direction.DOWN, wheels::get));
        assertEquals(1, CrushingPair.rate(Direction.UP, wheels::get));
    }

    @Test void orphanMismatchAndCoRotationDoNotGiveAnUnpaidBonus() {
        var wheels = new EnumMap<Direction, CrushingPair.Wheel>(Direction.class);
        wheels.put(Direction.EAST, new CrushingPair.Wheel(Axis.Z, 64, 1.4));
        assertEquals(1, CrushingPair.rate(Direction.DOWN, wheels::get));
        wheels.put(Direction.WEST, new CrushingPair.Wheel(Axis.X, -64, 1.4));
        assertEquals(1, CrushingPair.rate(Direction.DOWN, wheels::get));
        wheels.put(Direction.WEST, new CrushingPair.Wheel(Axis.Z, 64, 1.4));
        assertEquals(1, CrushingPair.rate(Direction.DOWN, wheels::get));
    }

    @Test void verticalPairCanDriveHorizontalFacingWithoutChoosingAdjacentSingletons() {
        var wheels = new EnumMap<Direction, CrushingPair.Wheel>(Direction.class);
        wheels.put(Direction.UP, new CrushingPair.Wheel(Axis.Z, 16, 1.2));
        wheels.put(Direction.DOWN, new CrushingPair.Wheel(Axis.Z, -16, 1.3));
        wheels.put(Direction.EAST, new CrushingPair.Wheel(Axis.Y, -64, .75));
        assertEquals(1.2, CrushingPair.rate(Direction.EAST, wheels::get));
    }
}
