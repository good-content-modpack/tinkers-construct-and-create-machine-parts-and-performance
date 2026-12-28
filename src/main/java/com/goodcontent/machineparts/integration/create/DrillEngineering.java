package com.goodcontent.machineparts.integration.create;

import com.goodcontent.machineparts.api.MachineBuild;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.TierSortingRegistry;

/** Runtime reads only the crafting-time settings. Material reload cannot change a built drill. */
public final class DrillEngineering {
    public static final String CHASSIS = "create:mechanical_drill", FUNCTION = "machine_parts:create/cutting";
    public static final String SAW = "create:mechanical_saw", SAW_FUNCTION = "machine_parts:create/sawing";
    public record State(double rate, Tier tier) {
        public boolean allowed() { return true; }
        public String blockedReason() { return ""; }
        public boolean canCut(BlockState target) { return tier == null || TierSortingRegistry.isCorrectTierForDrops(tier, target); }
        /** Retained-part recipes are inactive; no original components exist in a configured variant. */
        public MachineBuild build() { return null; }
    }
    public interface MovementSettings { State manufacturing$resolveCutter(CompoundTag holder, String output); }
    private DrillEngineering() {}
    public static State evaluate(CompoundTag holder) { return evaluate(holder, CHASSIS); }
    public static State evaluate(CompoundTag holder, String output) {
        return fromSettings(SettingsNbt.read(holder, output));
    }
    public static State fromSettings(com.goodcontent.machineparts.api.MachineSettings settings) {
        // Another Create family's rating must never become drill speed merely
        // because MachineSettings.rate() can also read airflow/pressure as a convenience.
        if (!isCutterSettings(settings)) return new State(1, null);
        var tierId = ResourceLocation.tryParse(settings.harvestTier());
        if (tierId == null) return new State(1, null);
        Tier tier = TierSortingRegistry.byName(tierId);
        if (tier == null) return new State(1, null);
        return new State(settings.rate(), tier);
    }
    static boolean isCutterSettings(com.goodcontent.machineparts.api.MachineSettings settings) {
        if (settings == null || settings.numericInputs() == null || settings.harvestTier() == null
            || !settings.properties().keySet().equals(java.util.Set.of("work_rate"))) return false;
        String function = settings.numericInputs().function();
        return CHASSIS.equals(settings.output()) && FUNCTION.equals(function)
            || SAW.equals(settings.output()) && SAW_FUNCTION.equals(function);
    }
    public static State evaluate(CompoundTag holder, boolean clientSide) { return evaluate(holder); }
    // Kept for dormant experimental fixtures; neither method drives live machine state anymore.
    public static void invalidate() {}
    public static long epoch() { return 0; }
    public static boolean safeItem(net.minecraft.world.item.ItemStack stack) {
        if (stack.hasTag() && !java.util.Set.of(SettingsNbt.KEY, "display").containsAll(stack.getTag().getAllKeys())) return false;
        var nbt = stack.serializeNBT();
        return !nbt.contains("ForgeCaps") || nbt.getCompound("ForgeCaps").isEmpty();
    }
}
