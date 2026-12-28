package com.goodcontent.machineparts.integration.compressed;

import com.goodcontent.machineparts.persistence.BoundedNbt;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import java.util.Objects;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Runtime helpers must remain outside Mixin's reserved transformation namespace. */
public final class CompressedBlowerRates {
    private static final Set<String> MESHES = Set.of("compressedcreativity:mesh_dense", "compressedcreativity:mesh_haunted",
        "compressedcreativity:mesh_woven", "compressedcreativity:incomplete_mesh_splashing",
        "compressedcreativity:mesh_splashing", "compressedcreativity:mesh_splashing_frozen");
    private CompressedBlowerRates() {}
    public interface MeshAccess {
        ItemStack manufacturing$getInstalledMesh();
        void manufacturing$setInstalledMesh(ItemStack stack);
        MeshCache manufacturing$meshCache();
    }

    public static double rate(Object block) {
        var variant = CompressedVariant.get(block);
        double body = variant == null ? 1 : variant.property("airflow");
        if (!(block instanceof MeshAccess mesh)) return body;
        ItemStack stack = mesh.manufacturing$getInstalledMesh();
        if (stack.isEmpty()) return body;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return rateWithMesh(body, String.valueOf(id), stack.getTag(), mesh.manufacturing$meshCache());
    }

    static double rateWithMesh(double blower, String id, CompoundTag tag, MeshCache cache) {
        return Math.min(blower, MESHES.contains(id) ? cache.screenRate(id, tag) : 1);
    }

    /** Cache only the bounded settings payload, not a mutable stack or unrelated model data. */
    public static final class MeshCache {
        private String previousId;
        private Tag previousSettings;
        private double screen;

        double screenRate(String id, CompoundTag holder) {
            Tag raw = holder == null ? null : holder.get(SettingsNbt.KEY);
            if (id.equals(previousId) && Objects.equals(raw, previousSettings)) return screen;
            previousSettings = BoundedNbt.copyOrNull(raw);
            previousId = id;
            var settings = previousSettings == null ? null : SettingsNbt.read(holder, id);
            screen = settings != null && settings.properties().keySet().equals(Set.of("airflow"))
                ? settings.properties().get("airflow") : 1;
            if (!Double.isFinite(screen) || screen < .75 || screen > 1.5) screen = 1;
            return screen;
        }
    }
}
