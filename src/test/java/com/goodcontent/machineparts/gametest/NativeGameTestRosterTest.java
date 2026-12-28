package com.goodcontent.machineparts.gametest;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeGameTestRosterTest {
    @Test void matchingCountAloneCannotPass() {
        assertDoesNotThrow(() -> NativeGameTestRoster.check("alpha,beta", List.of("beta", "alpha")));
        assertThrows(IllegalStateException.class, () -> NativeGameTestRoster.check("alpha,beta", List.of("alpha", "gamma")));
        assertThrows(IllegalStateException.class, () -> NativeGameTestRoster.check("alpha,beta", List.of("alpha", "alpha")));
    }
}
