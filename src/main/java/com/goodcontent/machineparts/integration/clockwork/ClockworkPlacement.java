package com.goodcontent.machineparts.integration.clockwork;

import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Install only settings from the actual Clockwork block item, never another held stack. */
public final class ClockworkPlacement {
    private ClockworkPlacement() {}

    public static void install(Level level, BlockPos pos, ItemStack stack) {
        if (level.isClientSide || stack.isEmpty() || !stack.hasTag() || !stack.getTag().contains(SettingsNbt.KEY)) return;
        var entity = level.getBlockEntity(pos);
        if (!(entity instanceof ClockworkSettingsStore holder) || entity.isRemoved()) return;
        var item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        var block = ForgeRegistries.BLOCKS.getKey(entity.getBlockState().getBlock());
        if (item == null || !item.equals(block) || !item.getNamespace().equals("vs_clockwork")
                || SettingsNbt.read(stack.getTag(), item.toString()) == null) return;
        holder.manufacturing$install(stack.getTag());
        if (entity instanceof KineticBlockEntity kinetic && kinetic.hasNetwork())
            kinetic.getOrCreateNetwork().updateStressFor(kinetic, kinetic.calculateStressApplied());
    }
}
