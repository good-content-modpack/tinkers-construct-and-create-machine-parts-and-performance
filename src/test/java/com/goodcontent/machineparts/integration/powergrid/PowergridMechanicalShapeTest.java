package com.goodcontent.machineparts.integration.powergrid;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PowergridMechanicalShapeTest {
    @Test void motorAndGeneratorBindingsAreCheckedBeforeLoadingMaterials() {
        String motor = "powergrid:electric_motor", function = "machine_parts:powergrid/motors";
        assertDoesNotThrow(() -> PowergridPartSettings.validateShape(motor, function, Set.of("rotor")));
        assertThrows(IllegalArgumentException.class, () -> PowergridPartSettings.validateShape(motor, function, Set.of("shaft")));
        assertThrows(IllegalArgumentException.class, () ->
            PowergridPartSettings.validateShape("powergrid:generator_commutator", function, Set.of("rotor")));
        assertDoesNotThrow(() -> PowergridPartSettings.validateShape("powergrid:generator_commutator",
            "machine_parts:powergrid/generation", Set.of("shaft", "surface")));
    }

    @Test void heaterRequiresTheNativeSupportAndEveryResistorPosition() {
        String heater = "powergrid:basin_heater", function = "machine_parts:powergrid/heating";
        assertDoesNotThrow(() -> PowergridPartSettings.validateShape(heater, function,
            Set.of("thermal_support", "coil_0", "coil_1", "coil_2", "coil_3", "coil_4")));
        assertThrows(IllegalArgumentException.class, () -> PowergridPartSettings.validateShape(heater, function,
            Set.of("thermal_support", "coil_0", "coil_1", "coil_2", "coil_3", "coil_5")));
    }
}
