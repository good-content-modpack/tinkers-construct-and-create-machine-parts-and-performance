package com.goodcontent.machineparts.integration.createactors;

import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PloughPistonPayloadTest {
    @Test void vacantPloughHasNoPayloadToLose() {
        var saved = new CompoundTag();
        assertTrue(CreateActorsPloughBlockEntity.isEmptyPistonPayload(saved));
        saved.put("ForgeData", new CompoundTag());
        saved.put("ForgeCaps", new CompoundTag());
        assertTrue(CreateActorsPloughBlockEntity.isEmptyPistonPayload(saved));
    }

    @Test void anyRealSettingsOrAttachedStateKeepNativeBlockEntityRejection() {
        for (String field : new String[] {SettingsNbt.KEY, "ForgeData", "ForgeCaps", "unrecognized"}) {
            var saved = new CompoundTag();
            var value = new CompoundTag();
            value.putInt("present", 1);
            saved.put(field, value);
            assertFalse(CreateActorsPloughBlockEntity.isEmptyPistonPayload(saved), field);
        }
    }
}
