package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import java.util.Set;

/** A bracket is paid by a native tube of the same rated material and pressure envelope. */
public final class TubeCost {
    public static final String PROPERTY = "pressure_envelope";
    private TubeCost() {}

    public static boolean validEnvelope(MachineSettings settings) {
        if (settings == null || !settings.properties().keySet().equals(Set.of(PROPERTY))) return false;
        double rating = settings.properties().get(PROPERTY);
        return Double.isFinite(rating) && rating >= .75 && rating <= 1;
    }

    public static boolean matches(String nativeId, MachineSettings wanted, CompoundTag offeredTag) {
        var offered = SettingsNbt.read(offeredTag, nativeId);
        return validEnvelope(offered) && wanted.equals(SettingsNbt.inherit(nativeId, PROPERTY, offered));
    }
}
