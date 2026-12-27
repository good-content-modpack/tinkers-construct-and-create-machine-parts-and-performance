package com.goodcontent.machineparts.integration.pneumatictools;

import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PneumatictoolsRatingTest {
    @Test void storedBitCanOnlyAugmentTheNativeRestoredItem() {
        var saved = new CompoundTag();
        saved.putString("id", PneuDrillBitSource.DIAMOND);
        saved.putByte("Count", (byte) 1);
        var raw = new CompoundTag(); raw.putInt("version", 400); raw.putString("opaque", "keep");
        var savedTag = new CompoundTag(); savedTag.put(SettingsNbt.KEY, raw); savedTag.putString("unrelated", "no");
        saved.put("tag", savedTag);
        assertNull(PneumatictoolsRuntime.storedRatingFor(saved, ""));
        assertNull(PneumatictoolsRuntime.storedRatingFor(saved, PneuDrillBitSource.NETHERITE));
        var restored = PneumatictoolsRuntime.storedRatingFor(saved, PneuDrillBitSource.DIAMOND);
        assertEquals(raw, restored);
        assertNotSame(raw, restored);
        saved.putByte("Count", (byte) 2);
        assertNull(PneumatictoolsRuntime.storedRatingFor(saved, PneuDrillBitSource.DIAMOND));
    }

    @Test void thermoTransferCopiesOnlyRatingAndKeepsNativeMetadata() {
        var raw = new CompoundTag(); raw.putInt("version", 2);
        var source = new CompoundTag(); source.put(SettingsNbt.KEY, raw);
        source.putString(PneuDrillBitSource.MARKER, PneuDrillBitSource.DIAMOND);
        source.putString("source_only", "discard");
        var nativeTag = new CompoundTag(); nativeTag.putString("native_name", "keep");
        PneuDrillBitSource.copyThermoRating(source, nativeTag);
        assertEquals("keep", nativeTag.getString("native_name"));
        assertFalse(nativeTag.contains(PneuDrillBitSource.MARKER));
        assertFalse(nativeTag.contains("source_only"));
        assertEquals(raw, nativeTag.get(SettingsNbt.KEY));
        assertNotSame(raw, nativeTag.get(SettingsNbt.KEY));
    }
}
