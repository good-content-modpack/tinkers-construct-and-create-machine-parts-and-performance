package com.goodcontent.machineparts.integration.pneumatictools;

import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import java.util.List;
import net.minecraft.core.RegistryAccess;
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

class PneuNativeCostOwnershipTest {
    private static final String ROUTE = "pneumaticcraft:jackhammer";
    @BeforeAll static void bootstrap() { RecipeUnitBootstrap.items(); }

    @Test void advertisedExamplesTrackTheCurrentAnchorAndCannotAdmitConfiguredItems() {
        class ReloadableAnchor extends Ingredient {
            private ItemStack stack = new ItemStack(Items.STONE);
            ReloadableAnchor() { super(java.util.stream.Stream.of(new ItemValue(new ItemStack(Items.STONE)))); }
            @Override public ItemStack[] getItems() { return new ItemStack[]{stack}; }
            @Override public boolean test(ItemStack item) { return item.is(stack.getItem()); }
        }
        var input = new ReloadableAnchor();
        var ingredient = new PneuNativeCostBundleIngredient(input, ROUTE);
        var before = ingredient.getItems()[0];
        assertTrue(ingredient.test(before));
        assertFalse(input.stack.hasTag());
        input.stack = new ItemStack(Items.COBBLESTONE);
        var after = ingredient.getItems()[0];
        assertTrue(ingredient.test(after));
        assertTrue(after.is(Items.COBBLESTONE));
        assertFalse(ingredient.test(before));
        after.getOrCreateTag().putInt(SettingsNbt.KEY, 1);
        assertFalse(ingredient.test(after));
    }

    @Test void fullAnchorKeepsOnlyOneContainerWhileTheSeparateCostReturnsItsOwnRemainder() {
        var recipe = new PneuNativeCostBundleRecipe(ResourceLocation.parse("test:cost"), Ingredient.of(Items.WATER_BUCKET),
            List.of(Ingredient.of(Items.LAVA_BUCKET)), ROUTE);
        var grid = new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 2, 1);
        grid.setItem(0, new ItemStack(Items.WATER_BUCKET));
        grid.setItem(1, new ItemStack(Items.LAVA_BUCKET));
        var output = recipe.assemble(grid, RegistryAccess.EMPTY);
        assertTrue(output.is(Items.WATER_BUCKET));
        assertEquals(ROUTE, output.getOrCreateTag().getString(PneuNativeCostBundleIngredient.KEY));
        var remaining = recipe.getRemainingItems(grid);
        assertTrue(remaining.get(0).isEmpty());
        assertTrue(remaining.get(1).is(Items.BUCKET));
        assertFalse(grid.getItem(0).hasTag());
    }
}
