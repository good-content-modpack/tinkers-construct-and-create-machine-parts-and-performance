package com.goodcontent.machineparts.integration.precisionquarry;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Inscriber save/placement rating, including bounded metadata this build cannot interpret. */
public final class InscriberRating {
    public static final String OUTPUT = "ae2:inscriber";
    private Tag retained;
    private MachineSettings active;

    public void read(CompoundTag holder) {
        retained = holder == null ? null : BoundedNbt.copyOrNull(holder.get(SettingsNbt.KEY));
        active = retained == null ? null : PrecisionQuarrySettings.read(holder, OUTPUT);
    }

    public MachineSettings active() { return active; }

    public void write(CompoundTag holder) {
        if (retained != null) holder.put(SettingsNbt.KEY, retained.copy());
    }
}
