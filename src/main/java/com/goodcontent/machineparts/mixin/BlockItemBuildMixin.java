package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.create.CreateManufacturing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class BlockItemBuildMixin {
    @Inject(method = "updateCustomBlockEntityTag(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private static void manufacturing$install(Level level, Player player, BlockPos pos, ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (level.isClientSide || !level.hasChunkAt(pos)) return;
        // The native tag update can return false for a root-only rating; the supplied Stack is still the actual placement item.
        var mods = net.minecraftforge.fml.ModList.get();
        if (mods.isLoaded("create")) CreateManufacturing.install(level, pos, stack);
        if (mods.isLoaded("vs_clockwork")) com.goodcontent.machineparts.integration.clockwork.ClockworkPlacement.install(level, pos, stack);
        if (mods.isLoaded("compressedcreativity"))
            com.goodcontent.machineparts.integration.compressed.CompressedVariant.install(level, pos, stack);
        if (mods.isLoaded("powergrid"))
            com.goodcontent.machineparts.integration.powergrid.PowergridRatings.install(level.getBlockEntity(pos), stack);
        if (mods.isLoaded("ae2") || mods.isLoaded("rats"))
            com.goodcontent.machineparts.integration.precisionquarry.PrecisionQuarrySettings.installBlock(level, pos, stack);
    }
}
