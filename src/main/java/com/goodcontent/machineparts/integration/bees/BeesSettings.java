package com.goodcontent.machineparts.integration.bees;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.persistence.BoundedNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;

/** Native BE Forge persistent data saves only final baked settings, never consumed parts. */
public final class BeesSettings {
    private BeesSettings() {}

    public static boolean supported(String id) {
        if (id.equals("complicated_bees:centrifuge")) return true;
        if (!id.startsWith("complicated_bees:gyrofuge_") || !id.endsWith("_unit")) return false;
        for (String kind : new String[]{"speed", "efficiency", "extraction", "processing"}) {
            if (id.equals("complicated_bees:gyrofuge_" + kind + "_unit")
                || id.equals("complicated_bees:gyrofuge_basic_" + kind + "_unit")
                || id.equals("complicated_bees:gyrofuge_advanced_" + kind + "_unit")) return true;
        }
        return false;
    }

    public static String id(BlockEntity be) {
        var id = ForgeRegistries.BLOCKS.getKey(be.getBlockState().getBlock());
        return id == null ? "" : id.toString();
    }

    private static MachineSettings valid(CompoundTag holder, String id) {
        if (!supported(id)) return null;
        MachineSettings settings = SettingsNbt.read(holder, id);
        if (settings == null || settings.properties().size() != 1) return null;
        Double rate = settings.properties().get("bees_rate");
        return rate != null && Double.isFinite(rate) && rate >= .75 && rate <= 1.5 ? settings : null;
    }

    public interface CachedSettings {
        SettingsCache manufacturing$beesSettingsCache();
    }

    public static final class SettingsCache {
        private String previousId;
        private Tag previousRecord;
        private MachineSettings settings;

        MachineSettings resolve(CompoundTag holder, String id) {
            Tag current = holder.get(SettingsNbt.KEY);
            if (id.equals(previousId) && java.util.Objects.equals(current, previousRecord)) return settings;
            previousId = id;
            previousRecord = BoundedNbt.copyOrNull(current);
            settings = previousRecord == null ? null : valid(holder, id);
            return settings;
        }
    }

    public static MachineSettings read(BlockEntity be) {
        var output = id(be);
        if (!supported(output)) return null;
        var holder = be.getPersistentData();
        return be instanceof CachedSettings cached ? cached.manufacturing$beesSettingsCache().resolve(holder, output) : valid(holder, output);
    }

    public static double rate(BlockEntity be) {
        MachineSettings settings = read(be);
        return settings == null ? 1.0 : settings.properties().get("bees_rate");
    }

    public static void install(BlockEntity be, ItemStack stack) {
        String id = id(be);
        if (!supported(id)) return;
        CompoundTag data = be.getPersistentData();
        if (applyPlacedSettings(stack.getTag(), data, id)) be.setChanged();
        // Native assembly can precede BlockItem's final tag transfer. Recompute the
        // already assembled controller once, from its own logic and native energy budget.
        if (id.startsWith("complicated_bees:gyrofuge_")) BeesGyrofugeRefresh.afterInstall(be);
    }

    static boolean applyPlacedSettings(CompoundTag item, CompoundTag data, String id) {
        boolean explicit = SettingsNbt.hasRecord(item);
        // Vanilla already loaded any BlockEntityTag.ForgeData on this owner.
        if (!explicit && valid(data, id) != null) return false;
        MachineSettings baked = explicit ? valid(item, id) : null;
        boolean removed = data.contains(SettingsNbt.KEY);
        data.remove(SettingsNbt.KEY);
        if (baked != null) SettingsNbt.write(data, baked);
        return removed || baked != null;
    }

    public static void copy(BlockEntity be, ItemStack stack) {
        String id = id(be);
        if (supported(id) && stack.getItem() == be.getBlockState().getBlock().asItem()) {
            MachineSettings settings = read(be);
            if (settings != null) SettingsNbt.write(stack.getOrCreateTag(), settings);
        }
    }
}
