package com.goodcontent.machineparts.persistence;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoundedNbtTest {
    @Test void rejectsOversizedRecordsBeforeRecursivelyCopyingThem() {
        var deep = new CompoundTag();
        var cursor = deep;
        for (int i = 0; i < 10_000; i++) {
            var next = new CompoundTag();
            cursor.put("nested", next);
            cursor = next;
        }
        var wide = new CompoundTag();
        for (int i = 0; i < 256; i++) wide.putInt("field" + i, i);
        assertNull(BoundedNbt.copyOrNull(deep));
        assertNull(BoundedNbt.copyOrNull(wide));
        assertNull(BoundedNbt.copyOrNull(StringTag.valueOf("x".repeat(2049))));
        assertNull(BoundedNbt.copyOrNull(null));
    }

    @Test void retainsBoundedUnknownDataInAnIndependentSnapshot() {
        var offered = new CompoundTag();
        offered.putInt("version", 900);
        var extra = new CompoundTag();
        extra.putString("opaque", "preserved");
        offered.put("extra", extra);
        var retained = assertInstanceOf(CompoundTag.class, BoundedNbt.copyOrNull(offered));
        assertEquals(offered, retained);
        extra.putString("opaque", "changed externally");
        assertEquals("preserved", retained.getCompound("extra").getString("opaque"));
        assertEquals(StringTag.valueOf("old_version"), BoundedNbt.copyOrNull(StringTag.valueOf("old_version")));
    }
}
