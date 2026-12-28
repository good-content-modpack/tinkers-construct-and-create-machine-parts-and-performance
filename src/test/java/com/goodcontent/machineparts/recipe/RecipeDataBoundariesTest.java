package com.goodcontent.machineparts.recipe;

import com.goodcontent.machineparts.api.ComponentProvenance;
import com.goodcontent.machineparts.api.MachineBuild;
import com.goodcontent.machineparts.api.TransferPlan;
import com.goodcontent.machineparts.persistence.BuildNbt;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeDataBoundariesTest {
    private static final ResourceLocation RECIPE = ResourceLocation.parse("test:recipe");
    private static final String SOURCE = "test:built_furnace", FUNCTION = "test:transfer", QUALIFICATION = "test:recorded";

    @BeforeAll static void bootstrapVanillaItems() { RecipeUnitBootstrap.items(); }

    @Test void indexReadersRejectFractionsOverflowAndNumericStrings() {
        for (String value : List.of("0.9", "-0.5", "4294967297", "\"1\"")) {
            var shaped = JsonParser.parseString("{\"transfers\":[{\"role\":\"plate\",\"slot\":"+value+"}]}").getAsJsonObject();
            var shapeless = JsonParser.parseString("{\"transfers\":[{\"role\":\"plate\",\"ingredient\":"+value+"}]}").getAsJsonObject();
            var variant = JsonParser.parseString("{\"parts\":[{\"role\":\"plate\",\"slot\":"+value+"}]}").getAsJsonObject();
            var access = JsonParser.parseString("{\"qualification_transfers\":[{\"qualification\":\"test:q\",\"slot\":"+value+"}]}").getAsJsonObject();
            assertThrows(JsonParseException.class, () -> new ManufacturingRecipes.Serializer().fromJson(RECIPE, shaped));
            assertThrows(JsonParseException.class, () -> new ManufacturingRecipes.ShapelessSerializer().fromJson(RECIPE, shapeless));
            assertThrows(JsonParseException.class, () -> new PartVariantSerializer().fromJson(RECIPE, variant));
            assertThrows(JsonParseException.class, () -> RecipeQualifications.movesFromJson(access));
        }
        assertEquals(2, RecipeWireBounds.exactInt(JsonParser.parseString("{\"slot\":2.0}").getAsJsonObject(), "slot"));
    }

    @Test void fixedImpossibleResultsAndQualificationSourcesFailWhenLoaded() {
        var nativePart = new MaterialShapedRecipe.Transfer("head", 0);
        var subassembly = new MaterialShapedRecipe.Transfer("head", 0, "head", SOURCE);
        var move = new TransferPlan.QualificationMove(0, QUALIFICATION);
        assertThrows(IllegalArgumentException.class, () -> new MaterialShapedRecipe(shaped(1), FUNCTION,
            List.of(nativePart), Set.of(), List.of(move)));
        assertThrows(IllegalArgumentException.class, () -> new MaterialShapedRecipe(shaped(2), FUNCTION,
            List.of(subassembly), Set.of(), List.of(move)));
        assertDoesNotThrow(() -> new MaterialShapedRecipe(shaped(2), FUNCTION, List.of(nativePart), Set.of(QUALIFICATION)));
        for (var result : List.of(ItemStack.EMPTY, new ItemStack(Items.STONE, 65))) {
            var base = new ShapelessRecipe(RECIPE, "", CraftingBookCategory.MISC, result,
                NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.FURNACE)));
            assertThrows(IllegalArgumentException.class, () -> new MaterialShapelessRecipe(base, FUNCTION,
                List.of(new MaterialShapelessRecipe.Binding("head", 0)), Set.of()));
        }
    }

    @Test void symmetricIngredientsRetryWithMirroredProvenanceAfterNormalLayoutFails() {
        var recipe = new MaterialShapedRecipe(shaped(1), FUNCTION,
            List.of(new MaterialShapedRecipe.Transfer("head", 0, "head", SOURCE)));
        var grid = grid();
        var stored = new ItemStack(Items.FURNACE);
        var part = new ComponentProvenance("tconstruct:pick_head", "tconstruct:iron", "tconstruct:head", 180, true, Map.of());
        BuildNbt.write(stored.getOrCreateTag(), new MachineBuild(MachineBuild.VERSION, "minecraft:furnace", SOURCE, Map.of("head", part)));
        grid.setItem(4, new ItemStack(Items.FURNACE));
        grid.setItem(5, stored);
        var result = recipe.assemble(grid, RegistryAccess.EMPTY);
        assertFalse(result.isEmpty());
        var build = BuildNbt.read(result.getTag(), "minecraft:stone", FUNCTION);
        assertTrue(build.valid());
        assertEquals(part, build.build().components().get("head"));
        assertTrue(grid.getItem(5).getTag().contains(BuildNbt.KEY));
    }

    @Test void predecessorCopiesNativeTagsAndRejectsAmbiguousOrAlreadyRatedInputs() {
        var grid = grid();
        var blank = new ItemStack(Items.STONE);
        blank.setHoverName(net.minecraft.network.chat.Component.literal("working blank"));
        var output = new ItemStack(Items.STONE);
        grid.setItem(0, blank);
        assertTrue(PartVariantRecipe.copyUniquePredecessor(grid, output, "minecraft:stone", true));
        assertEquals(blank.getTag(), output.getTag());
        assertNotSame(blank.getTag(), output.getTag());
        grid.setItem(4, new ItemStack(Items.STONE));
        assertFalse(PartVariantRecipe.copyUniquePredecessor(grid, output, "minecraft:stone", false));
        grid.setItem(4, ItemStack.EMPTY);
        blank.getOrCreateTag().putInt(com.goodcontent.machineparts.persistence.SettingsNbt.KEY, 9);
        assertFalse(PartVariantRecipe.copyUniquePredecessor(grid, output, "minecraft:stone", true));
        assertFalse(output.getOrCreateTag().contains(com.goodcontent.machineparts.persistence.SettingsNbt.KEY));
        assertEquals("prettypipes:low_speed_module", PrettyPipesSettings.predecessor("prettypipes:medium_speed_module"));
    }

    @Test void chestBoatSerializerRequiresARealChestVessel() {
        var serializer = new ChestBoatRecipe.Serializer();
        String body = """
            {"ingredients":[{"item":"minecraft:oak_boat"},{"item":"minecraft:chest"},
                            {"item":"minecraft:string"},{"item":"minecraft:string"}],"result":{"item":"%s"}}
            """;
        assertThrows(JsonParseException.class, () -> serializer.fromJson(RECIPE, JsonParser.parseString(body.formatted("minecraft:oak_boat")).getAsJsonObject()));
        assertDoesNotThrow(() -> serializer.fromJson(RECIPE, JsonParser.parseString(body.formatted("minecraft:oak_chest_boat")).getAsJsonObject()));
        assertEquals("minecraft:bamboo_raft", com.goodcontent.machineparts.integration.boat.BoatSettings.hullForChestOutput("minecraft:bamboo_chest_raft"));
    }

    private static TransientCraftingContainer grid() {
        return new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 3, 3);
    }

    private static ShapedRecipe shaped(int count) {
        var furnace = Ingredient.of(Items.FURNACE);
        return new ShapedRecipe(RECIPE, "", CraftingBookCategory.MISC, 2, 1,
            NonNullList.of(Ingredient.EMPTY, furnace, furnace), new ItemStack(Items.STONE, count), true);
    }
}
