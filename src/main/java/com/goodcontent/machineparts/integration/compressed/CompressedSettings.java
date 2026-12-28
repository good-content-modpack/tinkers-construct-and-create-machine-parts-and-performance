package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.api.AuthoredRatingShape;
import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.tconstruct.NativePartRates;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import java.util.*;

/** Compressed Creativity's separate airflow, pressure and conversion roles are baked at crafting. */
public final class CompressedSettings {
    private CompressedSettings() {}
    public static MachineSettings bake(String output, String function, Map<String, ItemStack> inputs) {
        var shape = AuthoredRatingShape.compressed(output, function);
        shape.requireBindings(inputs.keySet());
        if (!MaterialRegistry.isFullyLoaded()) throw new IllegalArgumentException("Unavailable Compressed Creativity parts");
        String property = shape.property();
        var labels = new LinkedHashMap<String, String>();
        double rate = 1.5;
        for (var input : inputs.entrySet()) {
            String role = input.getKey(); ItemStack stack = input.getValue();
            var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (key == null) throw new IllegalArgumentException("Unknown component");
            String id = key.toString();
            String expected = shape.components().get(role);
            if (expected != null) {
                if (!id.equals(expected)) throw new IllegalArgumentException("Wrong preassembled component");
                var existing = SettingsNbt.read(stack.getTag(), expected);
                // Legacy/unconfigured components are valid native assemblies at reference performance.
                if (existing == null || !existing.properties().keySet().equals(Set.of(property))) {
                    rate = Math.min(rate, 1);
                    labels.put(role, expected); continue;
                }
                double inherited = existing.properties().get(property);
                if (!Double.isFinite(inherited) || inherited < .75 || inherited > 1.5) throw new IllegalArgumentException("Invalid inherited setting");
                rate = Math.min(rate, inherited);
                existing.materials().forEach((r, material) -> labels.put(role + "_" + r, material));
                continue;
            }
            String requiredPart = switch (role) {
                case "blade" -> "tconstruct:broad_blade";
                case "handle" -> property.equals("conversion") ? "tconstruct:tough_handle" : "tconstruct:tool_handle";
                case "plate" -> "tconstruct:large_plate";
                default -> throw new IllegalArgumentException("Unknown part role");
            };
            if (!id.equals(requiredPart) || !(stack.getItem() instanceof ToolPartItem part)) throw new IllegalArgumentException("Wrong part shape");
            var material = part.getMaterial(stack);
            if (!part.canUseMaterial(material.getId())) throw new IllegalArgumentException("Incompatible material");
            String materialId = material.toString(); labels.put(role, materialId);
            // Approximate native stat proxies, never a manufactured per-material
            // airflow, conversion or certified pressure rating. Structural plate
            // durability can only reduce, not raise, the native pressure tier.
            rate = boundedPartRate(rate, NativePartRates.relative(part, stack, shape.measure(role)));
        }
        // Preserve saved property keys and inherited component rates. Never
        // exceed the native pressure tier, even with a stronger plate.
        if (property.equals("pressure_envelope")) rate = Math.min(1, rate);
        return new MachineSettings(output, Map.of(property, rate), labels, null);
    }

    /** Weakest actual consumed part or previously baked component limits assembly response. */
    public static double boundedPartRate(double previous, double nativeRelative) {
        if (!Double.isFinite(previous) || previous < .75 || previous > 1.5
            || !Double.isFinite(nativeRelative) || nativeRelative < .75 || nativeRelative > 1.5)
            throw new IllegalArgumentException("Invalid native assembly rate");
        return Math.min(previous, nativeRelative);
    }
}
