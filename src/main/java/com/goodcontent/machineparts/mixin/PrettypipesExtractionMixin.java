package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.prettypipes.PrettypipesRates;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import de.ellpeck.prettypipes.pipe.PipeBlockEntity;
import de.ellpeck.prettypipes.pipe.modules.extraction.ExtractionModuleItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraftforge.items.IItemHandler;

/** Keep native routing, simulated extraction, filter and oversending code intact. */
@Mixin(value = ExtractionModuleItem.class, remap = false)
public abstract class PrettypipesExtractionMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lde/ellpeck/prettypipes/pipe/PipeBlockEntity;shouldWorkNow(I)Z"))
    private boolean betterManufacturing$interval(PipeBlockEntity receiver, int nativeInterval, Operation<Boolean> original,
                                                ItemStack module, PipeBlockEntity pipe, @Share("extractionRate") LocalDoubleRef rate) {
        rate.set(PrettypipesRates.extractionRate(module));
        return original.call(receiver, PrettypipesRates.ratedExtractionInterval(nativeInterval, rate.get()));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/items/IItemHandler;extractItem(IIZ)Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private ItemStack betterManufacturing$limit(IItemHandler receiver, int slot, int nativeLimit, boolean simulate,
                                               Operation<ItemStack> original, @Share("extractionRate") LocalDoubleRef rate) {
        return original.call(receiver, slot, PrettypipesRates.ratedExtractionLimit(nativeLimit, rate.get()), simulate);
    }
}
