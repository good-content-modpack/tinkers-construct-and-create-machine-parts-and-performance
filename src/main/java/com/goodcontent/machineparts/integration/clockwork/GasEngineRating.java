package com.goodcontent.machineparts.integration.clockwork;

/** The heat draw follows the applied stress efficiency, not an uncapped item rating. */
public final class GasEngineRating {
    private GasEngineRating() {}

    public static float efficiency(float nativeEfficiency, double rating) {
        if (rating == 1 || !Float.isFinite(nativeEfficiency) || nativeEfficiency <= 0) return nativeEfficiency;
        return (float) Math.min(1, nativeEfficiency * rating);
    }

    public static double heatFactor(float nativeEfficiency, double rating) {
        if (rating == 1 || !Float.isFinite(nativeEfficiency) || nativeEfficiency <= 0) return 1;
        return efficiency(nativeEfficiency, rating) / (double) nativeEfficiency;
    }
}
