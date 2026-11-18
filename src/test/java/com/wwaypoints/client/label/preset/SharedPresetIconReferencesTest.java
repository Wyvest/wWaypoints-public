package com.wwaypoints.client.label.preset;

import com.google.gson.JsonObject;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.compose.IconElement;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SharedPresetIconReferencesTest {
    private static final String DELIVERY = "00112233445566778899aabbccddeeff";
    @TempDir Path root;

    @AfterEach void cleanup() {
        LabelPresetStore.resetForTests();
        ModPaths.setGameDirOverrideForTests(null);
    }

    @Test void sendsFilenamesEvenWhenTheSenderDoesNotHaveTheImages() {
        profile("sender");
        JsonObject snapshot = SharedPresetSnapshot.capture(customPreset());
        assertFalse(snapshot.has("customIcons"));
        var preview = SharedPresetSnapshot.preview(snapshot);
        assertEquals("same.png", preview.composition.icon.customIconFile);
        assertEquals("reset.gif", preview.originComposition.icon.customIconFile);
    }

    @Test void importsWithoutCreatingImagesOrReplacingMatchingLocalFiles() throws Exception {
        profile("sender");
        JsonObject snapshot = SharedPresetSnapshot.capture(customPreset());
        profile("recipient");
        var installed = SharedPresetSnapshot.install(snapshot, "Receiver", DELIVERY);
        assertEquals("same.png", installed.composition.icon.customIconFile);
        assertFalse(Files.exists(ModPaths.customIconsDir().resolve("same.png")));

        Files.createDirectories(ModPaths.customIconsDir());
        Path local = ModPaths.customIconsDir().resolve("same.png");
        byte[] contents = {3, 9, 1};
        Files.write(local, contents);
        assertEquals(installed.id, SharedPresetSnapshot.install(snapshot, "Receiver", DELIVERY).id);
        assertArrayEquals(contents, Files.readAllBytes(local));
    }

    @Test void stripsLegacyBundlesAndRejectsPathsAsFilenames() {
        profile("sender");
        var snapshot = SharedPresetSnapshot.capture(customPreset());
        var legacyBundle = new JsonObject();
        legacyBundle.addProperty("same.png", "Untrusted data");
        snapshot.add("customIcons", legacyBundle);
        assertFalse(SharedPresetSnapshot.forSend(snapshot).has("customIcons"));
        assertEquals("same.png", SharedPresetSnapshot.preview(snapshot).composition.icon.customIconFile);
        snapshot.getAsJsonObject("originComposition").getAsJsonObject("icon")
            .addProperty("customIconFile", "../outside.png");
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.preview(snapshot));
    }

    private void profile(String name) {
        ModPaths.setGameDirOverrideForTests(root.resolve(name));
        LabelPresetStore.resetForTests();
    }

    private static LabelPreset customPreset() {
        LabelPreset preset = LabelPresetStore.createDefaultTextPreset("Shared icon");
        preset.composition.icon = icon("same.png");
        preset.originComposition = new com.wwaypoints.client.label.compose.LabelComposition();
        preset.originComposition.icon = icon("reset.gif");
        return preset;
    }

    private static IconElement icon(String filename) {
        IconElement icon = new IconElement();
        icon.source = IconElement.Source.CUSTOM;
        icon.customIconFile = filename;
        return icon;
    }
}
