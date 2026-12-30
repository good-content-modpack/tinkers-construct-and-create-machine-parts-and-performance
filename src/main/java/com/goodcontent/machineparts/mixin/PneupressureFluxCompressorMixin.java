package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.pneupressure.PneupressureBuild;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.goodcontent.machineparts.integration.pneupressure.FluxWork;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The two native 40F factors are air production and the matching FE/t draw. */
@Mixin(targets = "me.desht.pneumaticcraft.common.block.entity.FluxCompressorBlockEntity", remap = false)
public abstract class PneupressureFluxCompressorMixin {
    @Shadow private float airPerTick;
    @Shadow private int rfPerTick;

    // Both quantities have just been refreshed by PNCR, before its storage
    // check and debit. Keep heat derating and fractional air accumulation native.
    @Inject(method = "tickServer", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
        target = "Lme/desht/pneumaticcraft/common/block/entity/FluxCompressorBlockEntity;rfPerTick:I",
        shift = At.Shift.AFTER), require = 1)
    private void manufacturing$bridgeCost(CallbackInfo ci) {
        airPerTick = FluxWork.output(Math.min(airPerTick, rfPerTick / 5f), rfPerTick);
        rfPerTick = FluxWork.charge(rfPerTick);
    }

    @ModifyConstant(method = "tickServer", constant = @Constant(floatValue = 40.0F), require = 2)
    private float pneupressure$airAndEnergy(float nativeFactor) {
        return nativeFactor * (float) PneupressureBuild.rate((BlockEntity) (Object) this, "compression_rate");
    }
}
