package com.goodcontent.machineparts.api;

import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class NumericEvaluatorOutputBoundariesTest {
    @Test void chestRatingAcceptsOnlyExactNativeVesselOutputs() {
        var inputs = new NumericInputs("machine_parts:minecraft/chest_boat", Map.of(),
            Map.of("hull", Map.of("durability", 1.2)));
        for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove")) {
            assertEquals(Map.of("durability", 1.2), NumericEvaluator.evaluate("minecraft:" + wood + "_chest_boat", inputs, null));
        }
        assertEquals(Map.of("durability", 1.2), NumericEvaluator.evaluate("minecraft:bamboo_chest_raft", inputs, null));
        for (String malformed : List.of("minecraft:dark_chest_oak_boat", "minecraft:oak_boat", "minecraft:oak_chest_raft",
                "minecraft:bamboo_chest_boat", "other:oak_chest_boat")) {
            assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate(malformed, inputs, null), malformed);
        }
    }

    @Test void reactionWheelPrepAcceptsOnlyCanonicalStockBlankEvidence() {
        String output = "create:flywheel";
        String function = "machine_parts:clockwork/reactionwheel_prep";
        var parts = Map.of("blade", Map.of(Measure.HEAD_MINING_SPEED, new NumericInputs.Stat(9, 6)),
            "handle", Map.of(Measure.HANDLE_MINING_SPEED, new NumericInputs.Stat(0, 0)));
        var labels = Map.of("blade", "test:blade", "handle", "test:handle");
        var candidate = new NumericInputs(function, parts, Map.of("blank", Map.of("baseline", 1.0)));
        var holder = new CompoundTag();
        var properties = NumericEvaluator.evaluate(output, candidate, null);
        assertTrue(properties.get("actuator_response") > 1.0, "Stock blank must not neutralize a rated flight assembly");
        SettingsNbt.write(holder, new MachineSettings(output, properties, labels, null, candidate));
        assertEquals(properties, assertNotNullSettings(holder, output).properties());

        for (double wrong : new double[]{.75, 1.4}) {
            var invalid = new NumericInputs(function, parts, Map.of("blank", Map.of("baseline", wrong)));
            assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate(output, invalid, null));
            var tampered = holder.copy();
            tampered.getCompound(SettingsNbt.KEY).getCompound("components").getCompound("blank").putDouble("baseline", wrong);
            var beforeRead = tampered.copy();
            assertNull(SettingsNbt.read(tampered, output));
            assertEquals(beforeRead, tampered, "Validation must not erase the stored record");
        }
    }

    private static MachineSettings assertNotNullSettings(CompoundTag holder, String output) {
        var settings = SettingsNbt.read(holder, output);
        assertNotNull(settings);
        return settings;
    }
}
