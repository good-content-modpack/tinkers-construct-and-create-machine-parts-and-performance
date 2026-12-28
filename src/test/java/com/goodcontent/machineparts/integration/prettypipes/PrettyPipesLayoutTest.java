package com.goodcontent.machineparts.integration.prettypipes;

import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PrettyPipesLayoutTest {
    @BeforeAll static void bootstrap() { RecipeUnitBootstrap.items(); }

    @Test void outputDeterminesRequiredFunctionAndPredecessor() {
        String high = "prettypipes:high_speed_module", speed = "machine_parts:prettypipes/speed";
        assertTrue(PrettyPipesMechanicalRecipe.validOutput(high, speed, 4));
        assertFalse(PrettyPipesMechanicalRecipe.validOutput(high, speed, -1));
        assertFalse(PrettyPipesMechanicalRecipe.validOutput(high, "machine_parts:prettypipes/extraction", 4));
        assertTrue(PrettyPipesMechanicalRecipe.validOutput("prettypipes:pressurizer", "machine_parts:prettypipes/pressurizer", -1));
        assertFalse(PrettyPipesMechanicalRecipe.validOutput("minecraft:stone", speed, 4));
    }
}
