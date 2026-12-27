package com.goodcontent.machineparts.mixin.createfluids;

import com.goodcontent.machineparts.integration.createfluids.FluidNativeRates;
import com.goodcontent.machineparts.integration.createfluids.BasinCapacityState;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

public final class FluidCapacityMixins {
    private FluidCapacityMixins() {}
    public interface BasinTankCapacity { void manufacturing$resize(Integer capacity); }
    @Mixin(value = SmartFluidTankBehaviour.TankSegment.class, remap = false)
    public abstract static class TankSegmentCapacity implements BasinTankCapacity {
        @Shadow protected SmartFluidTank tank;
        @Unique private BasinCapacityState manufacturing$capacity;
        @Override public void manufacturing$resize(Integer capacity) {
            if (manufacturing$capacity == null) {
                if (capacity == null && tank.getFluidAmount() <= tank.getCapacity()) return;
                manufacturing$capacity = new BasinCapacityState(tank.getCapacity());
            }
            manufacturing$capacity.setRatedCapacity(capacity);
            manufacturing$updateCapacity();
        }
        @Inject(method = "onFluidStackChanged", at = @At("HEAD"))
        private void manufacturing$onFluidChange(CallbackInfo ci) { manufacturing$updateCapacity(); }
        @Unique private void manufacturing$updateCapacity() {
            if (manufacturing$capacity == null) return;
            int stored = tank.getFluidAmount();
            int capacity = manufacturing$capacity.capacity(stored);
            if (tank.getCapacity() != capacity) tank.setCapacity(capacity);
            if (manufacturing$capacity.settled(stored)) manufacturing$capacity = null;
        }
    }
    @Mixin(value = BasinBlockEntity.class, remap = false)
    public abstract static class BasinCapacity {
        @Inject(method = "read", at = @At("TAIL"))
        private void manufacturing$restoreCapacity(CompoundTag tag, boolean client, CallbackInfo ci) {
            FluidNativeRates.resizeBasin((BasinBlockEntity) (Object) this);
        }
    }
    @Mixin(value = FluidTankBlockEntity.class, remap = false)
    public abstract static class TankCapacity {
        @ModifyArg(method = {"read", "applyFluidTankSize"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/templates/FluidTank;setCapacity(I)Lnet/minecraftforge/fluids/capability/templates/FluidTank;"), index = 0)
        private int manufacturing$nativeCapacity(int nativeCapacity) {
            double factor = FluidNativeRates.rate(this, "fluid_capacity");
            long capacity = Math.round(nativeCapacity * factor);
            return (int) Math.min(Integer.MAX_VALUE, Math.max(nativeCapacity, capacity));
        }
    }
}
