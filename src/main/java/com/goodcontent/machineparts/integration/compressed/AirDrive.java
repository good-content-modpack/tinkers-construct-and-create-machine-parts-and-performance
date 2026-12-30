package com.goodcontent.machineparts.integration.compressed;

/** Signed setting, relative to native shaft direction. No block or item IDs change. */
public interface AirDrive {
    int manufacturing$setting();
    void manufacturing$adjust(boolean reverse);

    static int valid(int rpm) {
        return switch (Math.abs(rpm)) {
            case 8, 16, 32, 64, 128, 256 -> rpm;
            default -> 256;
        };
    }

    static int next(int rpm, boolean reverse) {
        if (reverse) return -rpm;
        return Math.abs(rpm) == 8 ? rpm * 32 : rpm / 2;
    }

    // A single motor with three displacement ranges. Below 64 RPM the
    // largest displacement is throttled rather than gaining infinite torque.
    static int displacement(int rpm) { return Math.min(4, 256 / Math.abs(valid(rpm))); }

    static float speed(int setting, double rating) {
        return (float) Math.copySign(Math.min(Math.abs(setting), 256 * rating / displacement(setting)), setting);
    }

    static float flow(int setting, double rating, float nominal, boolean spinning, boolean loaded) {
        if (!spinning) return 0;
        float fraction = Math.abs(speed(setting, rating)) * displacement(setting) / 256;
        return nominal * fraction * (loaded ? 1f : .1f);
    }
}
