package com.goodcontent.machineparts.integration.emi;

import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MeshFillPlanTest {
    @Test void unsupportedRatedBitDoesNotCompareAsCleanFinishingBlank() {
        var bad = new net.minecraft.nbt.CompoundTag();
        var settings = new net.minecraft.nbt.CompoundTag();
        settings.putInt("version", 1234);
        bad.put(com.goodcontent.machineparts.persistence.SettingsNbt.KEY, settings);
        String output = "pneumaticcraft:drill_bit_iron";
        assertNull(ManufacturingEmiPlugin.comparisonData(null, output, true));
        assertNotNull(ManufacturingEmiPlugin.comparisonData(bad, output, true));
        assertNull(ManufacturingEmiPlugin.comparisonData(bad, output, false));
    }

    @Test void requestsTwoCraftsWithoutBlendingMaterialInsideAnyTarget() {
        RecipeUnitBootstrap.items();
        var iron = new ItemStack(Items.CARROT, 4);
        iron.getOrCreateTag().putString("material", "iron");
        var wood = new ItemStack(Items.CARROT, 4);
        wood.getOrCreateTag().putString("material", "wood");
        var stock = List.of(new ItemStack(Items.STICK, 8), new ItemStack(Items.STRING, 2), iron, wood);
        MeshFillPlan.Capacity grid = (i, item) -> item.is(i < 4 ? Items.STICK : i == 4 ? Items.STRING : Items.CARROT) ? 64 : 0;
        var plan = MeshFillPlan.plan(stock, 2, 9, grid);
        assertNotNull(plan);
        assertEquals(9, plan.size());
        assertTrue(plan.stream().allMatch(s -> s.getCount() == 2));
        assertEquals(2, plan.subList(5, 9).stream().filter(s -> s.getTag().getString("material").equals("wood")).count());
        assertEquals(4, iron.getCount());
        assertEquals(4, wood.getCount());
        var one = MeshFillPlan.plan(stock, 2, 9, (i, item) -> i == 4 ? Math.min(grid.limit(i, item), 1) : grid.limit(i, item));
        assertNotNull(one);
        assertTrue(one.stream().allMatch(s -> s.getCount() == 1));
    }
}
