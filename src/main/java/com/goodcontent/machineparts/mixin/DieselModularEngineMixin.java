package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.diesel.DieselEngineData;
import com.goodcontent.machineparts.integration.diesel.ModularTurboOwner;
import com.jesz.createdieselgenerators.content.diesel_engine.EngineUpgrades;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve modular height, controller identity and native fuel-type/upgrade behavior. */
@Mixin(value = ModularDieselEngineBlockEntity.class, remap = false)
public abstract class DieselModularEngineMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void manufacturing$recoverLegacyTurbo(CallbackInfo ci) {
        var segment = (ModularDieselEngineBlockEntity) (Object) this;
        var data = (DieselEngineData) segment;
        var level = segment.getLevel();
        if (level == null || level.isClientSide || segment.isController() || data.manufacturing$turbo() == null
            || !level.isLoaded(segment.getController()) || (segment.getUpgrade() != EngineUpgrades.EMPTY
                && segment.getUpgrade() != EngineUpgrades.TURBOCHARGER)) return;
        var controller = segment.getControllerBE();
        if (controller == null || !controller.isController() || controller.isRemoved()) return;
        if (ModularTurboOwner.recoverLegacy(segment.getBlockPos(), controller.getBlockPos(),
                controller.getUpgrade() == EngineUpgrades.EMPTY, data, (DieselEngineData) controller, () -> {
                    controller.setUpgrade(EngineUpgrades.TURBOCHARGER);
                    segment.setUpgrade(EngineUpgrades.EMPTY);
                })) {
            controller.notifyMultiUpdated();
            controller.sendData();
            segment.sendData();
        }
    }

    @Inject(method = "calculateAddedStressCapacity", at = @At("RETURN"), cancellable = true)
    private void manufacturing$shaftLoad(CallbackInfoReturnable<Float> result) {
        result.setReturnValue((float) (result.getReturnValue() * DieselEngineData.capacity((ModularDieselEngineBlockEntity) (Object) this)));
    }
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/modular/ModularDieselEngineBlockEntity;getFuelCapacity()F"))
    private float manufacturing$nativeCapacity(ModularDieselEngineBlockEntity engine) {
        return (float) (engine.getFuelCapacity() * DieselEngineData.capacity(engine));
    }
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/diesel_engine/modular/ModularDieselEngineBlockEntity;getFuelBurnRate()F"))
    private float manufacturing$nativeFuel(ModularDieselEngineBlockEntity engine) {
        return (float) (engine.getFuelBurnRate() * DieselEngineData.burn(engine));
    }
}
