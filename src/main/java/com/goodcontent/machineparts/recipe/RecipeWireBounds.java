package com.goodcontent.machineparts.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.nio.charset.StandardCharsets;

/** Keep JSON/programmatic construction within the limits of the 1.20.1 recipe packet. */
public final class RecipeWireBounds {
    public static final int FUNCTION = 192;
    public static final int ROLE = 48;

    private RecipeWireBounds() {}

    public static int exactInt(JsonObject object, String field) {
        var value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new JsonParseException(field + " must be an integer JSON number");
        try { return value.getAsBigDecimal().intValueExact(); }
        catch (ArithmeticException | NumberFormatException invalid) {
            throw new JsonParseException(field + " must be an exact 32-bit integer", invalid);
        }
    }

    public static String function(String value) {
        utf(value, FUNCTION, "recipe function");
        if (!value.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) throw new IllegalArgumentException("Invalid recipe function identifier");
        return value;
    }

    public static boolean role(String value) {
        return value != null && value.matches("[a-z][a-z0-9_]{0,"+(ROLE-1)+"}");
    }

    public static String utf(String value, int limit, String field) {
        // FriendlyByteBuf checks both Java String.length and its encoded length (3x the limit).
        if (value == null || value.length() > limit || !StandardCharsets.UTF_8.newEncoder().canEncode(value)
            || value.getBytes(StandardCharsets.UTF_8).length > 3L * limit)
            throw new IllegalArgumentException(field + " exceeds its UTF-8 wire contract (" + limit + " UTF-16 units)");
        return value;
    }
}
