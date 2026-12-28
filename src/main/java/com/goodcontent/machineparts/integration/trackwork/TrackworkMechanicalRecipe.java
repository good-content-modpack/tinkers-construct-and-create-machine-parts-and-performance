package com.goodcontent.machineparts.integration.trackwork;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartCapture;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import java.util.Map;

/** Native Create mechanical-crafter recipe, retaining its 5x5 pattern and output count. */
public final class TrackworkMechanicalRecipe extends MechanicalCraftingRecipe {
    public static final ResourceLocation ID = new ResourceLocation("machine_parts", "trackwork_mechanical");
    public TrackworkMechanicalRecipe(MechanicalCraftingRecipe base) {
        super(base.getId(), base.getGroup(), base.getWidth(), base.getHeight(), base.getIngredients(),
            base.getResultItem(RegistryAccess.EMPTY).copy(), base.acceptsMirrored());
        var output = base.getResultItem(RegistryAccess.EMPTY);
        var id = ForgeRegistries.ITEMS.getKey(output.getItem());
        if (output.isEmpty() || !TrackworkVariant.isOutput(String.valueOf(id)))
            throw new IllegalArgumentException("Trackwork recipe " + base.getId() + " has unsupported result " + id);
    }
    @Override public RecipeSerializer<?> getSerializer() { return TrackworkMechanicalSerializer.INSTANCE; }
    @Override public boolean matches(CraftingContainer inventory, Level level) {
        return super.matches(inventory, level) && prepare(inventory) != null;
    }
    @Override public ItemStack assemble(CraftingContainer inventory, RegistryAccess registries) {
        var settings = prepare(inventory);
        if (settings == null) return ItemStack.EMPTY;
        ItemStack result = super.assemble(inventory, registries);
        if (result.isEmpty()) return result;
        try {
            SettingsNbt.write(result.getOrCreateTag(), settings);
            return result;
        } catch (IllegalArgumentException invalid) { return ItemStack.EMPTY; }
    }
    private MachineSettings prepare(CraftingContainer inventory) {
        ItemStack hub = ItemStack.EMPTY;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (candidate.getItem() instanceof ToolPartItem &&
                (String.valueOf(ForgeRegistries.ITEMS.getKey(candidate.getItem())).equals("tconstruct:tough_handle") ||
                 String.valueOf(ForgeRegistries.ITEMS.getKey(candidate.getItem())).equals("tconstruct:bow_limb"))) {
                if (!hub.isEmpty()) return null;
                hub = candidate;
            }
        }
        if (hub.isEmpty()) return null;
        String outputId = String.valueOf(ForgeRegistries.ITEMS.getKey(getResultItem(RegistryAccess.EMPTY).getItem()));
        var inputs = Map.of("hub_suspension", hub);
        try {
            var baked = NativePartCapture.bake(TrackworkSettings.FUNCTION, inputs,
                () -> TrackworkSettings.bake(outputId, TrackworkSettings.FUNCTION, inputs));
            return baked.numericInputs() == null ? null : baked;
        } catch (IllegalArgumentException | java.util.NoSuchElementException invalid) { return null; }
    }

    public static final class TrackworkMechanicalSerializer implements RecipeSerializer<TrackworkMechanicalRecipe> {
        public static final TrackworkMechanicalSerializer INSTANCE = new TrackworkMechanicalSerializer();
        private final MechanicalCraftingRecipe.Serializer nativeSerializer = new MechanicalCraftingRecipe.Serializer();
        @Override public TrackworkMechanicalRecipe fromJson(ResourceLocation id, JsonObject json) {
            try { return new TrackworkMechanicalRecipe((MechanicalCraftingRecipe) nativeSerializer.fromJson(id, json)); }
            catch (IllegalArgumentException invalid) { throw new JsonParseException(invalid.getMessage(), invalid); }
        }
        @Override public TrackworkMechanicalRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new TrackworkMechanicalRecipe((MechanicalCraftingRecipe) nativeSerializer.fromNetwork(id, buffer));
        }
        @Override public void toNetwork(FriendlyByteBuf buffer, TrackworkMechanicalRecipe recipe) {
            nativeSerializer.toNetwork(buffer, recipe);
        }
    }
}
