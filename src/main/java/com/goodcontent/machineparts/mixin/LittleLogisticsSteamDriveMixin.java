package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.littlelogistics.LittleLogisticsRuntime;
import com.goodcontent.machineparts.integration.littlelogistics.SteamBurnLedger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adjust only native running burn-time debit; native item fuel values and fuel inventory stay authoritative. */
@Mixin(targets = {
    "dev.murad.shipping.entity.custom.vessel.tug.SteamTugEntity",
    "dev.murad.shipping.entity.custom.train.locomotive.SteamLocomotiveEntity"
}, remap = false)
public abstract class LittleLogisticsSteamDriveMixin {
    @Shadow protected int burnTime;
    @Unique private static final String MANUFACTURING_BURN_ADJUSTMENT = "machine_parts:burn_adjustment";
    @Unique private double manufacturing$burnAdjustment;
    @Unique private boolean manufacturing$wasBurning;

    @Inject(method = "tickFuel", at = @At("HEAD"))
    private void manufacturing$beforeFuel(CallbackInfoReturnable<Boolean> cir) {
        manufacturing$wasBurning = burnTime > 0;
    }

    @Inject(method = "tickFuel", at = @At("RETURN"), cancellable = true)
    private void manufacturing$chargedBurn(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        double rate = LittleLogisticsRuntime.rate((Entity) (Object) this);
        if (rate == 1) return; // Keep native unconfigured fuel and first-refill semantics.
        // Native refill does not debit a tick. If native debit did occur but extra burn
        // cannot be paid, carry the paid tick into the next successful movement.
        var settled = SteamBurnLedger.settle(burnTime, manufacturing$burnAdjustment, rate, manufacturing$wasBurning);
        manufacturing$burnAdjustment = settled.carry();
        burnTime = settled.remaining();
        if (!settled.movement()) cir.setReturnValue(false);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"), remap = true)
    private void manufacturing$saveAdjustment(CompoundTag tag, CallbackInfo ci) {
        if (manufacturing$burnAdjustment != 0) tag.putDouble(MANUFACTURING_BURN_ADJUSTMENT, manufacturing$burnAdjustment);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"), remap = true)
    private void manufacturing$loadAdjustment(CompoundTag tag, CallbackInfo ci) {
        double saved = tag.contains(MANUFACTURING_BURN_ADJUSTMENT, Tag.TAG_DOUBLE)
                ? tag.getDouble(MANUFACTURING_BURN_ADJUSTMENT) : 0;
        manufacturing$burnAdjustment = SteamBurnLedger.restore(saved);
    }
}
