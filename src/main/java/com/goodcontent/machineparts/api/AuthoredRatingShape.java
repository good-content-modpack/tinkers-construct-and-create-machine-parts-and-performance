package com.goodcontent.machineparts.api;

import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Shared output/role contract for authoring and replay of Create and Compressed Creativity ratings. */
public record AuthoredRatingShape(String property, Measure measure, Set<String> parts, Map<String,String> components,
                                  boolean cutter) {
    public void requireBindings(Set<String> bindings) {
        var expected = new HashSet<>(parts);
        expected.addAll(components.keySet());
        if (!bindings.equals(expected)) throw new IllegalArgumentException("Wrong working assembly bindings: expected " + expected);
    }

    public static AuthoredRatingShape base(String output, String function) {
        return switch (function) {
            case "machine_parts:create/cutting" -> basePart(output, "create:mechanical_drill", "head", Measure.HEAD_MINING_SPEED, true);
            case "machine_parts:create/sawing" -> basePart(output, "create:mechanical_saw", "blade", Measure.HEAD_MINING_SPEED, true);
            case "machine_parts:create/pressing" -> basePart(output, "create:mechanical_press", "working_surface", Measure.HEAD_MINING_SPEED, false);
            case "machine_parts:create/milling" -> basePart(output, "create:millstone", "working_surface", Measure.HEAD_MINING_SPEED, false);
            case "machine_parts:create/mixing" -> {
                if (output.equals("create:mechanical_mixer"))
                    yield new AuthoredRatingShape("work_rate", Measure.HANDLE_MINING_SPEED, Set.of(), Map.of("whisk", "create:whisk"), false);
                yield basePart(output, "create:whisk", "shaft", Measure.HANDLE_MINING_SPEED, false);
            }
            case "machine_parts:create/pumping" -> {
                requireOutput(output, "create:mechanical_pump");
                yield new AuthoredRatingShape("pressure", Measure.HANDLE_DURABILITY, Set.of("impeller"), Map.of(), false);
            }
            case "machine_parts:create/airflow" -> {
                if (output.equals("create:encased_fan"))
                    yield new AuthoredRatingShape("airflow", Measure.HEAD_MINING_SPEED, Set.of(), Map.of("propeller", "create:propeller"), false);
                requireOutput(output, "create:propeller");
                yield new AuthoredRatingShape("airflow", Measure.HEAD_MINING_SPEED, cardinal(), Map.of(), false);
            }
            case "machine_parts:sifter/frame" -> {
                requireOutput(output, "createsifter:andesite_mesh", "createsifter:brass_mesh", "createsifter:string_mesh", "createsifter:zinc_mesh");
                yield new AuthoredRatingShape("work_rate", Measure.HANDLE_MINING_SPEED, cardinal(), Map.of(), false);
            }
            default -> throw new IllegalArgumentException("Unsupported variant function " + function);
        };
    }

    public static AuthoredRatingShape compressed(String output, String function) {
        return switch (function) {
            case "machine_parts:compressedcreativity/blower" -> {
                requireOutput(output, "compressedcreativity:air_blower", "compressedcreativity:industrial_air_blower");
                yield new AuthoredRatingShape("airflow", null, Set.of("blade", "handle"), Map.of(), false);
            }
            case "machine_parts:compressedcreativity/mesh" -> {
                if (output.equals("compressedcreativity:mesh_empty"))
                    yield new AuthoredRatingShape("airflow", null, Set.of("blade", "handle"), Map.of(), false);
                requireOutput(output, "compressedcreativity:mesh_dense", "compressedcreativity:mesh_haunted", "compressedcreativity:mesh_woven");
                yield new AuthoredRatingShape("airflow", null, Set.of(),
                    Map.of("frame", "compressedcreativity:mesh_empty", "frame2", "compressedcreativity:mesh_empty"), false);
            }
            case "machine_parts:compressedcreativity/conversion" -> {
                requireOutput(output, "compressedcreativity:engine_rotor", "compressedcreativity:rotational_compressor",
                    "compressedcreativity:compressed_air_engine", "compressedcreativity:heater");
                yield new AuthoredRatingShape("conversion", null, Set.of("plate", "handle"), output.equals("compressedcreativity:compressed_air_engine")
                    ? Map.of("rotor", "compressedcreativity:engine_rotor") : Map.of(), false);
            }
            case "machine_parts:compressedcreativity/pressure_tube" -> {
                requireOutput(output, "compressedcreativity:bracketed_pressure_tube", "compressedcreativity:bracketed_advanced_pressure_tube",
                    "compressedcreativity:bracketed_reinforced_pressure_tube");
                yield new AuthoredRatingShape("pressure_envelope", null, Set.of("plate"), Map.of(), false);
            }
            default -> throw new IllegalArgumentException("Unsupported Compressed Creativity function " + function);
        };
    }

    public Measure measure(String role) {
        if (measure != null) return measure;
        return switch (role) {
            case "blade" -> Measure.HEAD_MINING_SPEED;
            case "plate" -> property.equals("pressure_envelope") ? Measure.HEAD_DURABILITY : Measure.HEAD_MINING_SPEED;
            case "handle" -> Measure.HANDLE_MINING_SPEED;
            default -> throw new IllegalArgumentException("Unknown Compressed Creativity part " + role);
        };
    }

    private static AuthoredRatingShape basePart(String output, String authored, String role, Measure measure, boolean cutter) {
        requireOutput(output, authored);
        return new AuthoredRatingShape("work_rate", measure, Set.of(role), Map.of(), cutter);
    }

    private static Set<String> cardinal() { return Set.of("north", "east", "south", "west"); }

    private static void requireOutput(String output, String... allowed) {
        if (!Set.of(allowed).contains(output)) throw new IllegalArgumentException("Wrong output for rating: " + output);
    }
}
