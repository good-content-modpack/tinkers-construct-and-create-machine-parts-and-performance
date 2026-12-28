package com.goodcontent.machineparts;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WorkshopTexturesTest {
    @TempDir Path dir;

    @Test void malformedOptionalManifestDoesNotRegisterAnyOverrides() throws Exception {
        var config = dir.resolve("workshop_textures.json");
        assertTrue(WorkshopTextures.loadOverrides(config, id -> fail("No manifest")).isEmpty());
        for (String malformed : new String[] {"{\"test\":", "[]", "null"}) {
            Files.writeString(config, malformed);
            assertTrue(WorkshopTextures.loadOverrides(config, id -> fail("Malformed manifest")).isEmpty(), malformed);
        }
    }

    @Test void indexedGraySourceIsTintedWithoutLosingTransparency() throws Exception {
        byte[] levels = {0, (byte) 128};
        var palette = new java.awt.image.IndexColorModel(1, 2, levels, levels, levels, 0);
        var indexed = new BufferedImage(2, 1, BufferedImage.TYPE_BYTE_BINARY, palette);
        indexed.getRaster().setSample(1, 0, 0, 1);
        var source = dir.resolve("indexed.png");
        assertTrue(ImageIO.write(indexed, "png", source.toFile()));
        var manifest = Files.writeString(dir.resolve("workshop_textures.json"), "{\"test\": {\"indexed\": \"brass\"}}");
        var images = WorkshopTextures.loadOverrides(manifest, id -> source);
        var tinted = ImageIO.read(new ByteArrayInputStream(images.get(new ResourceLocation("test", "textures/indexed.png"))));
        assertEquals(0, tinted.getRGB(0, 0) >>> 24);
        assertEquals(WorkshopTextures.tint(0xff808080, "brass"), tinted.getRGB(1, 0));
    }

    @Test void badGroupsAndAssetsDoNotHideValidTextureOrItsMetadata() throws Exception {
        var config = Files.writeString(dir.resolve("workshop_textures.json"), """
            {"bad_group":[], "test":{"bad_tint":{}, "../escape":"brass", "corrupt":"brass", "good":"brass", "missing":"brass"}}
            """);
        var good = new ResourceLocation("test", "textures/good.png");
        var original = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        int gray = 0xff808080;
        original.setRGB(0, 0, gray);
        var imagePath = dir.resolve("good.png");
        assertTrue(ImageIO.write(original, "png", imagePath.toFile()));
        var metadata = Files.writeString(dir.resolve("good.png.mcmeta"), "{\"animation\":{\"frametime\":2}}");
        var corrupt = Files.writeString(dir.resolve("corrupt.png"), "not a PNG");

        var images = WorkshopTextures.loadOverrides(config, id -> switch (id.getPath()) {
            case "textures/good.png" -> imagePath;
            case "textures/corrupt.png" -> corrupt;
            case "textures/missing.png" -> dir.resolve("missing.png");
            default -> fail("Invalid manifest entry reached the source lookup: " + id);
        });
        var metadataId = good.withSuffix(".mcmeta");
        assertEquals(Set.of(good, metadataId), images.keySet());
        assertArrayEquals(Files.readAllBytes(metadata), images.get(metadataId));
        var tinted = ImageIO.read(new ByteArrayInputStream(images.get(good)));
        assertEquals(WorkshopTextures.tint(gray, "brass"), tinted.getRGB(0, 0));
        assertNotEquals(gray, tinted.getRGB(0, 0));
    }
}
