package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.integration.powergrid.PowergridRatings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe native copper-coil consumption, not assumed inventory order or a part/material ledger. */
@Mixin(targets = "org.patryk3211.powergrid.kinetics.generator.winding.WindingItem", remap = false)
public abstract class PowergridWindingPlacementMixin {
    @Unique private static final ThreadLocal<Placement> manufacturing$placement = new ThreadLocal<>();
    @Unique private record Placement(BlockPos clicked, BlockState original, Direction side, ItemStack held,
                                    ItemStack[] inventory, BlockPos first) {}

    @Inject(method = "useOn", at = @At("HEAD"), remap = true)
    private void manufacturing$capture(UseOnContext context, CallbackInfoReturnable<InteractionResult> ci) {
        manufacturing$placement.remove();
        if (context.getLevel().isClientSide) return;
        var stack = context.getItemInHand();
        var player = context.getPlayer();
        if (stack.isEmpty() || player != null && player.isShiftKeyDown()) return;
        var original = context.getLevel().getBlockState(context.getClickedPos());
        // Power Grid 0.6 owns Connection and clears only that compound on reset.
        var tag = stack.getTagElement("Connection");
        BlockPos first = null;
        if (tag != null && tag.contains("Position", Tag.TAG_INT_ARRAY)) {
            var coords = tag.getIntArray("Position");
            if (coords.length == 3) first = new BlockPos(coords[0], coords[1], coords[2]);
        }
        if (!isWinding(original) && (first == null || !original.is(com.simibubi.create.AllBlocks.SHAFT.get()))) return;
        ItemStack[] inventory = null;
        if (player != null && !player.getAbilities().instabuild) {
            var contents = player.getInventory();
            inventory = new ItemStack[contents.getContainerSize()];
            for (int i = 0; i < inventory.length; i++) {
                var offered = contents.getItem(i);
                inventory[i] = !offered.isEmpty() && offered.is(stack.getItem()) ? offered.copy() : ItemStack.EMPTY;
            }
        }
        manufacturing$placement.set(new Placement(context.getClickedPos(), original,
            context.getClickedFace(), stack.copy(), inventory, first));
    }

    @Inject(method = "useOn", at = @At("RETURN"), remap = true)
    private void manufacturing$install(UseOnContext context, CallbackInfoReturnable<InteractionResult> ci) {
        Placement before = manufacturing$placement.get(); manufacturing$placement.remove();
        if (before == null || context.getLevel().isClientSide || ci.getReturnValue() != InteractionResult.SUCCESS
            || context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) return;
        var level = context.getLevel();
        var original = ForgeRegistries.BLOCKS.getKey(before.original().getBlock());
        if (original == null) return;
        if (original.toString().equals("powergrid:winding")) {
            BlockPos added = before.clicked().relative(before.side());
            var consumed = manufacturing$paidCoils(before, context.getPlayer(), 1);
            if (!consumed.isEmpty() && isWinding(level.getBlockState(added)))
                PowergridRatings.installWinding(level.getBlockEntity(added), consumed.get(0));
            return;
        }
        if (!original.toString().equals("create:shaft") || before.first() == null) return;
        var first = before.first();
        Direction.Axis axis = org.patryk3211.powergrid.kinetics.generator.winding.WindingItem.getPlacementAxis(before.clicked(), first);
        int delta = org.patryk3211.powergrid.kinetics.generator.winding.WindingItem.getPlacementDelta(before.clicked(), first);
        int size = Math.abs(delta) + 1;
        BlockPos start = delta > 0 ? first : before.clicked();
        var consumedCoils = manufacturing$paidCoils(before, context.getPlayer(), size);
        for (int i = 0; i < consumedCoils.size(); i++) {
            BlockPos part = start.relative(axis, i);
            if (isWinding(level.getBlockState(part))) PowergridRatings.installWinding(level.getBlockEntity(part), consumedCoils.get(i));
        }
    }
    @Unique private static java.util.List<ItemStack> manufacturing$paidCoils(Placement before, Player player, int size) {
        if (player == null || player.getAbilities().instabuild) return java.util.Collections.nCopies(size, before.held());
        if (before.inventory() == null) return java.util.List.of();
        var contents = player.getInventory();
        long netDebit = 0;
        var coil = before.held().getItem();
        for (int i = 0; i < before.inventory().length; i++) {
            ItemStack old = before.inventory()[i], now = contents.getItem(i);
            if (!old.isEmpty() && old.getItem() == coil) netDebit += old.getCount();
            if (!now.isEmpty() && now.getItem() == coil) netDebit -= now.getCount();
        }
        int paid = (int)Math.max(0, Math.min(size, netDebit));
        var consumed = new ArrayList<ItemStack>(paid);
        for (int i = 0; i < before.inventory().length && consumed.size() < paid; i++) {
            ItemStack old = before.inventory()[i], now = contents.getItem(i);
            if (old.isEmpty() || old.getItem() != coil) continue;
            int used = Math.max(0, old.getCount() - (now.getItem() == coil ? now.getCount() : 0));
            for (int j = 0; j < used && consumed.size() < paid; j++) consumed.add(old);
        }
        return consumed;
    }
    @Unique private static boolean isWinding(BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id != null && id.toString().equals("powergrid:winding");
    }
}
