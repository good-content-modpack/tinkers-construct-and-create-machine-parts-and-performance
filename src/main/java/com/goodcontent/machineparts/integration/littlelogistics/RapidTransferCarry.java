package com.goodcontent.machineparts.integration.littlelogistics;

/** Fractional extras/skips are scoped to one hopper and never bypass native transaction checks. */
public final class RapidTransferCarry {
    private double rate = 1;
    private double remainder;

    public void observeRate(double offered) {
        double current = Double.isFinite(offered) && offered >= .75 && offered <= 1.5 ? offered : 1;
        if (rate != current) { rate = current; remainder = 0; }
    }

    public boolean adjustmentDue() {
        remainder += Math.abs(1 - rate);
        if (remainder < 1 - 1e-9) return false;
        remainder = Math.max(0, remainder - 1);
        return true;
    }
}
