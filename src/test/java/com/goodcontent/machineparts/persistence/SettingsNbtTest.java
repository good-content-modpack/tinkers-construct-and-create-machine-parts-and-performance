package com.goodcontent.machineparts.persistence;

import com.goodcontent.machineparts.api.ComponentProvenance;
import com.goodcontent.machineparts.api.MachineBuild;
import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SettingsNbtTest {
    private static final String PRESS = "create:mechanical_press";

    private static MachineSettings press(double selected, double reference) {
        var inputs = new NumericInputs("machine_parts:create/pressing",
            Map.of("working_surface", Map.of(Measure.HEAD_MINING_SPEED, new NumericInputs.Stat(selected, reference))), Map.of());
        return new MachineSettings(PRESS, Map.of("work_rate", Math.max(.75, Math.min(1.5, selected / reference))),
            Map.of("working_surface", "tconstruct:iron"), null, inputs);
    }

    @Test void v2ReplaysOnlySavedNumbers() {
        var holder = new CompoundTag(); holder.putInt("native", 23);
        SettingsNbt.write(holder, press(9, 6));
        assertEquals(2, holder.getCompound(SettingsNbt.KEY).getInt("version"));
        assertEquals(1.5, SettingsNbt.read(holder, PRESS).rate());
        assertEquals(23, holder.getInt("native"));
        var corrupted = holder.copy();
        corrupted.getCompound(SettingsNbt.KEY).getCompound("parts").getCompound("working_surface")
            .getCompound("HEAD_MINING_SPEED").putDouble("reference", 0);
        var before = corrupted.copy();
        assertNull(SettingsNbt.read(corrupted, PRESS));
        assertEquals(before, corrupted, "Invalid numerical inputs must remain untouched");
    }

    @Test void unusedEvidenceStillNeedsAValidNativeStatPair() {
        var tag = new CompoundTag();
        SettingsNbt.write(tag, press(9, 6));
        var inputs = tag.getCompound(SettingsNbt.KEY).getCompound("parts").getCompound("working_surface");
        var unused = new CompoundTag(); unused.putDouble("selected", 1); unused.putDouble("reference", 2);
        inputs.put("HEAD_DURABILITY", unused);
        assertEquals(1.5, SettingsNbt.read(tag, PRESS).rate());
        unused.putDouble("reference", 0);
        var before = tag.copy();
        assertNull(SettingsNbt.read(tag, PRESS));
        assertEquals(before, tag);
    }

    @Test void ratQuarryReplaysNativeIntegerTier() {
        for (double tier : new double[] {0, 1, 3, 100}) {
            var holder = new CompoundTag();
            var settings = ratQuarry(tier);
            SettingsNbt.write(holder, settings);
            var read = SettingsNbt.read(holder, settings.output());
            assertNotNull(read);
            assertEquals(settings.properties(), read.properties());
            assertEquals(settings.harvestTier(), read.harvestTier());
        }
    }

    @Test void malformedRatQuarryTierIsRejectedWithoutChangingTheTag() {
        var valid = new CompoundTag();
        var settings = ratQuarry(1);
        SettingsNbt.write(valid, settings);
        for (var malformed : java.util.List.of(Map.of("baseline", 1.0), Map.of("hardness_limit", 1.5),
                Map.of("hardness_limit", -1.0), Map.of("hardness_limit", 101.0),
                Map.of("hardness_limit", 1.0, "baseline", 1.0))) {
            var holder = valid.copy();
            var auxiliary = new CompoundTag();
            malformed.forEach(auxiliary::putDouble);
            holder.getCompound(SettingsNbt.KEY).getCompound("components").put("native_head", auxiliary);
            var before = holder.copy();
            assertNull(SettingsNbt.read(holder, settings.output()), malformed.toString());
            assertEquals(before, holder);
        }
    }

    private static MachineSettings ratQuarry(double tier) {
        var numeric = new NumericInputs("machine_parts:rats/quarry_work",
            Map.of("head", Map.of(Measure.HEAD_MINING_SPEED, new NumericInputs.Stat(6, 6))),
            Map.of("native_head", Map.of("hardness_limit", tier)));
        return new MachineSettings("rats:rat_upgrade_quarry", Map.of("work_rate", 1.0, "hardness_limit", tier),
            Map.of("head", "tconstruct:iron"), "minecraft:iron", numeric);
    }

    @Test void quarrySmasherReplaysItsHeadRole() {
        var holder = new CompoundTag();
        var inputs = new NumericInputs("machine_parts:alexscaves/quarry_work",
            Map.of("head", Map.of(Measure.HEAD_ATTACK, new NumericInputs.Stat(5, 4))), Map.of());
        var settings = new MachineSettings("alexscaves:quarry_smasher", Map.of("work_rate", 1.25),
            Map.of("head", "tconstruct:iron"), null, inputs);
        SettingsNbt.write(holder, settings);
        assertEquals(settings.properties(), SettingsNbt.read(holder, settings.output()).properties());
    }

    @Test void schematicSettingsCannotBePaidWithAnAbsentOrMismatchedRecord() {
        var wanted = new CompoundTag(); SettingsNbt.write(wanted, press(9, 6));
        assertTrue(SettingsNbt.matchesRecord(wanted, wanted.copy(), PRESS));
        assertFalse(SettingsNbt.matchesRecord(wanted, new CompoundTag(), PRESS));
        var opaque = wanted.copy(); opaque.getCompound(SettingsNbt.KEY).putInt("version", 90);
        assertFalse(SettingsNbt.matchesRecord(opaque, new CompoundTag(), PRESS));
        assertFalse(SettingsNbt.matchesRecord(opaque, wanted, PRESS));
        assertTrue(SettingsNbt.matchesRecord(opaque, opaque.copy(), PRESS));
        var different = opaque.copy(); different.getCompound(SettingsNbt.KEY).putString("opaque", "other");
        assertFalse(SettingsNbt.matchesRecord(opaque, different, PRESS));
    }

    @Test void v1SettingsAreRejectedAndNeverWritten() {
        var holder = new CompoundTag(); holder.putInt("native", 23);
        var obsolete = new CompoundTag(); obsolete.putInt("version", 1); obsolete.putString("output", PRESS);
        var props = new CompoundTag(); props.putDouble("work_rate", 1.5); obsolete.put("properties", props);
        obsolete.put("materials", new CompoundTag()); holder.put(SettingsNbt.KEY, obsolete);
        var before = holder.copy();
        assertNull(SettingsNbt.read(holder, PRESS));
        assertEquals(before, holder, "Reading v1 must not mutate unrelated or old NBT");
        assertThrows(IllegalArgumentException.class, () -> SettingsNbt.write(holder,
            new MachineSettings(PRESS, Map.of("work_rate", 1.5), Map.of(), null)));
        assertEquals(before, holder, "Rejecting a v1 write must not overwrite the holder");
    }

    @Test void v1DrillBuildIsRejectedWithoutMutation() {
        var part = new ComponentProvenance("tconstruct:pick_head", "tconstruct:iron", "tconstruct:head", 180, true, Map.of());
        var build = new MachineBuild(MachineBuild.VERSION, "create:mechanical_drill", "machine_parts:create/cutting",
            Map.of("head", part));
        var holder = new CompoundTag(); holder.putInt("native", 23); BuildNbt.write(holder, build);
        var record = holder.getCompound(BuildNbt.KEY); record.putInt("version", 1); record.remove("qualifications");
        var before = holder.copy();
        var read = BuildNbt.read(holder, build.chassis(), build.function());
        assertTrue(read.present()); assertFalse(read.valid());
        assertEquals(before, holder, "Rejected v1 Drill build must remain inert and untouched");
    }
}
