package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericEvaluator;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompressedInheritanceTest {
    @Test void nearLimitWovenAncestryCannotMakeTheNativeFillResultThrow() {
        var provenance = new NumericInputs("machine_parts:inherit/airflow", Map.of(), Map.of("source", Map.of("airflow", 1.25)));
        for (int total = 1_700; total <= 2_048; total++) {
            var labels = new HashMap<String, String>();
            for (int remaining = total, i = 0; remaining > 0; i++, remaining -= 192)
                labels.put("frame" + i, "m".repeat(Math.min(remaining, 192)));
            var woven = new MachineSettings("compressedcreativity:mesh_woven", Map.of("airflow", 1.25), labels, null, provenance);
            var saved = SettingsNbt.tryInheritedRecord(woven.output(), "airflow", woven);
            if (saved == null) break;
            if (SettingsNbt.tryInheritedRecord("compressedcreativity:incomplete_mesh_splashing", "airflow", woven) != null) continue;
            var holder = new CompoundTag(); holder.put(SettingsNbt.KEY, saved);
            assertEquals(woven, SettingsNbt.read(holder, woven.output()));
            assertNull(SettingsNbt.tryInheritedRecord("compressedcreativity:incomplete_mesh_splashing", "airflow", woven));
            return;
        }
        fail("Expected valid woven settings near the text limit that cannot fit the longer incomplete-mesh ID");
    }

    @Test void schematicAcceptsCraftedOrInheritedMatchingNativeTubeAndRejectsUnpaidRatings() {
        String id = "pneumaticcraft:pressure_tube";
        var actual = craftedTube(id, 8, "tconstruct:iron");
        var bracket = SettingsNbt.inherit("compressedcreativity:bracketed_pressure_tube", TubeCost.PROPERTY, actual);
        var wanted = SettingsNbt.inherit(id, TubeCost.PROPERTY, bracket);
        assertNotEquals(actual, wanted, "Raw provenance is different by design");
        assertTrue(TubeCost.matches(id, wanted, encode(actual)));
        assertTrue(TubeCost.matches(id, wanted, encode(wanted)));
        assertFalse(TubeCost.matches(id, wanted, encode(craftedTube(id, 9, "tconstruct:iron"))));
        assertFalse(TubeCost.matches(id, wanted, encode(craftedTube(id, 8, "tconstruct:copper"))));
        assertFalse(TubeCost.matches(id, wanted, new CompoundTag()));
    }

    private static MachineSettings craftedTube(String id, double durability, String material) {
        var numeric = new NumericInputs("machine_parts:pneupressure/pressure",
            Map.of("body", Map.of(Measure.HEAD_DURABILITY, new NumericInputs.Stat(durability, 10))), Map.of());
        return new MachineSettings(id, NumericEvaluator.evaluate(id, numeric, null), Map.of("body", material), null, numeric);
    }

    private static CompoundTag encode(MachineSettings settings) {
        var tag = new CompoundTag();
        SettingsNbt.write(tag, settings);
        return tag;
    }
}
