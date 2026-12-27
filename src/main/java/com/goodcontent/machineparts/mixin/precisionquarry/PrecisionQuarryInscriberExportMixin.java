package com.goodcontent.machineparts.mixin.precisionquarry;

import appeng.util.SettingsFrom;
import com.goodcontent.machineparts.integration.precisionquarry.PrecisionQuarrySettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** AE2 exports DISMANTLE_ITEM settings only onto the native machine's own item. */
@Mixin(targets = "appeng.blockentity.AEBaseBlockEntity", remap = false)
public abstract class PrecisionQuarryInscriberExportMixin {
    @Inject(method = "exportSettings", at = @At("TAIL"))
    private void manufacturing$exportRating(SettingsFrom mode, CompoundTag target, Player player, CallbackInfo ci) {
        if (mode == SettingsFrom.DISMANTLE_ITEM && this instanceof PrecisionQuarrySettings.InscriberExport inscriber)
            inscriber.manufacturing$exportRating(target);
    }
}
