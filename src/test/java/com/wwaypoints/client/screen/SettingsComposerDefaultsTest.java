package com.wwaypoints.client.screen;

import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerDefaultsTest {
    @TempDir Path gameDir;
    @BeforeEach void setup() {
        ModPaths.setGameDirOverrideForTests(gameDir);
        LabelPresetStore.resetForTests();
    }
    @AfterEach void cleanup() {
        LabelPresetStore.resetForTests();
        ModPaths.setGameDirOverrideForTests(null);
    }

    @Test void specialFadeRangeRecognizesItsFactoryDefaultAndRestoresBothEndpoints() {
        ModConfig config = ConfigStorage.createDefaultConfig();
        for (var kind : HopliteAppearanceScreen.Kind.values()) {
            var factory = SettingsSpecialAppearanceModel.defaultAppearance(kind);
            var defaults = SettingsComposerDefaults.resolve(kind, true, true, null, config);
            float[] edited = {factory.labelGlobals.labelFadeStartBlocks, factory.labelGlobals.labelFadeEndBlocks};
            UiRangeSlider slider = new UiRangeSlider(0, 0, 100, 20, 0, 10, .1f, 2,
                () -> edited[0], () -> edited[1], (start, end) -> { edited[0] = start; edited[1] = end; },
                Component::empty, () -> defaults.globals().labelFadeStartBlocks, () -> defaults.globals().labelFadeEndBlocks);
            assertFalse(slider.differsFromDefault(), kind.toString());
            edited[0] += 2;
            edited[1] += 1;
            assertTrue(slider.differsFromDefault());
            slider.revertToDefault();
            assertEquals(factory.labelGlobals.labelFadeStartBlocks, edited[0]);
            assertEquals(factory.labelGlobals.labelFadeEndBlocks, edited[1]);
            assertFalse(slider.differsFromDefault());
        }
    }

    @Test void autoPickUsesThreeAndOnePointFiveInsteadOfTheGlobalRange() {
        var defaults = SettingsComposerDefaults.resolve(HopliteAppearanceScreen.Kind.AUTO_PICK,
            true, true, null, ConfigStorage.createDefaultConfig());
        assertEquals(3f, defaults.globals().labelFadeStartBlocks);
        assertEquals(1.5f, defaults.globals().labelFadeEndBlocks);
        assertEquals(IconElement.Source.CUSTOM, defaults.icon().source);
        assertEquals("autopick.png", defaults.icon().customIconFile);
    }

    @Test void specialWaypointUsesConfiguredAppearanceButSpecialEditorUsesFactory() {
        ModConfig config = ConfigStorage.createDefaultConfig();
        config.hopliteAutoPickAppearance.labelGlobals.labelFadeStartBlocks = 9f;
        config.hopliteAutoPickAppearance.labelGlobals.labelFadeEndBlocks = 4f;
        var waypoint = SettingsComposerDefaults.resolve(HopliteAppearanceScreen.Kind.AUTO_PICK, false, true, null, config);
        var editor = SettingsComposerDefaults.resolve(HopliteAppearanceScreen.Kind.AUTO_PICK, true, true, null, config);
        assertEquals(9f, waypoint.globals().labelFadeStartBlocks);
        assertEquals(4f, waypoint.globals().labelFadeEndBlocks);
        assertEquals(3f, editor.globals().labelFadeStartBlocks);
        assertEquals(1.5f, editor.globals().labelFadeEndBlocks);
        waypoint.globals().labelFadeStartBlocks = 100f;
        assertEquals(9f, config.hopliteAutoPickAppearance.labelGlobals.labelFadeStartBlocks);
    }

    @Test void presetEditorUsesOriginAndWaypointUsesItsSourcePreset() {
        LabelPreset preset = new LabelPreset("test", "Test", null, new LabelComposition(), new LabelGlobals());
        preset.globals.labelFadeStartBlocks = 8f;
        preset.globals.labelFadeEndBlocks = 4f;
        preset.originGlobals = new LabelGlobals();
        preset.originGlobals.labelFadeStartBlocks = 6f;
        preset.originGlobals.labelFadeEndBlocks = 3f;
        preset.originGlobals.labelEyeOffset = 4f;
        preset.originGlobals.centerWhenDone = false;
        preset.composition.icon = new IconElement();
        preset.composition.icon.scale = 2f;
        preset.originComposition = LabelCompositions.deepCopy(preset.composition);
        preset.originComposition.icon.scale = 1.5f;
        preset.originComposition.icon.style.opacityPercent = 80;
        var editor = SettingsComposerDefaults.resolve(null, false, false, preset, null);
        var waypoint = SettingsComposerDefaults.resolve(null, false, true, preset, null);
        assertEquals(6f, editor.globals().labelFadeStartBlocks);
        assertEquals(4f, editor.globals().labelEyeOffset);
        assertFalse(editor.globals().centerWhenDone);
        assertEquals(1.5f, editor.icon().scale);
        assertEquals(80, editor.style("icon").opacityPercent);
        assertEquals(8f, waypoint.globals().labelFadeStartBlocks);
        assertEquals(2f, waypoint.icon().scale);
    }
}
