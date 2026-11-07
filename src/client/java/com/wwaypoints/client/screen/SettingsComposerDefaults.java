package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

/** The same source baseline used by each editor's preset restore action. */
record SettingsComposerDefaults(LabelGlobals globals, LabelComposition composition) {
    static SettingsComposerDefaults forScreen(SettingsScreen screen) {
        HopliteAppearanceScreen.Kind specialKind = screen.detachedSpecialWaypointKind();
        LabelPreset preset = screen.activeLabelPreset;
        if (screen.detachedStylistActive() && specialKind == null) {
            var waypoint = screen.detachedStylistWaypoint;
            preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
        }
        return resolve(specialKind, screen.specialStylistActive(), screen.detachedStylistActive(),
            preset, WaypointsClient.getConfig());
    }

    static SettingsComposerDefaults resolve(HopliteAppearanceScreen.Kind specialKind, boolean specialEditor,
        boolean detached, LabelPreset preset, ModConfig config) {
        LabelGlobals globals;
        LabelComposition composition;
        if (specialKind != null) {
            var appearance = SettingsSpecialAppearanceModel.appearance(specialKind, config);
            globals = SettingsSpecialAppearanceModel.presetGlobals(specialKind, specialEditor, appearance, config);
            composition = SettingsSpecialAppearanceModel.presetComposition(specialKind, specialEditor, appearance, config);
        } else if (preset != null) {
            globals = detached ? LabelGlobals.copy(preset.globals) : LabelPresetStore.originGlobalsForPreset(preset);
            composition = detached ? LabelCompositions.deepCopy(preset.composition) : LabelPresetStore.originCompositionForPreset(preset);
        } else {
            globals = null;
            composition = null;
        }
        if (globals == null) globals = LabelGlobals.fromConfig(SettingsDefaults.CONFIG);
        if (globals.labelFadeStartBlocks == null) globals.labelFadeStartBlocks = SettingsDefaults.CONFIG.labelFadeStartBlocks;
        if (globals.labelFadeEndBlocks == null) globals.labelFadeEndBlocks = SettingsDefaults.CONFIG.labelFadeEndBlocks;
        return new SettingsComposerDefaults(globals, composition);
    }

    IconElement icon() { return composition != null && composition.icon != null ? composition.icon : new IconElement(); }
    ShapeElement shape() { return composition != null && composition.shape != null ? composition.shape : new ShapeElement(); }
    DistanceElement distance() { return composition != null && composition.distance != null ? composition.distance : new DistanceElement(); }
    Object element(String kind) {
        return switch (kind) {
            case "icon" -> icon();
            case "shape" -> shape();
            case "distance" -> distance();
            default -> composition != null && composition.text != null ? composition.text : new TextElement();
        };
    }
    ElementStyle style(String kind) { return SettingsComposerElementModel.style(element(kind)); }
}
