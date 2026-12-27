package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.create.CreateManufacturing;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SmartBlockEntity.class, remap = false)
public abstract class DrillSchematicMixin {
    @Inject(method = "getRequiredItems", at = @At("HEAD"), cancellable = true)
    private void manufacturing$exactBuild(BlockState state, CallbackInfoReturnable<ItemRequirement> callback) {
        var behaviour = CreateManufacturing.behaviour(this);
        if (behaviour != null && behaviour.hasRecord()) callback.setReturnValue(CreateManufacturing.requirement(behaviour));
        var variant = com.goodcontent.machineparts.integration.create.KineticVariantBehaviour.get(this);
        if (variant != null && variant.settings() != null)
            callback.setReturnValue(CreateManufacturing.ratedRequirement(variant.item(), variant.outputId()));
        var steam = com.goodcontent.machineparts.integration.createbulk.SteamVariantBehaviour.get(this);
        if (steam != null && steam.hasRecord()) {
            callback.setReturnValue(CreateManufacturing.ratedRequirement(steam.item(), "create:steam_engine"));
            return;
        }
        // Compressed Creativity SmartBlockEntities need the exact rated block item
        // during schematic placement, not an unconfigured item of the same type.
        if (net.minecraftforge.fml.ModList.get().isLoaded("compressedcreativity")) {
            var compressed = com.goodcontent.machineparts.integration.compressed.CompressedVariant.get(this);
            if (compressed != null && compressed.settings() != null)
                callback.setReturnValue(CreateManufacturing.ratedRequirement(compressed.item(), compressed.outputId()));
        }
    }
}
