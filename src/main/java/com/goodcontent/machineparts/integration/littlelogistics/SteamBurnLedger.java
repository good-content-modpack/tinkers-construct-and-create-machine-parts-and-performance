package com.goodcontent.machineparts.integration.littlelogistics;

/** Settles rated movement after Little Logistics has either debited a tick or refilled. */
public final class SteamBurnLedger {
    private SteamBurnLedger() {}

    public record Settlement(int remaining, double carry, boolean movement) {}

    public static Settlement settle(int remaining, double carry, double rate, boolean nativeDebit) {
        double owed = carry + rate - (nativeDebit ? 1 : 0);
        if (owed >= 1) {
            int extra = (int)Math.floor(owed);
            if (remaining < extra) return new Settlement(remaining, carry - (nativeDebit ? 1 : 0), false);
            remaining -= extra;
            owed -= extra;
        } else if (owed <= -1) {
            remaining++;
            owed++;
        }
        return new Settlement(remaining, owed, true);
    }

    public static double restore(double saved) {
        return Double.isFinite(saved) && saved > -1 && saved < 1 ? saved : 0;
    }
}
