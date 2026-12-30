package com.goodcontent.machineparts.mixin;

import org.patryk3211.powergrid.kinetics.motor.ElectricMotorBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both motor types use this conversion (speed or available SU). The native
 * ideal generator/motor product is pi^3/30, slightly above unity. Limit it
 * to 90% before actual winding, line, transformer and excitation losses. */
@Mixin(value = ElectricMotorBlockEntity.class, remap = false)
public abstract class PowergridDriveEfficiencyMixin {
    @Inject(method = "calculateSpeed(DD)D", at = @At("RETURN"), cancellable = true, require = 1)
    private static void manufacturing$motorLoss(CallbackInfoReturnable<Double> result) {
        result.setReturnValue(result.getReturnValueD() * .87);
    }
}
