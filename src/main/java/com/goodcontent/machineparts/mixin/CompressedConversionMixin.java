package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.compressed.CompressedVariant;
import com.goodcontent.machineparts.integration.compressed.AirDrive;
import com.lgmrszd.compressedcreativity.config.CommonConfig;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import me.desht.pneumaticcraft.api.tileentity.IAirHandlerMachine;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Final;
import java.util.List;
import java.util.Locale;
import com.lgmrszd.compressedcreativity.blocks.compressed_air_engine.CompressedAirEngineBlockEntity;
import com.lgmrszd.compressedcreativity.blocks.rotational_compressor.RotationalCompressorBlockEntity;
import com.lgmrszd.compressedcreativity.blocks.heater.HeaterBlockEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rate is applied at native conversion accounting points, never by independently producing air/heat. */
public final class CompressedConversionMixin {
    private CompressedConversionMixin() {}
    @Mixin(value = RotationalCompressorBlockEntity.class, remap = false)
    public abstract static class Compressor {
        @Shadow private double airGeneratedPerTick;
        @Inject(method = "tick", at = @At(value = "FIELD", target = "Lcom/lgmrszd/compressedcreativity/blocks/rotational_compressor/RotationalCompressorBlockEntity;airGeneratedPerTick:D", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
        private void manufacturing$productionForSameRpm(CallbackInfo info) {
            var variant = CompressedVariant.get(this);
            if (variant != null) airGeneratedPerTick *= variant.property("conversion");
        }
    }
    @Mixin(value = CompressedAirEngineBlockEntity.class, remap = false)
    public abstract static class Engine extends GeneratingKineticBlockEntity implements AirDrive {
        protected Engine(net.minecraft.world.level.block.entity.BlockEntityType<?> type, net.minecraft.core.BlockPos pos,
                         net.minecraft.world.level.block.state.BlockState state) { super(type, pos, state); }
        @Shadow private boolean working;
        @Shadow @Final protected IAirHandlerMachine airHandler;
        @Unique private int manufacturing$rpm = 256;

        @Override public int manufacturing$setting() { return manufacturing$rpm; }
        @Override public void manufacturing$adjust(boolean reverse) {
            if (level == null || level.isClientSide || hasSource()) return;
            manufacturing$rpm = AirDrive.next(manufacturing$rpm, reverse);
            updateGeneratedRotation();
            setChanged();
            sendData();
        }
        @Inject(method = "write", at = @At("TAIL"))
        private void manufacturing$saveDrive(CompoundTag tag, boolean packet, CallbackInfo ci) {
            tag.putInt("ManufacturingDriveRPM", manufacturing$rpm);
        }
        @Inject(method = "read", at = @At("HEAD"))
        private void manufacturing$readDrive(CompoundTag tag, boolean packet, CallbackInfo ci) {
            manufacturing$rpm = AirDrive.valid(tag.getInt("ManufacturingDriveRPM"));
        }
        @Unique private double manufacturing$rating() {
            var variant = CompressedVariant.get(this);
            return variant == null ? 1 : variant.property("conversion");
        }
        @Override public float calculateAddedStressCapacity() {
            return lastCapacityProvided = super.calculateAddedStressCapacity() * AirDrive.displacement(manufacturing$rpm);
        }
        @Inject(method = "getGeneratedSpeed", at = @At("RETURN"), cancellable = true)
        private void manufacturing$nativeRpm(CallbackInfoReturnable<Float> result) {
            float direction = Math.signum(result.getReturnValueF());
            if (direction != 0) result.setReturnValue(direction * AirDrive.speed(manufacturing$rpm, manufacturing$rating()));
        }
        // Use current state at withdrawal, not the previous tick's scheduled draw.
        @Redirect(method = "tick", at = @At(value = "FIELD", target = "Lcom/lgmrszd/compressedcreativity/blocks/compressed_air_engine/CompressedAirEngineBlockEntity;airUsage:F", opcode = Opcodes.GETFIELD), require = 1)
        private float manufacturing$matchedWorkAirCost(CompressedAirEngineBlockEntity engine) {
            return manufacturing$flow();
        }
        @Unique private float manufacturing$flow() {
            return AirDrive.flow(manufacturing$rpm, manufacturing$rating(),
                CommonConfig.COMPRESSED_AIR_ENGINE_AIR_USAGE_WORK.get().floatValue(), working && !isOverStressed(), stress > 0);
        }
        // Only the running cutoff changes. A stopped motor still needs full starting pressure.
        @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lme/desht/pneumaticcraft/api/tileentity/IAirHandlerMachine;getPressure()F", ordinal = 0), require = 1)
        private float manufacturing$runningPressure(IAirHandlerMachine handler) {
            return handler.getPressure() + Math.min(.2f, CommonConfig.COMPRESSED_AIR_ENGINE_WORK_PRESSURE.get().floatValue() * .1f);
        }
        @Inject(method = "addToGoggleTooltip", at = @At("HEAD"), cancellable = true)
        private void manufacturing$driveStatus(List<Component> lines, boolean sneaking, CallbackInfoReturnable<Boolean> result) {
            String status = !working ? "Charging" : isOverStressed() ? "Overstressed" : stress > 0 ? "Running" : "Free spinning";
            float su = Math.abs(getGeneratedSpeed()) * calculateAddedStressCapacity();
            lines.add(Component.literal(String.format(Locale.ROOT, "%s: %.2f bar, %.2f mL/t", status, airHandler.getPressure(), manufacturing$flow())));
            lines.add(Component.literal(String.format(Locale.ROOT, "%.0f RPM, %.0f SU capacity", getSpeed(), su)));
            lines.add(Component.literal("Empty hand: change speed; sneak: reverse"));
            result.setReturnValue(true);
        }
    }
    @Mixin(value = HeaterBlockEntity.class, remap = false)
    public abstract static class Heater {
        @Inject(method = "getCoolingSpeed", at = @At("RETURN"), cancellable = true)
        private void manufacturing$thermalTransfer(CallbackInfoReturnable<Double> result) {
            var variant = CompressedVariant.get(this);
            if (variant != null) result.setReturnValue(result.getReturnValueD() * variant.property("conversion"));
        }
    }
}
