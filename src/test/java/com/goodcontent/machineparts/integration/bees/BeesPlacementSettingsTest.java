package com.goodcontent.machineparts.integration.bees;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BeesPlacementSettingsTest {
    private static final String ID = "complicated_bees:centrifuge";
    private static CompoundTag rated(double modifier) {
        var numerical = new NumericInputs("machine_parts:bees/separation",
            Map.of("rotor", Map.of(Measure.HANDLE_MINING_SPEED, new NumericInputs.Stat(modifier, 0))), Map.of());
        var tag = new CompoundTag();
        SettingsNbt.write(tag, new MachineSettings(ID, Map.of("bees_rate", 1 + modifier), Map.of("rotor", "tconstruct:iron"), null, numerical));
        return tag;
    }

    @Test void nestedSnapshotAlreadyAppliedByVanillaSurvivesAbsentRootButNotInvalidOverride() {
        var data = rated(.25);
        var item = new CompoundTag();
        var blockTag = new CompoundTag();
        blockTag.put("ForgeData", data.copy());
        item.put("BlockEntityTag", blockTag);
        assertFalse(BeesSettings.applyPlacedSettings(item, data, ID));
        assertEquals(1.25, SettingsNbt.read(data, ID).properties().get("bees_rate"));
        item.putInt(SettingsNbt.KEY, 6);
        assertTrue(BeesSettings.applyPlacedSettings(item, data, ID));
        assertFalse(data.contains(SettingsNbt.KEY));
    }

    @Test void boundedCacheObservesReplacementClearAndInPlaceCorruption() {
        var cache = new BeesSettings.SettingsCache();
        var original = rated(.25);
        var first = cache.resolve(original, ID);
        assertSame(first, cache.resolve(original, ID));
        var next = rated(.125);
        assertEquals(1.125, cache.resolve(next, ID).properties().get("bees_rate"));
        next.getCompound(SettingsNbt.KEY).putInt("version", 900);
        assertNull(cache.resolve(next, ID));
        next.remove(SettingsNbt.KEY);
        assertNull(cache.resolve(next, ID));
    }
}
