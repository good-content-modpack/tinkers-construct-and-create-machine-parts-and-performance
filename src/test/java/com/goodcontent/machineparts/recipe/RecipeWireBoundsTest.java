package com.goodcontent.machineparts.recipe;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeWireBoundsTest {
    @Test void functionDomainIncludesTheActualAsciiWireBoundary() {
        String function = "t:" + "f".repeat(190);
        assertEquals(function, RecipeWireBounds.function(function));
        assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.function(function + "f"));
        assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.function("t:é"));
        assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.function("t:"));
        assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.function("unqualified"));
        assertTrue(RecipeWireBounds.role("a".repeat(48)));
        assertFalse(RecipeWireBounds.role("a".repeat(49)));
    }

    @Test void utfLengthMatchesThePacketForMultibyteAndAscii() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (String wire : new String[] { "a".repeat(192), "界".repeat(192), "😀".repeat(96) }) {
                buffer.clear();
                buffer.writeUtf(RecipeWireBounds.utf(wire, 192, "test payload"), 192);
                assertEquals(wire, buffer.readUtf(192));
            }
            assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.utf("界".repeat(193), 192, "test payload"));
            assertThrows(IllegalArgumentException.class, () -> RecipeWireBounds.utf("\uD800", 192, "test payload"));
        } finally {
            buffer.release();
        }
    }
}
