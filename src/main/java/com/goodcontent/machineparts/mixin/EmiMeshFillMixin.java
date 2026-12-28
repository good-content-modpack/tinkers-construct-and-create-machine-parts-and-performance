package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.recipe.PartVariantRecipe;
import com.goodcontent.machineparts.integration.emi.MeshFillPlan;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.registry.EmiRecipeFiller;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** EMI can count four handles but select the same two-handle material stack four times. */
@Mixin(value = EmiRecipeFiller.class, remap = false)
abstract class EmiMeshFillMixin {
    @Inject(method = "getStacks", at = @At("RETURN"), cancellable = true)
    private static <T extends AbstractContainerMenu> void manufacturing$fillMesh(
            StandardRecipeHandler<T> handler, EmiRecipe page, AbstractContainerScreen<T> screen, int amount,
            CallbackInfoReturnable<List<ItemStack>> result) {
        if (result.getReturnValue() != null || amount < 1 || handler == null
                || !(page.getBackingRecipe() instanceof PartVariantRecipe mesh)
                || !mesh.function().equals("machine_parts:sifter/frame")
                || mesh.getWidth() != 3 || mesh.getHeight() != 3) return;
        var menu = screen.getMenu();
        var targets = handler.getCraftingSlots(page, menu);
        var player = Minecraft.getInstance().player;
        if (player == null || targets.size() < 9) return;

        var stock = handler.getInputSources(menu).stream().distinct().filter(slot -> slot.hasItem()
                && slot.mayPickup(player)).map(slot -> slot.getItem()).toList();
        var desired = MeshFillPlan.plan(stock, amount, mesh.getIngredients().size(), (index, source) -> {
            var target = targets.get(index);
            var ingredient = mesh.getIngredients().get(index);
            return target != null && !ingredient.isEmpty() && ingredient.test(source) && target.mayPlace(source)
                ? Math.min(source.getMaxStackSize(), target.getMaxStackSize(source)) : 0;
        });
        if (desired != null) result.setReturnValue(desired);
    }
}
