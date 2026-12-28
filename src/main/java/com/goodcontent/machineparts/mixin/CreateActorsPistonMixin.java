package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.createactors.CreateActorsPloughBlockEntity;
import com.simibubi.create.content.contraptions.actors.plough.PloughBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PistonBaseBlock.class)
abstract class CreateActorsPistonMixin {
    @Redirect(method = "isPushable", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z"))
    private static boolean manufacturing$protectRatedPlough(BlockState state, BlockState requested, Level level,
            BlockPos pos, Direction pushDirection, boolean allowDestroy, Direction pistonDirection) {
        if (!(state.getBlock() instanceof PloughBlock) || !level.isLoaded(pos)) return state.hasBlockEntity();
        var entity = level.getBlockEntity(pos);
        // Only waive vanilla's BE rejection for the known empty settings holder.
        // Vanilla piston movement does not carry BE NBT, unlike Create contraptions.
        return !(entity instanceof CreateActorsPloughBlockEntity plough)
            || !CreateActorsPloughBlockEntity.isEmptyPistonPayload(plough.saveWithoutMetadata());
    }
}
