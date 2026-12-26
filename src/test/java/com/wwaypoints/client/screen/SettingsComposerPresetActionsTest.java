package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerPresetActionsTest {
    @Test
    void onlyAUsableChangedNameIsSavedWhenARenameIsCommitted() {
        assertEquals("Base", SettingsComposerPresetActions.changedPresetName("  Base ", "Old"));
        assertNull(SettingsComposerPresetActions.changedPresetName("Old", "Old"));
        assertNull(SettingsComposerPresetActions.changedPresetName("   ", "Old"));
        assertNull(SettingsComposerPresetActions.changedPresetName(null, "Old"));
    }

    @Test
    void specialPresetRestoreIgnoresEditorBookkeepingButDetectsStyleChanges() {
        for (HopliteAppearanceScreen.Kind kind : HopliteAppearanceScreen.Kind.values()) {
            ModConfig.HopliteAppearance defaults = SettingsSpecialAppearanceModel.defaultAppearance(kind);
            LabelComposition edited = LabelCompositions.deepCopy(defaults.labelComposition);
            for (String layer : new String[]{"icon", "text", "distance", "shape"}) {
                if (!edited.layerOrder.contains(layer)) edited.layerOrder.add(layer);
            }
            Waypoint waypoint = new Waypoint("restore-test", BlockPos.ZERO, "Preview", 0xFFFFFF,
                "minecraft:grass_block", false, Waypoint.Type.NORMAL);
            waypoint.setLabelComposition(edited);
            waypoint.setLabelGlobals(LabelGlobals.copy(defaults.labelGlobals));

            assertRestoreActive(false, waypoint, kind, defaults);
            edited.groupOffsetX += 1;
            assertRestoreActive(true, waypoint, kind, defaults);
            edited.groupOffsetX -= 1;
            assertRestoreActive(false, waypoint, kind, defaults);
            waypoint.getLabelGlobals().labelFadeStartBlocks += 1;
            assertRestoreActive(true, waypoint, kind, defaults);
        }
    }

    @Test
    void togglingTextBackOffDoesNotCustomizeSpecialPresets() {
        for (var kind : HopliteAppearanceScreen.Kind.values()) {
            var defaults = SettingsSpecialAppearanceModel.defaultAppearance(kind);
            var edited = LabelCompositions.deepCopy(defaults.labelComposition);
            var waypoint = new Waypoint("toggle-test", BlockPos.ZERO, "Preview", 0xFFFFFF,
                "minecraft:grass_block", false, Waypoint.Type.NORMAL);
            waypoint.setLabelComposition(edited);
            waypoint.setLabelGlobals(LabelGlobals.copy(defaults.labelGlobals));
            edited.layerOrder.add("text");
            edited.text.visible = true;
            // Enabling an unpositioned layer normalizes against the group origin.
            edited.text.offsetX = -edited.groupOffsetX;
            edited.text.offsetY = -edited.groupOffsetY;
            assertRestoreActive(true, waypoint, kind, defaults);
            edited.text.visible = false;
            assertRestoreActive(false, waypoint, kind, defaults);
            assertTrue(SettingsComposerPresetActions.detachedWaypointMatchesPreset(
                waypoint, kind, defaults.labelComposition, defaults.labelGlobals));
            edited.text.scale = 2;
            assertRestoreActive(true, waypoint, kind, defaults);
        }
    }

    private static void assertRestoreActive(boolean expected, Waypoint waypoint,
        HopliteAppearanceScreen.Kind kind, ModConfig.HopliteAppearance defaults) {
        boolean matches = SettingsComposerPresetActions.detachedWaypointMatchesPresetIgnoringSourcedFields(
            waypoint, kind, defaults.labelComposition, defaults.labelGlobals);
        var state = SettingsComposerPresetActions.actionState(
            true, false, true, waypoint, null, !matches, false, false, false);
        assertEquals(expected, state.resetActive(), kind.name());
        assertFalse(state.applyActive());
    }
}
