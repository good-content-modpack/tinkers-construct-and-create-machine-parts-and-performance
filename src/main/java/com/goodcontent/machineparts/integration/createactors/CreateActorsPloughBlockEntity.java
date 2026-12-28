package com.goodcontent.machineparts.integration.createactors;

import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores only baked settings on the stationary actor; Create copies this NBT into movement contexts. */
public final class CreateActorsPloughBlockEntity extends BlockEntity {
    private Tag settings;

    public CreateActorsPloughBlockEntity(BlockPos pos, BlockState state) {
        super(CreateActorsBlocks.PLOUGH.get(), pos, state);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        settings = BoundedNbt.copyOrNull(tag.get(SettingsNbt.KEY));
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (settings != null) tag.put(SettingsNbt.KEY, settings.copy());
    }

    public static boolean isEmptyPistonPayload(CompoundTag saved) {
        for (String key : saved.getAllKeys()) {
            if (!(key.equals("ForgeData") || key.equals("ForgeCaps"))
                || !(saved.get(key) instanceof CompoundTag data) || !data.isEmpty()) return false;
        }
        return true;
    }

    public void install(CompoundTag fromItem) {
        settings = BoundedNbt.copyOrNull(fromItem == null ? null : fromItem.get(SettingsNbt.KEY));
        setChanged();
    }
}
