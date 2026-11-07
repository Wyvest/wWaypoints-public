package com.wwaypoints.client.label.preset;

import com.google.gson.*;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.compose.IconElement;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SharedPresetImagesTest {
    @TempDir Path root;
    @AfterEach void cleanup() { LabelPresetStore.resetForTests(); ModPaths.setGameDirOverrideForTests(null); }
    private void profile(String name) { ModPaths.setGameDirOverrideForTests(root.resolve(name)); LabelPresetStore.resetForTests(); }
    private LabelPreset custom(String name, int rgb) throws Exception {
        LabelPreset preset = LabelPresetStore.createDefaultTextPreset(name);
        preset.composition.icon = new IconElement();
        preset.composition.icon.source = IconElement.Source.CUSTOM;
        preset.composition.icon.customIconFile = "same.png";
        Files.createDirectories(ModPaths.customIconsDir());
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) image.setRGB(x, y, 0xff000000 | rgb);
        ImageIO.write(image, "png", ModPaths.customIconsDir().resolve("same.png").toFile());
        return preset;
    }
    @Test void originalPngRoundTripsUnderContentAddressWithoutReplacingSameNamedLocalImage() throws Exception {
        profile("sender");
        LabelPreset sender = custom("Shared custom", 0x13579b);
        byte[] original = Files.readAllBytes(ModPaths.customIconsDir().resolve("same.png"));
        JsonObject snapshot = SharedPresetSnapshot.capture(sender);
        assertEquals(1, snapshot.getAsJsonObject("customIcons").size());
        profile("recipient");
        LabelPreset local = custom("Local custom", 0x987654);
        byte[] existing = Files.readAllBytes(ModPaths.customIconsDir().resolve("same.png"));
        String localId = local.id;
        LabelPreset imported = SharedPresetSnapshot.install(snapshot, "Receiver", "00112233445566778899aabbccddeeff");
        assertTrue(imported.composition.icon.customIconFile.matches("shared-[a-f0-9]{64}\\.png"));
        assertArrayEquals(original, Files.readAllBytes(ModPaths.customIconsDir().resolve(imported.composition.icon.customIconFile)));
        assertArrayEquals(existing, Files.readAllBytes(ModPaths.customIconsDir().resolve("same.png")));
        assertEquals(localId, LabelPresetStore.findById(localId).id);
        assertEquals("same.png", LabelPresetStore.findById(localId).composition.icon.customIconFile);
    }
    @Test void differingImagesWithSameOriginalNameHaveDifferentDestinations() throws Exception {
        profile("sender");
        JsonObject first = SharedPresetSnapshot.capture(custom("First", 0x123456));
        JsonObject second = SharedPresetSnapshot.capture(custom("Second", 0x654321));
        profile("recipient");
        LabelPreset a = SharedPresetSnapshot.install(first, "Receiver", "00112233445566778899aabbccddeeff");
        LabelPreset b = SharedPresetSnapshot.install(second, "Receiver", "112233445566778899aabbccddeeff00");
        assertNotEquals(a.composition.icon.customIconFile, b.composition.icon.customIconFile);
        assertTrue(Files.isRegularFile(ModPaths.customIconsDir().resolve(a.composition.icon.customIconFile)));
        assertTrue(Files.isRegularFile(ModPaths.customIconsDir().resolve(b.composition.icon.customIconFile)));
    }
    @Test void occupiedContentAddressIsNeverOverwrittenOrAcknowledged() throws Exception {
        profile("sender");
        JsonObject snapshot = SharedPresetSnapshot.capture(custom("Collision", 0x123456));
        String name = snapshot.getAsJsonObject("customIcons").keySet().iterator().next();
        profile("recipient");
        LabelPresetStore.ensureLoaded();
        int before = LabelPresetStore.myPresets().size();
        Files.createDirectories(ModPaths.customIconsDir());
        Path occupied = ModPaths.customIconsDir().resolve(name);
        Files.write(occupied, new byte[]{9, 8, 7});
        assertThrows(java.io.IOException.class, () -> SharedPresetSnapshot.install(snapshot, "Receiver", "00112233445566778899aabbccddeeff"));
        assertArrayEquals(new byte[]{9, 8, 7}, Files.readAllBytes(occupied));
        assertEquals(before, LabelPresetStore.myPresets().size());
    }
    @Test void corruptMissingOversizeAndUnreferencedImagesFailBeforePresetMutation() throws Exception {
        profile("sender");
        JsonObject snapshot = SharedPresetSnapshot.capture(custom("Safe", 0x123456));
        String name = snapshot.getAsJsonObject("customIcons").keySet().iterator().next();
        snapshot.getAsJsonObject("customIcons").addProperty(name, java.util.Base64.getEncoder().encodeToString(new byte[]{1,2,3}));
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.preview(snapshot));
        JsonObject valid = SharedPresetSnapshot.capture(custom("Valid", 0x456789));
        valid.getAsJsonObject("composition").getAsJsonObject("icon").addProperty("customIconFile", "../../escape.png");
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.preview(valid));
        Files.write(ModPaths.customIconsDir().resolve("same.png"), new byte[41 * 1024]);
        LabelPreset oversized = LabelPresetStore.myPresets().stream().filter(item -> "Valid".equals(item.name)).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.capture(oversized));
    }
}
