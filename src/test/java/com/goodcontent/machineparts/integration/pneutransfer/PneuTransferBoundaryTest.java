package com.goodcontent.machineparts.integration.pneutransfer;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PneuTransferBoundaryTest {
    private static final String TANK = "pneumaticcraft:small_tank";
    @BeforeAll static void bootstrap() { RecipeUnitBootstrap.items(); }

    @Test void nativeEmptyWrapperIsNotSilentlyRemovedUnlessSettingsMadeItEmpty() {
        var stack = new ItemStack(Items.STONE);
        stack.setTag(new CompoundTag());
        assertNotNull(PneuTransferEmptyTankIngredient.withoutOwnedSettings(stack, TANK).getTag());
        var wrapper = stack.getOrCreateTagElement("BlockEntityTag");
        assertNotNull(PneuTransferEmptyTankIngredient.withoutOwnedSettings(stack, TANK).getTagElement("BlockEntityTag"));
        var numeric = new NumericInputs(PneuTransferSettings.FUNCTION,
            Map.of("wetted_fitting", Map.of(Measure.HEAD_MINING_SPEED, new NumericInputs.Stat(6, 6))), Map.of());
        SettingsNbt.write(wrapper, new MachineSettings(TANK, Map.of("transfer_rate", 1.0),
            Map.of("wetted_fitting", "tconstruct:iron"), null, numeric));
        assertNull(PneuTransferEmptyTankIngredient.withoutOwnedSettings(stack, TANK).getTag());
        assertTrue(wrapper.contains(SettingsNbt.KEY));
    }

    @Test void integerTankBudgetCannotCrossThePhysicalEnvelope() {
        assertEquals(19, PneuTransferSettings.scaleAmount(25, .75));
        assertEquals(37, PneuTransferSettings.scaleAmount(25, 1.5));
        assertEquals(25, PneuTransferSettings.scaleAmount(25, 1));
        assertEquals(0, PneuTransferSettings.scaleAmount(0, 1));
    }

    @Test void preparedMarkerNeedsExactTypeAndAnActiveThermoIngredient() {
        var lapis = new ItemStack(Items.LAPIS_LAZULI);
        var marker = lapis.getOrCreateTagElement("machine_parts");
        marker.putDouble("upgrade_matrix_lapis", 1.5);
        assertFalse(PreparedThermoInput.isUpgradeMatrixLapis(lapis));
        marker.putInt("upgrade_matrix_lapis", 1);
        assertTrue(PreparedThermoInput.isUpgradeMatrixLapis(lapis));
        assertTrue(PreparedThermoInput.hasActiveRecipe(lapis, Stream.of(Ingredient.of(Items.LAPIS_LAZULI))));
        assertFalse(PreparedThermoInput.hasActiveRecipe(lapis, Stream.of(Ingredient.of(Items.DIAMOND))));
        assertFalse(PreparedThermoInput.hasActiveRecipe(lapis, Stream.empty()));
    }
}
