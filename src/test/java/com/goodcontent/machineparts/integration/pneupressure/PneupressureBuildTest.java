package com.goodcontent.machineparts.integration.pneupressure;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PneupressureBuildTest {
    @Test void pressureEnvelopeOnlyDecodesForTheMatchingOwnedOutput() {
        var wall = new ResourceLocation("pneumaticcraft", "pressure_chamber_wall");
        var jackhammer = new ResourceLocation("pneumaticcraft", "jackhammer");
        var otherWall = new ResourceLocation("example", "pressure_chamber_wall");
        var input = new NumericInputs("machine_parts:pneupressure/pressure", Map.of("body",
            Map.of(Measure.HEAD_DURABILITY, new NumericInputs.Stat(8, 10))), Map.of());
        var settings = new MachineSettings(wall.toString(), Map.of("pressure_envelope", .8),
            Map.of("body", "tconstruct:iron"), null, input);
        var holder = new CompoundTag(); SettingsNbt.write(holder, settings);
        var raw = holder.get(SettingsNbt.KEY);
        assertTrue(PneupressureBuild.owns(wall));
        assertFalse(PneupressureBuild.owns(jackhammer));
        assertFalse(PneupressureBuild.owns(otherWall));
        assertNotNull(PneupressureBuild.decode(raw, wall));
        assertNull(PneupressureBuild.decode(raw, jackhammer));
        assertNull(PneupressureBuild.decode(raw, otherWall));
        assertNull(PneupressureBuild.decode(null, wall));
    }
}
