package com.goodcontent.machineparts.api;

import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthoredRatingShapeTest {
    private static Map<Measure,NumericInputs.Stat> stat(Measure measure) {
        return Map.of(measure,new NumericInputs.Stat(1,1));
    }

    @Test void workRateCannotLaunderForeignFunctionOrInventedBindings() {
        String pressing = "machine_parts:create/pressing", mixing = "machine_parts:create/mixing";
        var plate = new NumericInputs(pressing, Map.of("working_surface",stat(Measure.HEAD_MINING_SPEED)),Map.of());
        assertEquals(Map.of("work_rate",1d),NumericEvaluator.evaluate("create:mechanical_press",plate,null));
        assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate("create:whisk",plate,null));
        assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate("create:mechanical_press",
            new NumericInputs(pressing,Map.of("injected",stat(Measure.HEAD_MINING_SPEED)),Map.of()),null));
        assertDoesNotThrow(() -> AuthoredRatingShape.base("create:whisk",mixing).requireBindings(Set.of("shaft")));

        var whisk = new NumericInputs(mixing,Map.of(),Map.of("whisk",Map.of("work_rate",1.25)));
        assertEquals(Map.of("work_rate",1.25),NumericEvaluator.evaluate("create:mechanical_mixer",whisk,null));
        assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate("create:mechanical_mixer",
            new NumericInputs(mixing,Map.of("whisk",stat(Measure.HANDLE_MINING_SPEED)),Map.of()),null));
    }

    @Test void airflowOutputFamiliesCannotBeSwapped() {
        String mesh = "machine_parts:compressedcreativity/mesh", blower = "machine_parts:compressedcreativity/blower";
        var parts = Map.of("blade",stat(Measure.HEAD_MINING_SPEED),"handle",stat(Measure.HANDLE_MINING_SPEED));
        var rawBlower = new NumericInputs(blower,parts,Map.of());
        var frames = new NumericInputs(mesh,Map.of(),Map.of("frame",Map.of("airflow",.8),"frame2",Map.of("baseline",1d)));
        assertEquals(Map.of("airflow",1d),NumericEvaluator.evaluate("compressedcreativity:air_blower",rawBlower,null));
        assertEquals(Map.of("airflow",.8),NumericEvaluator.evaluate("compressedcreativity:mesh_woven",frames,null));
        assertDoesNotThrow(() -> AuthoredRatingShape.compressed("compressedcreativity:mesh_empty",mesh).requireBindings(parts.keySet()));
        assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate("compressedcreativity:mesh_woven",rawBlower,null));
        assertThrows(IllegalArgumentException.class, () -> NumericEvaluator.evaluate("compressedcreativity:air_blower",frames,null));
        assertThrows(IllegalArgumentException.class, () ->
            AuthoredRatingShape.compressed("compressedcreativity:mesh_woven",mesh).requireBindings(parts.keySet()));
    }
}
