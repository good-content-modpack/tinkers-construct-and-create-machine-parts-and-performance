package com.goodcontent.machineparts.integration.pneupressure;

/** Pack calibration: 102.4 SU per mL/t directly, 15*(pi/30)^2 W per SU
 * (clutch force times rotor angular speed), 10 FE/t per W. Charge 216 FE/mL before heat losses
 * instead of the upstream 5. Never ask for more than the native FE buffer. */
public final class FluxWork {
    private FluxWork() {}
    public static final int BUFFER = 100_000;
    public static final double SCALE = 216.0 / 5;
    public static int charge(float nativeDraw) {
        return (int) Math.min(BUFFER, Math.ceil(nativeDraw * SCALE));
    }
    public static float output(float air, float nativeDraw) {
        return (float) (air * Math.min(1, BUFFER / (nativeDraw * SCALE)));
    }
}
