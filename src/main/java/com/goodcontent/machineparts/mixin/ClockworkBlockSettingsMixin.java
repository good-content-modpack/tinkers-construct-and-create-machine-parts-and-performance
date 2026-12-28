package com.goodcontent.machineparts.mixin;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.integration.clockwork.ClockworkSettingsStore;
import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clockwork BEs retain only baked settings, not part stacks or mutable material dependencies. */
@Mixin(BlockEntity.class)
public abstract class ClockworkBlockSettingsMixin implements ClockworkSettingsStore {
    @Unique private CompoundTag manufacturing$clockworkRaw;
    @Unique private MachineSettings manufacturing$clockworkSettings;
    @Unique private boolean manufacturing$clockworkBlock() {
        return ClockworkSettingsStore.output((BlockEntity) (Object) this).startsWith("vs_clockwork:");
    }
    @Override public MachineSettings manufacturing$settings() { return manufacturing$clockworkSettings; }
    @Override public CompoundTag manufacturing$settingsTag() { return manufacturing$clockworkRaw; }
    @Override public void manufacturing$install(CompoundTag tag) {
        if (!manufacturing$clockworkBlock()) return;
        var old = manufacturing$clockworkRaw;
        manufacturing$restore(tag);
        var self = (BlockEntity) (Object) this;
        var level = self.getLevel();
        if (level != null && !level.isClientSide && !java.util.Objects.equals(old, manufacturing$clockworkRaw)) self.setChanged();
    }
    @Unique private void manufacturing$restore(CompoundTag tag) {
        var offered = tag == null ? null : tag.get(SettingsNbt.KEY);
        manufacturing$clockworkRaw = offered instanceof CompoundTag
            ? (CompoundTag) BoundedNbt.copyOrNull(offered) : null;
        manufacturing$clockworkSettings = manufacturing$clockworkRaw == null ? null
            : SettingsNbt.read(tag, ClockworkSettingsStore.output((BlockEntity) (Object) this));
    }
    @Inject(method = "load", at = @At("TAIL"))
    private void manufacturing$clockworkLoad(CompoundTag tag, CallbackInfo ci) {
        if (manufacturing$clockworkBlock()) manufacturing$restore(tag);
    }
    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void manufacturing$clockworkSave(CompoundTag tag, CallbackInfo ci) {
        if (!manufacturing$clockworkBlock()) return;
        var snapshot = BoundedNbt.copyOrNull(manufacturing$clockworkRaw);
        if (snapshot != null) tag.put(SettingsNbt.KEY, snapshot);
    }
}
