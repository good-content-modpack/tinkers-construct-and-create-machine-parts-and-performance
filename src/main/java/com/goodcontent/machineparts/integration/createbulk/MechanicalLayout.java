package com.goodcontent.machineparts.integration.createbulk;

import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import java.util.function.Function;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** Bind part slots to the same shifted/mirrored layout that admitted the native costs. */
final class MechanicalLayout {
    record Match(int x, int y, boolean mirrored, int width) {
        int column(int recipeColumn) { return mirrored ? width - 1 - recipeColumn : recipeColumn; }
        ItemStack part(CraftingContainer grid, int slot) {
            return grid.getItem(x + column(slot % width) + (y + slot / width) * grid.getWidth());
        }
    }
    private MechanicalLayout() {}

    static ItemStack assemble(MechanicalCraftingRecipe recipe, CraftingContainer grid, Function<Match, ItemStack> attempt) {
        for (int y = 0; y <= grid.getHeight() - recipe.getHeight(); y++) for (int x = 0; x <= grid.getWidth() - recipe.getWidth(); x++) {
            for (boolean mirror : new boolean[]{false, true}) {
                if (mirror && !recipe.acceptsMirrored()) continue;
                var match = new Match(x, y, mirror, recipe.getWidth());
                if (!matches(recipe, grid, match)) continue;
                var result = attempt.apply(match);
                if (!result.isEmpty()) return result;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean matches(MechanicalCraftingRecipe recipe, CraftingContainer grid, Match candidate) {
        for (int y = 0; y < grid.getHeight(); y++) for (int x = 0; x < grid.getWidth(); x++) {
            int px = x - candidate.x(), py = y - candidate.y();
            var ingredient = px < 0 || py < 0 || px >= candidate.width() || py >= recipe.getHeight() ? Ingredient.EMPTY
                : recipe.getIngredients().get(candidate.column(px) + py * candidate.width());
            if (!ingredient.test(grid.getItem(x + y * grid.getWidth()))) return false;
        }
        return true;
    }
}
