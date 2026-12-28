package com.goodcontent.machineparts.integration.prettypipes;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInventory;
import com.goodcontent.machineparts.recipe.PartSettings;
import com.goodcontent.machineparts.recipe.PrettyPipesSettings;
import com.goodcontent.machineparts.recipe.RecipeWireBounds;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Map;

/** Full native module grid plus one physically consumed handle in the mechanical crafter. */
public final class PrettyPipesMechanicalRecipe extends MechanicalCraftingRecipe {
    private final String function;
    private final int handleSlot;
    private final int predecessorSlot;

    public PrettyPipesMechanicalRecipe(MechanicalCraftingRecipe base, String function, int handleSlot, int predecessorSlot) {
        super(base.getId(), base.getGroup(), base.getWidth(), base.getHeight(), base.getIngredients(),
            base.getResultItem(RegistryAccess.EMPTY).copy(), base.acceptsMirrored());
        if (getWidth() != 3 || getHeight() != 4 || acceptsMirrored() || handleSlot != 9
            || predecessorSlot != -1 && predecessorSlot != 4
            || getIngredients().get(handleSlot).isEmpty()
            || predecessorSlot == 4 && getIngredients().get(predecessorSlot).isEmpty())
            throw new IllegalArgumentException("Invalid Pretty Pipes mechanical recipe " + base.getId());
        var resultId = ForgeRegistries.ITEMS.getKey(base.getResultItem(RegistryAccess.EMPTY).getItem());
        if (!validOutput(String.valueOf(resultId), function, predecessorSlot))
            throw new IllegalArgumentException("Invalid Pretty Pipes output/function/predecessor for " + base.getId() + ": " + resultId);
        this.function = function;
        this.handleSlot = handleSlot;
        this.predecessorSlot = predecessorSlot;
    }

    static boolean validOutput(String output, String function, int predecessorSlot) {
        return switch (output) {
            case "prettypipes:pressurizer" -> predecessorSlot == -1 && "machine_parts:prettypipes/pressurizer".equals(function);
            case "prettypipes:medium_speed_module", "prettypipes:high_speed_module" ->
                predecessorSlot == 4 && "machine_parts:prettypipes/speed".equals(function);
            case "prettypipes:high_extraction_module" -> predecessorSlot == 4 && "machine_parts:prettypipes/extraction".equals(function);
            default -> false;
        };
    }

    @Override public RecipeSerializer<?> getSerializer() {
        return com.goodcontent.machineparts.recipe.ManufacturingRecipes.PRETTY_PIPES_MECHANICAL.get();
    }
    private record Prepared(MachineSettings settings, ItemStack predecessor) {}

    @Override public boolean matches(CraftingContainer grid, Level level) {
        // The pinned Create recipe only admits a mechanical grid; our 3x4 pattern cannot mirror.
        return grid instanceof MechanicalCraftingInventory && prepare(grid) != null;
    }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        var prepared = prepare(grid);
        if (prepared == null) return ItemStack.EMPTY;
        var output = super.assemble(grid, access);
        if (prepared.predecessor().hasTag()) output.setTag(prepared.predecessor().getTag().copy());
        try {
            SettingsNbt.write(output.getOrCreateTag(), prepared.settings());
            return output;
        } catch (IllegalArgumentException invalid) { return ItemStack.EMPTY; }
    }

    private Prepared prepare(CraftingContainer grid) {
        for (int x = 0; x <= grid.getWidth() - getWidth(); x++) for (int y = 0; y <= grid.getHeight() - getHeight(); y++) {
            if (!matchesAt(grid, x, y)) continue;
            ItemStack handle = grid.getItem(x + (y + handleSlot / getWidth()) * grid.getWidth() + handleSlot % getWidth());
            ItemStack predecessor = predecessorSlot < 0 ? ItemStack.EMPTY
                : grid.getItem(x + (y + predecessorSlot / getWidth()) * grid.getWidth() + predecessorSlot % getWidth());
            ItemStack output = getResultItem(RegistryAccess.EMPTY);
            var outputId = ForgeRegistries.ITEMS.getKey(output.getItem());
            var predecessorId = ForgeRegistries.ITEMS.getKey(predecessor.getItem());
            if (outputId == null || output.isEmpty()) return null;
            boolean pressurizer = outputId.toString().equals("prettypipes:pressurizer");
            if (pressurizer != (predecessorSlot == -1)
                || pressurizer != function.equals("machine_parts:prettypipes/pressurizer")) return null;
            if (!pressurizer) {
                String expected = PrettyPipesSettings.predecessor(outputId.toString());
                if (predecessorId == null || !predecessorId.toString().equals(expected)) return null;
            }
            try {
                var baked = PartSettings.bake(outputId.toString(), function, Map.of(pressurizer ? "working_assembly" : "actuator", handle));
                return baked.numericInputs() == null ? null : new Prepared(baked, predecessor);
            } catch (IllegalArgumentException unsupported) { return null; }
        }
        return null;
    }
    private boolean matchesAt(CraftingContainer grid, int sx, int sy) {
        for (int y = 0; y < grid.getHeight(); y++) for (int x = 0; x < grid.getWidth(); x++) {
            int px = x - sx, py = y - sy;
            Ingredient expected = px < 0 || py < 0 || px >= getWidth() || py >= getHeight() ? Ingredient.EMPTY
                : getIngredients().get(px + py * getWidth());
            if (!expected.test(grid.getItem(x + y * grid.getWidth()))) return false;
        }
        return true;
    }
    public static final class Serializer implements RecipeSerializer<PrettyPipesMechanicalRecipe> {
        private final MechanicalCraftingRecipe.Serializer nativeSerializer = new MechanicalCraftingRecipe.Serializer();
        @Override public PrettyPipesMechanicalRecipe fromJson(ResourceLocation id, JsonObject json) {
            var base = (MechanicalCraftingRecipe) nativeSerializer.fromJson(id, json);
            try { return new PrettyPipesMechanicalRecipe(base, GsonHelper.getAsString(json, "function"),
                RecipeWireBounds.exactInt(json, "handle_slot"), json.has("predecessor_slot") ? RecipeWireBounds.exactInt(json, "predecessor_slot") : -1); }
            catch (IllegalArgumentException invalid) { throw new JsonParseException("Invalid Pretty Pipes recipe " + id, invalid); }
        }
        @Override public PrettyPipesMechanicalRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            var base = (MechanicalCraftingRecipe) nativeSerializer.fromNetwork(id, buf);
            return new PrettyPipesMechanicalRecipe(base, buf.readUtf(192), buf.readVarInt(), buf.readVarInt());
        }
        @Override public void toNetwork(FriendlyByteBuf buf, PrettyPipesMechanicalRecipe recipe) {
            nativeSerializer.toNetwork(buf, recipe);
            buf.writeUtf(recipe.function, 192);
            buf.writeVarInt(recipe.handleSlot);
            buf.writeVarInt(recipe.predecessorSlot);
        }
    }
}
