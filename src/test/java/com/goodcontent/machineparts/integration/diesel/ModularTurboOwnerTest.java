package com.goodcontent.machineparts.integration.diesel;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericEvaluator;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModularTurboOwnerTest {
    private static MachineSettings turbo(double value) {
        var stat = new NumericInputs.Stat(value, 10);
        var input = new NumericInputs(DieselSettings.FUNCTION,
            Map.of("rod", Map.of(Measure.HANDLE_MINING_SPEED, stat, Measure.HANDLE_DURABILITY, stat),
                   "chamber", Map.of(Measure.HEAD_MINING_SPEED, stat, Measure.HEAD_DURABILITY, stat)),
            Map.of("impeller", Map.of("baseline", 1.0)));
        return new MachineSettings(DieselSettings.TURBO, NumericEvaluator.evaluate(DieselSettings.TURBO, input, null),
            Map.of("rod", "tconstruct:iron", "chamber", "tconstruct:iron"), null, input);
    }

    @Test void movedLegacyRatingRoundTripsOnControllerAndNoLongerExistsOnSegment() {
        var root = new Owner(); var segment = new Owner();
        var paid = turbo(12);
        segment.manufacturing$setTurbo(SettingsNbt.read(DieselEngineData.addonTag(paid), DieselSettings.TURBO));
        int[] installs = {0};
        assertTrue(ModularTurboOwner.recoverLegacy(new BlockPos(2, 1, 1), new BlockPos(1, 1, 1),
            true, segment, root, () -> installs[0]++));
        assertEquals(1, installs[0]);
        assertEquals(paid.properties(), SettingsNbt.read(DieselEngineData.addonTag(root.settings), DieselSettings.TURBO).properties());
        assertTrue(DieselEngineData.addonTag(segment.settings).isEmpty());
    }

    @Test void neverErasesCrossChunkOrCompetingPaidSettings() {
        var root = new Owner(); var segment = new Owner();
        segment.manufacturing$setTurbo(turbo(12));
        BlockPos controller = new BlockPos(15, 1, 1);
        assertFalse(ModularTurboOwner.recoverLegacy(new BlockPos(16, 1, 1), controller, true,
            segment, root, () -> fail("must not split persistence across chunks")));
        assertFalse(ModularTurboOwner.recoverLegacy(new BlockPos(14, 1, 1), controller, false,
            segment, root, () -> fail("must not overwrite a paid native controller upgrade")));
        assertNotNull(segment.settings);
        assertNull(root.settings);
    }

    private static final class Owner implements DieselEngineData {
        MachineSettings settings;
        public MachineSettings manufacturing$engine() { return null; }
        public MachineSettings manufacturing$turbo() { return settings; }
        public void manufacturing$setEngine(MachineSettings settings) { fail(); }
        public void manufacturing$setTurbo(MachineSettings settings) { this.settings = settings; }
    }
}
