package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.littlelogistics.LittleLogisticsRuntime;
import com.goodcontent.machineparts.integration.littlelogistics.RapidTransferCarry;
import com.goodcontent.machineparts.persistence.SettingsViewCache;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import dev.murad.shipping.block.rapidhopper.RapidHopperTileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native HopperBlockEntity.tryMoveItems still controls transfer, filtering, items and overflow. */
@Mixin(value = RapidHopperTileEntity.class, remap = false)
public abstract class LittleLogisticsHopperMixin implements LittleLogisticsRuntime.RatedOwner {
    @Unique private final SettingsViewCache<Double> manufacturing$rates = new SettingsViewCache<>();
    @Unique private final RapidTransferCarry manufacturing$carry = new RapidTransferCarry();
    @Override public SettingsViewCache<Double> manufacturing$rateCache() { return manufacturing$rates; }
    @Shadow private int rapidCooldown;

    @Inject(method = "pushItemsTick", at = @At("HEAD"), cancellable = true)
    private static void manufacturing$slowerNativeTransfers(Level level, BlockPos pos, BlockState state, RapidHopperTileEntity hopper, CallbackInfo ci,
                                                          @Share("eligible") LocalBooleanRef eligible, @Share("rate") LocalDoubleRef currentRate) {
        if (level.isClientSide) return;
        var self = (LittleLogisticsHopperMixin) (Object) hopper;
        eligible.set(self.rapidCooldown <= 1);
        double rate = LittleLogisticsRuntime.rate(hopper);
        currentRate.set(rate);
        self.manufacturing$carry.observeRate(rate);
        // Only debit future work when the native countdown would allow a real attempt.
        if (rate < 1 && eligible.get() && self.manufacturing$carry.adjustmentDue()) {
            hopper.setCooldown(0);
            ci.cancel();
        }
    }

    @Inject(method = "pushItemsTick", at = @At("TAIL"))
    private static void manufacturing$extraNativeTransfer(Level level, BlockPos pos, BlockState state, RapidHopperTileEntity hopper, CallbackInfo ci,
                                                         @Share("eligible") LocalBooleanRef eligible, @Share("rate") LocalDoubleRef rate) {
        var self = (LittleLogisticsHopperMixin) (Object) hopper;
        if (!eligible.get() || rate.get() <= 1 || self.rapidCooldown != 1 || !self.manufacturing$carry.adjustmentDue()) return;
        // Repeat the same vanilla transfer path, with its native inventory/overflow checks intact.
        hopper.setCooldown(0);
        LittleLogisticsHopperInvoker.manufacturing$tryMoveItems(level, pos, state, hopper, () -> HopperBlockEntity.suckInItems(level, hopper));
    }

}
