package com.goodcontent.machineparts.integration.trackwork;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.api.NumericInputs;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.recipe.RecipeUnitBootstrap;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrackworkRatingSaveTest {
    private static final String ID = "trackwork:oleo_wheel";
    @BeforeAll static void bootstrap() { RecipeUnitBootstrap.items(); }

    private static CompoundTag rated(Map<String, String> materials) {
        var stat = new NumericInputs.Stat(.25, 0);
        var numeric = new NumericInputs(TrackworkSettings.FUNCTION, Map.of("hub_suspension",
            Map.of(Measure.HANDLE_DURABILITY, stat, Measure.HANDLE_ATTACK_SPEED, stat)), Map.of());
        var holder = new CompoundTag();
        SettingsNbt.write(holder, new MachineSettings(ID, Map.of("mechanical_load", 1.25, "suspension_response", 1.25), materials, null, numeric));
        return holder;
    }

    @Test void mixedPairAndInvalidRoleLabelsCannotLoadAsActiveRatings() {
        assertNull(TrackworkSettings.read(rated(Map.of()), ID));
        assertNull(TrackworkSettings.read(rated(Map.of("other", "tconstruct:iron")), ID));
        var holder = rated(Map.of("hub_suspension", "tconstruct:iron"));
        assertNotNull(TrackworkSettings.read(holder, ID));
        var savedPair = holder.getCompound(SettingsNbt.KEY).getCompound("parts").getCompound("hub_suspension");
        var limbDurability = new CompoundTag(); limbDurability.putDouble("selected", 1); limbDurability.putDouble("reference", 1);
        var limbDraw = new CompoundTag(); limbDraw.putDouble("selected", .25); limbDraw.putDouble("reference", 0);
        savedPair.put("LIMB_DURABILITY", limbDurability);
        savedPair.put("LIMB_DRAW_SPEED", limbDraw);
        assertNull(TrackworkSettings.read(holder, ID));
    }

    @Test void nestedOnlyPlacementKeepsRestoredRatingAndExplicitBadOverrideClearsIt() {
        var snapshot = rated(Map.of("hub_suspension", "tconstruct:iron"));
        class Receiver implements TrackworkVariant {
            MachineSettings active = TrackworkSettings.read(snapshot, ID);
            public String manufacturing$outputId() { return ID; }
            public MachineSettings manufacturing$settings() { return active; }
            public void manufacturing$setSettings(MachineSettings settings) { active = settings; }
        }
        var placed = new Receiver();
        var stack = new ItemStack(Items.STONE);
        stack.addTagElement("BlockEntityTag", snapshot.copy());
        TrackworkSettings.install(placed, stack);
        assertEquals(1.25, placed.active.properties().get("mechanical_load"));
        var roundTrip = new CompoundTag();
        SettingsNbt.write(roundTrip, placed.active);
        assertEquals(placed.active, TrackworkSettings.read(roundTrip, ID));
        stack.getOrCreateTag().putString(SettingsNbt.KEY, "invalid");
        TrackworkSettings.install(placed, stack);
        assertNull(placed.active);
    }
}
