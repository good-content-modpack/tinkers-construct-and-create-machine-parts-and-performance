package com.goodcontent.machineparts.integration.create;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillEngineeringCutterTest {
    @Test void onlyMatchingNativeCutterFunctionsMayDriveTheTierAndRatePolicy() {
        assertTrue(DrillEngineering.isCutterSettings(settings(DrillEngineering.CHASSIS, DrillEngineering.FUNCTION, "head")));
        assertTrue(DrillEngineering.isCutterSettings(settings(DrillEngineering.SAW, DrillEngineering.SAW_FUNCTION, "blade")));
        assertFalse(DrillEngineering.isCutterSettings(settings(DrillEngineering.SAW, DrillEngineering.FUNCTION, "head")));
        assertFalse(DrillEngineering.isCutterSettings(settings("create:mechanical_press", DrillEngineering.SAW_FUNCTION, "blade")));
    }

    private static MachineSettings settings(String output, String function, String part) {
        var inputs = new NumericInputs(function, Map.of(part, Map.of(Measure.HEAD_MINING_SPEED, new NumericInputs.Stat(9, 6))), Map.of());
        return new MachineSettings(output, Map.of("work_rate", 1.5), Map.of(part, "tconstruct:iron"), "minecraft:iron", inputs);
    }
}
