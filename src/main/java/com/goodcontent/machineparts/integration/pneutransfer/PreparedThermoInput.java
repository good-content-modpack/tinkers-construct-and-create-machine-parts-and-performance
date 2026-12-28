package com.goodcontent.machineparts.integration.pneutransfer;

import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.stream.Stream;
import net.minecraft.world.item.Items;

/** Only the plate-paid, same-item lapis preparation may drive the matrix thermo route. */
public final class PreparedThermoInput {
    private PreparedThermoInput() {}

    public static boolean isUpgradeMatrixLapis(ItemStack stack) {
        if (!stack.is(Items.LAPIS_LAZULI) || !stack.hasTag()) return false;
        var marker = stack.getTag().getCompound("machine_parts");
        return marker.contains("upgrade_matrix_lapis", Tag.TAG_INT) && marker.getInt("upgrade_matrix_lapis") == 1;
    }

    public static boolean hasActiveRecipe(ItemStack stack, Stream<Ingredient> inputs) {
        return isUpgradeMatrixLapis(stack) && inputs.anyMatch(input -> input.test(stack));
    }
}
