package com.goodcontent.machineparts;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Only the Lineage pack opts in. Recolour installed textures in memory, never bundle upstream pixels. */
@Mod.EventBusSubscriber(modid = "machine_parts", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WorkshopTextures extends AbstractPackResources {
    private final Map<ResourceLocation, byte[]> images;
    private static final byte[] META = "{\"pack\":{\"pack_format\":15,\"description\":\"Workshop metals\"}}".getBytes(StandardCharsets.UTF_8);

    private WorkshopTextures(String id, Map<ResourceLocation, byte[]> images) {
        super(id, true);
        this.images = images;
    }

    @SubscribeEvent
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path config = FMLPaths.GAMEDIR.get().resolve("kubejs/config/workshop_textures.json");
        var images = loadOverrides(config, id -> {
            var file = ModList.get().getModFileById(id.getNamespace());
            return file == null ? null : file.getFile().findResource("assets", id.getNamespace(), id.getPath());
        });
        if (images.isEmpty()) return;
        LogUtils.getLogger().info("Workshop metals: prepared {} client resources", images.size());
        event.addRepositorySource(output -> output.accept(Pack.readMetaAndCreate("machine_parts:metals",
                Component.literal("Workshop metals"), true, id -> new WorkshopTextures(id, images),
                PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN)));
    }

    static Map<ResourceLocation, byte[]> loadOverrides(Path config, Function<ResourceLocation, Path> locate) {
        JsonObject manifest;
        try {
            if (!Files.isRegularFile(config)) return Map.of();
            try (var reader = Files.newBufferedReader(config)) {
                manifest = GsonHelper.parse(reader);
            }
        } catch (IOException | RuntimeException invalid) {
            LogUtils.getLogger().warn("Ignoring workshop texture manifest {}: {}", config, invalid.getMessage());
            return Map.of();
        }
        if (manifest == null) return Map.of();
        Map<ResourceLocation, byte[]> images = new HashMap<>();
        for (var group : manifest.entrySet()) {
            if (!group.getValue().isJsonObject()) {
                LogUtils.getLogger().warn("Ignoring non-object workshop texture group {}", group.getKey());
                continue;
            }
            for (var entry : group.getValue().getAsJsonObject().entrySet()) {
                try {
                    ResourceLocation id = new ResourceLocation(group.getKey(), "textures/" + entry.getKey() + ".png");
                    if (id.getPath().contains("..")) throw new IllegalArgumentException("Invalid texture path");
                    if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString())
                        throw new IllegalArgumentException("Expected a tint name");
                    var path = locate.apply(id);
                    if (path == null) continue; // Optional source mod not installed.
                    addOverride(images, id, path, entry.getValue().getAsString());
                } catch (IOException | RuntimeException invalid) {
                    LogUtils.getLogger().warn("Ignoring workshop texture {}:{}: {}",
                        group.getKey(), entry.getKey(), invalid.getMessage());
                }
            }
        }
        return Map.copyOf(images);
    }

    private static void addOverride(Map<ResourceLocation, byte[]> images, ResourceLocation id, Path path, String metal) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("Missing source image");
        var png = new ByteArrayOutputStream();
        try (var input = Files.newInputStream(path)) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) throw new IOException("Invalid source image");
            var tinted = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                tinted.setRGB(x, y, tint(image.getRGB(x, y), metal));
            }
            if (!ImageIO.write(tinted, "png", png)) throw new IOException("No PNG writer available");
        }
        // Publish the image and its animation metadata together, or fall back to the original pair.
        var metadata = path.resolveSibling(path.getFileName() + ".mcmeta");
        byte[] metadataBytes = Files.isRegularFile(metadata) ? Files.readAllBytes(metadata) : null;
        images.put(id, png.toByteArray());
        if (metadataBytes != null) images.put(id.withSuffix(".mcmeta"), metadataBytes);
    }

    static int tint(int argb, String metal) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        int spread = Math.max(r, Math.max(g,b)) - Math.min(r, Math.min(g,b));
        // Keep straps, painted panels, magical accents and the black silhouette.
        if (argb >>> 24 == 0 || spread > (metal.equals("dragonbronze") ? 68 : 35)) return argb;
        int light = (r * 3 + g * 6 + b) / 10;
        if (light < 14) return argb;
        int middle = switch (metal) {
            case "brass" -> 0xdca536;
            case "black_bronze" -> 0x815036;
            case "dragonbronze" -> 0xb46432;
            default -> 0xc87a3f;
        };
        int low = light < 160 ? 0x251612 : middle;
        int high = light < 160 ? middle : metal.equals("brass") ? 0xfff5bd : 0xffe7bc;
        int weight = light < 160 ? (light - 14) * 255 / 146 : (light - 160) * 255 / 95;
        int result = argb & 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            result |= (((low >> shift & 255) * (255 - weight) + (high >> shift & 255) * weight) / 255) << shift;
        }
        return result;
    }

    @Override public IoSupplier<InputStream> getRootResource(String... path) {
        return path.length == 1 && path[0].equals("pack.mcmeta") ? () -> new ByteArrayInputStream(META) : null;
    }
    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        byte[] bytes = images.get(id);
        return type == PackType.CLIENT_RESOURCES && bytes != null ? () -> new ByteArrayInputStream(bytes) : null;
    }
    @Override public void listResources(PackType type, String namespace, String prefix, ResourceOutput out) {
        if (type != PackType.CLIENT_RESOURCES) return;
        images.forEach((id, bytes) -> {
            if (id.getNamespace().equals(namespace) && id.getPath().startsWith(prefix + "/"))
                out.accept(id, () -> new ByteArrayInputStream(bytes));
        });
    }
    @Override public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? images.keySet().stream().map(ResourceLocation::getNamespace).collect(Collectors.toSet()) : Set.of();
    }
    @Override public void close() {}
}
