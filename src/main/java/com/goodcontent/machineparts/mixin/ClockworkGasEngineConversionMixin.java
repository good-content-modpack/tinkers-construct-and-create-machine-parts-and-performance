package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.clockwork.ClockworkSettingsStore;
import com.goodcontent.machineparts.integration.clockwork.GasEngineRating;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.clockwork.content.logistics.gas.engine.GasEngineLogic;

/** Scale native engine effectiveness AND its Kelvin heat draw together; retain attached-engine cap. */
@Mixin(targets = "org.valkyrienskies.clockwork.content.logistics.gas.engine.GasEngineBlockEntity", remap = false)
public abstract class ClockworkGasEngineConversionMixin {
    @Shadow public abstract float getTotalEfficiency();
    @Shadow public abstract int getAttachedEngines();

    @Inject(method = "getEngineEfficiency", at = @At("RETURN"), cancellable = true)
    private void manufacturing$efficiency(CallbackInfoReturnable<Float> callback) {
        float before = callback.getReturnValueF();
        float after = GasEngineRating.efficiency(before, ClockworkSettingsStore.rate(this, "gas_transfer"));
        if (after != before && Float.isFinite(after)) callback.setReturnValue(after);
    }
    @Inject(method = "getHeatLoss", at = @At("RETURN"), cancellable = true)
    private void manufacturing$heatConsumption(CallbackInfoReturnable<Double> callback) {
        double rating = ClockworkSettingsStore.rate(this, "gas_transfer");
        if (rating == 1) return;
        // Same native cap and stress rounding as getEngineEfficiency, before our own adjustment.
        var logic = GasEngineLogic.INSTANCE;
        float raw = logic.efficiencyPerAttachedEngine(getTotalEfficiency(), getAttachedEngines());
        raw = logic.roundEfficiencyForWholeStress(raw, BlockStressValues.getCapacity(AllBlocks.STEAM_ENGINE.get()));
        double scale = GasEngineRating.heatFactor(raw, rating);
        if (scale != 1) callback.setReturnValue(callback.getReturnValueD() * scale);
    }
}
