package com.goodcontent.machineparts.integration.prettypipes;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PrettypipesPlacementSaveTest {
    private static final String ID = "prettypipes:pressurizer";

    @Test void installOnlyOverridesAValidRestoredPressurizerWhenTheRootRatingValidates() {
        var snapshot = rated(.25);
        class Receiver implements PrettypipesPressurizerSettings {
            MachineSettings active = PrettypipesRates.readPressurizer(snapshot);
            public MachineSettings betterManufacturing$getSettings() { return active; }
            public void betterManufacturing$setSettings(MachineSettings settings) { active = settings; }
        }
        var owner = new Receiver();
        var item = new CompoundTag();
        item.put("BlockEntityTag", snapshot.copy());
        assertFalse(PrettypipesRates.installPressurizer(owner, item));
        assertEquals(1.25, PrettypipesRates.pressurizerRate(owner.active));
        item.putInt(SettingsNbt.KEY, 0);
        assertFalse(PrettypipesRates.installPressurizer(owner, item));
        assertEquals(1.25, PrettypipesRates.pressurizerRate(owner.active));
        assertTrue(PrettypipesRates.installPressurizer(owner, rated(.125)));
        var saved = new CompoundTag(); SettingsNbt.write(saved, owner.active);
        assertEquals(1.125, PrettypipesRates.pressurizerRate(PrettypipesRates.readPressurizer(saved)));
    }

    private static CompoundTag rated(double rate) {
        var saved = new CompoundTag();
        var n = new NumericInputs("machine_parts:prettypipes/pressurizer",
            Map.of("working_assembly", Map.of(Measure.HANDLE_MINING_SPEED, new NumericInputs.Stat(rate, 0))), Map.of());
        SettingsNbt.write(saved, new MachineSettings(ID, Map.of("pressurizer_rate", 1 + rate),
            Map.of("working_assembly", "tconstruct:iron"), null, n));
        return saved;
    }
}
