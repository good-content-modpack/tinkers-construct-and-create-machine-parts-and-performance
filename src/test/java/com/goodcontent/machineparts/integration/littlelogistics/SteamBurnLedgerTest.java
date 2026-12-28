package com.goodcontent.machineparts.integration.littlelogistics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SteamBurnLedgerTest {
    @Test void lastNativeTickOnRejectedMovementBecomesSavedCredit() {
        var shortage = SteamBurnLedger.settle(0, .5, 1.5, true);
        assertFalse(shortage.movement());
        assertEquals(0, shortage.remaining());
        assertEquals(-.5, shortage.carry());

        double loaded = SteamBurnLedger.restore(shortage.carry());
        var refilled = SteamBurnLedger.settle(10, loaded, 1.5, false);
        assertTrue(refilled.movement());
        assertEquals(9, refilled.remaining());
        assertEquals(0, refilled.carry());
        assertEquals(1.5, 1 + (10 - refilled.remaining()) - .5);
    }

    @Test void unknownSavedCarryCannotBuyFuelAndFailedRefillDoesNotCreateCredit() {
        assertEquals(0, SteamBurnLedger.restore(Double.NaN));
        assertEquals(0, SteamBurnLedger.restore(-1));
        var noDebit = SteamBurnLedger.settle(0, .5, 1.5, false);
        assertFalse(noDebit.movement());
        assertEquals(.5, noDebit.carry());
    }
}
