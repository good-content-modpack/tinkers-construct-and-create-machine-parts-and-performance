package com.goodcontent.machineparts.recipe;

import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PartVariantSerializerTest {
    @Test void malformedPartIsReportedAsARecipeParseError() {
        var serializer = new PartVariantSerializer();
        var json = JsonParser.parseString("{\"parts\":[\"not an object\"],\"function\":\"machine_parts:create/pressing\"}").getAsJsonObject();
        assertThrows(JsonSyntaxException.class, () -> serializer.fromJson(new ResourceLocation("test", "bad_variant"), json));
    }
}
