package com.goodcontent.machineparts.integration.createbulk;

import com.goodcontent.machineparts.integration.trackwork.TrackworkMechanicalRecipe;
import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MechanicalLayoutTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:layout");
    @BeforeAll static void bootstrap() { RecipeUnitBootstrap.items(); }

    @Test void mirroredShiftUsesTheSamePhysicalInputsAsTheIngredientMatch() {
        var grid = new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 5, 2);
        var plate = new ItemStack(Items.GOLD_INGOT).setHoverName(Component.literal("plate material"));
        var hammer = new ItemStack(Items.IRON_INGOT).setHoverName(Component.literal("hammer material"));
        grid.setItem(6, plate);
        grid.setItem(7, new ItemStack(Items.STICK));
        grid.setItem(8, hammer);
        var costs = NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.IRON_INGOT), Ingredient.of(Items.STICK), Ingredient.of(Items.GOLD_INGOT));
        var mirrored = new MechanicalCraftingRecipe(ID, "", 3, 1, costs, new ItemStack(Items.STONE), true);
        var found = MechanicalLayout.assemble(mirrored, grid, match -> {
            assertTrue(match.mirrored()); assertEquals(1, match.x()); assertEquals(1, match.y());
            assertSame(hammer, match.part(grid, 0)); assertSame(plate, match.part(grid, 2));
            return match.part(grid, 0).copy();
        });
        assertEquals(hammer.getHoverName(), found.getHoverName());
        var fixed = new MechanicalCraftingRecipe(ID, "", 3, 1, costs, new ItemStack(Items.STONE), false);
        assertTrue(MechanicalLayout.assemble(fixed, grid, match -> fail("not a permitted reflection")).isEmpty());
    }

    @Test void wrongWheelResultsAndTrackworkOutputsFailBeforeAssembly() {
        assertThrows(IllegalArgumentException.class, () -> BulkWheelRecipe.validateResult(ID, "create:crushing_wheel", 1));
        assertThrows(IllegalArgumentException.class, () -> BulkWheelRecipe.validateResult(ID, "minecraft:stone", 2));
        assertDoesNotThrow(() -> BulkWheelRecipe.validateResult(ID, "create:crushing_wheel", 2));
        var recipe = JsonParser.parseString("""
            {"pattern":["S"],"key":{"S":{"item":"minecraft:stick"}},"result":{"item":"minecraft:stone"}}
            """).getAsJsonObject();
        var invalid = assertThrows(JsonParseException.class, () -> TrackworkMechanicalRecipe.TrackworkMechanicalSerializer.INSTANCE.fromJson(ID, recipe));
        assertTrue(invalid.getMessage().contains("test:layout"));
        assertTrue(invalid.getMessage().contains("minecraft:stone"));
    }
}
