package com.goodcontent.machineparts.integration.precisionquarry;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InscriberRatingTest {
    @Test void boundedUnsupportedRatingsSurviveIndependentSaveAndPaidItemCopies() {
        var unknown = new CompoundTag(); unknown.putInt("version", 400); unknown.putString("unknown", "keep");
        var holder = new CompoundTag(); holder.put(SettingsNbt.KEY, unknown);
        var rating = new InscriberRating(); rating.read(holder);
        assertNull(rating.active());
        unknown.putString("unknown", "mutated source");
        var paid = new CompoundTag(); paid.putInt("native_priority", 1);
        rating.write(paid);
        assertEquals(1, paid.getInt("native_priority"));
        assertEquals("keep", paid.getCompound(SettingsNbt.KEY).getString("unknown"));
        paid.getCompound(SettingsNbt.KEY).putString("unknown", "mutated export");
        var saved = new CompoundTag(); rating.write(saved);
        assertEquals("keep", saved.getCompound(SettingsNbt.KEY).getString("unknown"));
        rating.read(new CompoundTag());
        var plain = new CompoundTag(); rating.write(plain);
        assertFalse(plain.contains(SettingsNbt.KEY));
    }

    @Test void knownInscriberRecordStillAppliesAfterRoundTrip() {
        var inputs = new NumericInputs("machine_parts:ae2/precision", Map.of("tooling",
            Map.of(Measure.HEAD_ATTACK, new NumericInputs.Stat(9, 6))), Map.of());
        var holder = new CompoundTag();
        SettingsNbt.write(holder, new MachineSettings(InscriberRating.OUTPUT,
            Map.of("work_rate", 1.5), Map.of("tooling", "tconstruct:iron"), null, inputs));
        var rating = new InscriberRating(); rating.read(holder);
        assertEquals(1.5, rating.active().rate());
        var saved = new CompoundTag(); rating.write(saved);
        assertEquals(holder, saved);
    }
}
