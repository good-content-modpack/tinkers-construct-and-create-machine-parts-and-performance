package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompressedBlowerBoundariesTest {
    private static final String WOVEN = "compressedcreativity:mesh_woven";
    private static final String SPLASHING = "compressedcreativity:mesh_splashing";

    @Test void unratedInstalledMeshLimitsBoostAndCacheObservesInPlaceEditOrReplacement() {
        var cache = new CompressedBlowerRates.MeshCache();
        var tag = new CompoundTag();
        assertEquals(1, CompressedBlowerRates.rateWithMesh(1.25, WOVEN, null, cache));
        var inputs = new NumericInputs("machine_parts:inherit/airflow", Map.of(), Map.of("source", Map.of("airflow", 1.20)));
        var mesh = new MachineSettings(WOVEN, Map.of("airflow", 1.20), Map.of(), null, inputs);
        SettingsNbt.write(tag, mesh);
        assertEquals(1.20, CompressedBlowerRates.rateWithMesh(1.25, WOVEN, tag, cache));
        assertEquals(1, CompressedBlowerRates.rateWithMesh(1.25, SPLASHING, tag, cache), "wrong physical mesh ID");
        assertEquals(1.20, CompressedBlowerRates.rateWithMesh(1.25, WOVEN, tag, cache));
        tag.getCompound(SettingsNbt.KEY).putInt("version", 900);
        assertEquals(1, CompressedBlowerRates.rateWithMesh(1.25, WOVEN, tag, cache));
        tag.remove(SettingsNbt.KEY);
        assertEquals(1, CompressedBlowerRates.rateWithMesh(1.25, WOVEN, tag, cache));
    }

    @Test void onlyPublishedBlockRolesCanCarryVariantBehavior() {
        assertEquals("airflow", CompressedVariant.requiredProperty("compressedcreativity:industrial_air_blower"));
        assertEquals("pressure_envelope", CompressedVariant.requiredProperty("compressedcreativity:bracketed_pressure_tube"));
        assertNull(CompressedVariant.requiredProperty(WOVEN));
        assertNull(CompressedVariant.requiredProperty("compressedcreativity:any_unregistered_output"));
    }
}
