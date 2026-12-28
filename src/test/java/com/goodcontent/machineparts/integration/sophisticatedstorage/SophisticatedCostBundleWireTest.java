package com.goodcontent.machineparts.integration.sophisticatedstorage;

import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SophisticatedCostBundleWireTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:bundle");
    private static final String MARKER = "sophisticatedstorage:upgrade_base";

    @Test void alternativeAnchorsRoundTripOnBothCodecs() {
        RecipeUnitBootstrap.items();
        var json = JsonParser.parseString("""
            {"anchor":[{"item":"minecraft:iron_ingot"},{"item":"minecraft:copper_ingot"}],
             "costs":[{"item":"minecraft:stick"}],"marker":"sophisticatedstorage:upgrade_base"}
            """).getAsJsonObject();
        var ingredient = SophisticatedCostBundleIngredient.SERIALIZER.parse(json);
        var packet = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SophisticatedCostBundleIngredient.SERIALIZER.write(packet, ingredient);
            var copy = SophisticatedCostBundleIngredient.SERIALIZER.parse(packet);
            for (var item : new net.minecraft.world.item.Item[]{Items.IRON_INGOT, Items.COPPER_INGOT}) {
                var tagged = new ItemStack(item);
                tagged.getOrCreateTag().putString(SophisticatedCostBundleIngredient.KEY, MARKER);
                assertTrue(copy.test(tagged));
            }
            var serializer = new SophisticatedCostBundleRecipe.Serializer();
            serializer.toNetwork(packet, serializer.fromJson(ID, json));
            var roundtrip = serializer.fromNetwork(ID, packet);
            assertEquals(0, packet.readableBytes());
            serializer.toNetwork(packet, roundtrip);
            assertEquals(json, JsonParser.parseString(packet.readUtf(8192)));
        } finally { packet.release(); }
    }

    @Test void wireBoundsRejectLargeAnchorsAndCostsBeforeSync() {
        RecipeUnitBootstrap.items();
        var nominal = JsonParser.parseString("{\"item\":\"minecraft:iron_ingot\"}");
        var oversized = new JsonArray();
        for (int i = 0; i < 400; i++) oversized.add(nominal);
        var recipe = new JsonObject();
        recipe.add("anchor", oversized);
        recipe.addProperty("marker", MARKER);
        assertThrows(JsonParseException.class, () -> SophisticatedCostBundleIngredient.SERIALIZER.parse(recipe));
        var costs = new JsonArray();
        costs.add(oversized);
        recipe.add("anchor", nominal);
        recipe.add("costs", costs);
        assertThrows(JsonParseException.class, () -> new SophisticatedCostBundleRecipe.Serializer().fromJson(ID, recipe));
    }
}
