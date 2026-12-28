package com.goodcontent.machineparts.integration.pneumatictools;

import com.goodcontent.machineparts.recipe.RecipeWireBounds;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Pays omitted native ingredients before the corresponding part-bearing PNCR craft. */
public final class PneuNativeCostBundleRecipe extends CustomRecipe {
    private static final int MAX_WIRE_JSON = 8192;
    private record Match(ItemStack anchor, int anchorSlot) {}
    private final Ingredient anchor;
    private final List<Ingredient> costs;
    private final String marker;
    private final String wireJson;

    public PneuNativeCostBundleRecipe(ResourceLocation id, Ingredient anchor, List<Ingredient> costs, String marker) {
        super(id, CraftingBookCategory.MISC);
        if (anchor.isEmpty() || costs.isEmpty() || costs.size() > 3) throw new IllegalArgumentException("Invalid native cost bundle");
        this.anchor = anchor;
        this.costs = List.copyOf(costs);
        this.marker = PneuNativeCostBundleIngredient.requireMarker(marker);
        this.wireJson = wireJson(id, anchor.toJson(), this.costs.stream().map(Ingredient::toJson).toList(), this.marker);
    }

    static String wireJson(ResourceLocation id, JsonElement anchor, List<JsonElement> costs, String marker) {
        var json = new JsonObject();
        json.add("anchor", anchor);
        var costJson = new JsonArray();
        costs.forEach(costJson::add);
        json.add("costs", costJson);
        json.addProperty("marker", marker);
        return RecipeWireBounds.utf(json.toString(), MAX_WIRE_JSON, "native cost bundle " + id);
    }

    public Ingredient anchor() { return anchor; }
    public List<Ingredient> costs() { return costs; }
    public String marker() { return marker; }

    @Override public RecipeSerializer<?> getSerializer() {
        return com.goodcontent.machineparts.recipe.ManufacturingRecipes.PNEU_NATIVE_COST_BUNDLE.get();
    }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= costs.size() + 1; }
    @Override public boolean matches(CraftingContainer grid, Level level) { return findMatch(grid) != null; }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        Match match = findMatch(grid);
        if (match == null) return ItemStack.EMPTY;
        return PneuNativeCostBundleIngredient.mark(match.anchor(), marker);
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        var remaining = super.getRemainingItems(grid);
        var match = findMatch(grid);
        if (match != null) remaining.set(match.anchorSlot(), ItemStack.EMPTY);
        return remaining;
    }

    private Match findMatch(CraftingContainer grid) {
        List<Integer> occupied = new ArrayList<>();
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (!PneuNativeCostBundleIngredient.unmarked(stack)) return null;
            occupied.add(slot);
        }
        if (occupied.size() != costs.size() + 1) return null;
        for (int anchorSlot : occupied) {
            ItemStack stack = grid.getItem(anchorSlot);
            if (!anchor.test(stack)) continue;
            boolean[] used = new boolean[grid.getContainerSize()];
            used[anchorSlot] = true;
            if (matchesCosts(grid, 0, used)) return new Match(stack, anchorSlot);
        }
        return null;
    }

    private boolean matchesCosts(CraftingContainer grid, int index, boolean[] used) {
        if (index == costs.size()) return true;
        Ingredient cost = costs.get(index);
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (used[slot] || stack.isEmpty() || !cost.test(stack)) continue;
            used[slot] = true;
            if (matchesCosts(grid, index + 1, used)) return true;
            used[slot] = false;
        }
        return false;
    }

    public static final class Serializer implements RecipeSerializer<PneuNativeCostBundleRecipe> {
        @Override public PneuNativeCostBundleRecipe fromJson(ResourceLocation id, JsonObject json) {
            Ingredient anchor = Ingredient.fromJson(json.get("anchor"));
            var array = GsonHelper.getAsJsonArray(json, "costs");
            if (array.isEmpty() || array.size() > 3) throw new JsonParseException("Invalid cost count for " + id);
            List<Ingredient> costs = new ArrayList<>();
            for (var entry : array) costs.add(Ingredient.fromJson(entry));
            try {
                return new PneuNativeCostBundleRecipe(id, anchor, costs, GsonHelper.getAsString(json, "marker"));
            } catch (IllegalArgumentException invalid) {
                throw new JsonParseException("Invalid native cost bundle recipe " + id, invalid);
            }
        }
        @Override public PneuNativeCostBundleRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return fromJson(id, JsonParser.parseString(buffer.readUtf(MAX_WIRE_JSON)).getAsJsonObject());
        }
        @Override public void toNetwork(FriendlyByteBuf buffer, PneuNativeCostBundleRecipe recipe) {
            buffer.writeUtf(recipe.wireJson, MAX_WIRE_JSON);
        }
    }
}
