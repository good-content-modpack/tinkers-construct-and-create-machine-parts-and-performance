package com.goodcontent.machineparts.mixin.precisionquarry;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.integration.precisionquarry.InscriberRating;
import com.goodcontent.machineparts.integration.precisionquarry.PrecisionQuarrySettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE2 speed cards still set native steps. Scale energy-per-step with work, never the recipes or inventory. */
@Mixin(targets = "appeng.blockentity.misc.InscriberBlockEntity", remap = false)
public abstract class PrecisionQuarryInscriberMixin implements PrecisionQuarrySettings.BlockReceiver, PrecisionQuarrySettings.InscriberExport {
    @Unique private final InscriberRating manufacturing$rating = new InscriberRating();

    @Override public void manufacturing$install(MachineSettings settings) {
        var tag = new CompoundTag();
        if (settings != null && InscriberRating.OUTPUT.equals(settings.output())) SettingsNbt.write(tag, settings);
        manufacturing$installFrom(tag, InscriberRating.OUTPUT);
    }
    @Override public void manufacturing$installFrom(CompoundTag tag, String output) {
        if (!InscriberRating.OUTPUT.equals(output)) return;
        manufacturing$rating.read(tag);
        ((BlockEntity) (Object) this).setChanged();
    }
    @Override public void manufacturing$exportRating(CompoundTag tag) { manufacturing$rating.write(tag); }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = true)
    private void manufacturing$save(CompoundTag tag, CallbackInfo ci) { manufacturing$exportRating(tag); }

    @Inject(method = "loadTag", at = @At("TAIL"))
    private void manufacturing$load(CompoundTag tag, CallbackInfo ci) { manufacturing$rating.read(tag); }
    @Inject(method = "getMaxProcessingTime", at = @At("RETURN"), cancellable = true)
    private void manufacturing$duration(CallbackInfoReturnable<Integer> cir) {
        var settings = manufacturing$rating.active();
        if (settings != null)
            cir.setReturnValue(Math.max(1, (int) Math.round(cir.getReturnValue() / settings.rate())));
    }
    @ModifyVariable(method = "lambda$tickingRequest$1", at = @At("STORE"), ordinal = 1)
    private int manufacturing$energyPerStep(int cost) {
        var settings = manufacturing$rating.active();
        return settings == null ? cost : Math.max(1, (int) Math.round(cost * settings.rate()));
    }
}
