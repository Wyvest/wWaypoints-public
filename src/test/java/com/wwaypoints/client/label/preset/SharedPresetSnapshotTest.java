package com.wwaypoints.client.label.preset;

import com.google.gson.*;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.IconElement;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SharedPresetSnapshotTest {
    @TempDir Path gameDir;
    @BeforeEach void setup() { ModPaths.setGameDirOverrideForTests(gameDir); LabelPresetStore.resetForTests(); }
    @AfterEach void cleanup() { LabelPresetStore.resetForTests(); ModPaths.setGameDirOverrideForTests(null); }

    @Test void snapshotKeepsBlockPropertiesGlobalsAndColorButDropsIdentity() {
        LabelPreset preset = LabelPresetStore.createDefaultTextPreset("Sender preset");
        preset.blockThroughWalls = true;
        preset.fillOpacityPercent = 42;
        preset.outlineThickness = 2.5f;
        preset.colorRule = ModConfig.DefaultColorRule.FIXED;
        preset.fixedColorRgb = 0x13579B;
        preset.originColorRule = ModConfig.DefaultColorRule.RANDOM;
        JsonObject snapshot = SharedPresetSnapshot.capture(preset);
        assertFalse(snapshot.has("id"));
        LabelPreset copy = SharedPresetSnapshot.preview(snapshot);
        assertNull(copy.id);
        assertEquals(preset.composition.text.scale, copy.composition.text.scale);
        assertEquals(42, copy.fillOpacityPercent);
        assertEquals(2.5f, copy.outlineThickness);
        assertTrue(copy.blockThroughWalls);
        assertEquals(0x13579B, copy.fixedColorRgb);
        assertEquals(preset.originColorRule, copy.originColorRule);
    }

    @Test void identicalExistingIsReusedAndUnrelatedCustomPresetDoesNotBlock() throws Exception {
        LabelPreset custom = LabelPresetStore.createDefaultTextPreset("Custom");
        custom.composition.icon = new IconElement();
        custom.composition.icon.source = IconElement.Source.CUSTOM;
        custom.composition.icon.customIconFile = "own.png";
        LabelPreset normal = LabelPresetStore.createDefaultTextPreset("Existing");
        LabelPresetStore.save();
        int count = LabelPresetStore.myPresets().size();
        assertSame(normal, SharedPresetSnapshot.install(SharedPresetSnapshot.capture(normal), "Receiver", UUID.randomUUID().toString()));
        assertEquals(count, LabelPresetStore.myPresets().size());
        assertEquals("own.png", custom.composition.icon.customIconFile);
    }

    @Test void acceptanceNeverOverwritesLocalIdAndRetrySurvivesReload() throws Exception {
        LabelPreset sender = LabelPresetStore.createDefaultTextPreset("Same name");
        JsonObject snapshot = SharedPresetSnapshot.capture(sender);
        snapshot.addProperty("id", sender.id);
        snapshot.addProperty("name", "Incoming");
        snapshot.getAsJsonObject("composition").getAsJsonObject("text").addProperty("scale", 3);
        String delivery = UUID.randomUUID().toString();
        String oldId = sender.id;
        int count = LabelPresetStore.myPresets().size();
        LabelPreset imported = SharedPresetSnapshot.install(snapshot, "Receiver", delivery);
        assertNotEquals(oldId, imported.id);
        assertEquals("Same name", LabelPresetStore.findById(oldId).name);
        assertEquals(count + 1, LabelPresetStore.myPresets().size());
        String receivedId = imported.id;
        LabelPresetStore.resetForTests();
        assertEquals(receivedId, SharedPresetSnapshot.install(snapshot, "Receiver", delivery).id);
        assertEquals(count + 1, LabelPresetStore.myPresets().size());
    }

    @Test void failedSaveIsNotAcknowledgedAndRetrySavesSameReceiptIdentity() throws Exception {
        LabelPreset sender = LabelPresetStore.createDefaultTextPreset("Source");
        JsonObject snapshot = SharedPresetSnapshot.capture(sender);
        snapshot.addProperty("name", "Incoming after disk repair");
        Path file = ModPaths.configDir().resolve("wwaypoints_label_presets.json");
        Path preserved = file.resolveSibling("preserved.json");
        java.nio.file.Files.move(file, preserved);
        java.nio.file.Files.createDirectory(file);
        java.nio.file.Files.writeString(file.resolve("blocking-sentinel"), "Keep directory nonempty so replacement fails on all filesystems.");
        String delivery = UUID.randomUUID().toString();
        int before = LabelPresetStore.myPresets().size();
        assertThrows(Exception.class, () -> SharedPresetSnapshot.install(snapshot, "Receiver", delivery));
        assertEquals(before + 1, LabelPresetStore.myPresets().size());
        java.nio.file.Files.delete(file.resolve("blocking-sentinel"));
        java.nio.file.Files.delete(file);
        java.nio.file.Files.move(preserved, file);
        LabelPreset repaired = SharedPresetSnapshot.install(snapshot, "Receiver", delivery);
        LabelPresetStore.resetForTests();
        assertNotNull(LabelPresetStore.findById(repaired.id));
        assertEquals(before + 1, LabelPresetStore.myPresets().size());
    }

    @Test void malformedAndNonportableSnapshotsFailBeforeMutation() {
        LabelPreset preset = LabelPresetStore.createDefaultTextPreset("Safe");
        JsonObject snapshot = SharedPresetSnapshot.capture(preset);
        snapshot.getAsJsonObject("composition").addProperty("groupOffsetX", Double.POSITIVE_INFINITY);
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.preview(snapshot));
        JsonObject deep = new JsonObject();
        JsonObject cursor = deep;
        for (int i = 0; i < 18; i++) { JsonObject next = new JsonObject(); cursor.add("nested", next); cursor = next; }
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.validate(deep));
        preset.composition.icon = new IconElement();
        preset.composition.icon.source = IconElement.Source.CUSTOM;
        preset.composition.icon.customIconFile = "../outside.png";
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.capture(preset));
    }
}
