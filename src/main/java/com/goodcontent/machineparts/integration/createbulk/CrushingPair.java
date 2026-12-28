package com.goodcontent.machineparts.integration.createbulk;

import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;

/** Select the powered opposing pair that explains Create's controller facing. */
final class CrushingPair {
    record Wheel(Axis axle, float speed, double rate) {}

    private CrushingPair() {}

    static double rate(Direction facing, Function<Direction, Wheel> adjacent) {
        boolean found = false;
        double result = 1;
        for (Axis pair : Axis.values()) {
            if (pair == facing.getAxis()) continue;
            Direction positiveSide = Direction.fromAxisAndDirection(pair, AxisDirection.POSITIVE);
            Wheel positive = adjacent.apply(positiveSide), negative = adjacent.apply(positiveSide.getOpposite());
            if (positive == null || negative == null || positive.axle() != negative.axle()
                || positive.axle() == pair || positive.axle() == facing.getAxis()
                || !Float.isFinite(positive.speed()) || !Float.isFinite(negative.speed())
                || positive.speed() == 0 || negative.speed() == 0
                || (positive.speed() > 0) == (negative.speed() > 0)) continue;
            // Create takes the axle × pair cross product and signs it by the wheel speed
            // and the direction from that wheel toward the controller (negative here).
            int cross = (positive.axle().ordinal() + 1) % 3 == pair.ordinal() ? 1 : -1;
            int flow = positive.speed() > 0 ? -cross : cross;
            if (flow != facing.getAxisDirection().getStep()) continue;
            if (found) return 1; // No unique physical pair for this facing.
            found = true;
            result = Math.min(positive.rate(), negative.rate());
        }
        return result;
    }
}
