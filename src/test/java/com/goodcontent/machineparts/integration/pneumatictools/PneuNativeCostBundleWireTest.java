package com.goodcontent.machineparts.integration.pneumatictools;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PneuNativeCostBundleWireTest {
    @Test void oversizedIngredientAlternativesCannotBecomeAnUnsyncableRecipe() {
        var id = new ResourceLocation("machine_parts", "test_bundle");
        var entry = JsonParser.parseString("{\"item\":\"minecraft:iron_ingot\"}");
        var alternatives = new JsonArray();
        for (int i=0; i<300; i++) alternatives.add(entry);
        var failure = assertThrows(IllegalArgumentException.class, () ->
            PneuNativeCostBundleRecipe.wireJson(id, entry, List.of(alternatives), "marker"));
        assertTrue(failure.getMessage().contains(id.toString()));

        var packet = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var payload = PneuNativeCostBundleRecipe.wireJson(id, entry, List.of(entry), "marker");
            packet.writeUtf(payload, 8192);
            var decoded = JsonParser.parseString(packet.readUtf(8192)).getAsJsonObject();
            assertEquals(entry, decoded.get("anchor"));
            assertEquals(entry, decoded.getAsJsonArray("costs").get(0));
        } finally {
            packet.release();
        }
    }
}
