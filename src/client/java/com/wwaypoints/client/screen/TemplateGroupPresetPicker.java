package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.ArrayList;
import net.minecraft.resources.Identifier;

/** Shared immediate group-preset selection for embedded and standalone template lists. */
final class TemplateGroupPresetPicker {
    static final Identifier ICON = CompatId.of("wwaypoints", "textures/gui/icons/settings_presets.png");
    private TemplateGroupPresetPicker() {}
    static UiDropdown<LabelPreset> create(WaypointTemplates.Template template, int x, int y, int w, int h,
                                          boolean iconOnly, Runnable changed) {
        var choices = new ArrayList<>(LabelPresetStore.visiblePresets());
        if (choices.isEmpty()) choices.addAll(LabelPresetStore.myPresets());
        var selected = LabelPresetStore.findById(template.group != null ? template.group.sourcePresetId : null);
        if (selected == null) selected = LabelPresetStore.defaultPreset();
        if (selected != null && !choices.contains(selected)) choices.add(0, selected);
        var previewWaypoints = new java.util.IdentityHashMap<LabelPreset, Waypoint>();
        var picker = new UiDropdown<LabelPreset>(x, y, w, h, choices, selected,
            p -> p != null && p.name != null && !p.name.isBlank() ? p.name : "Preset", p -> {
                if (p == null) return;
                WaypointTemplates.updateGroupSettings(template.name, withPreset(template.group, p.id));
                TemplateStructurePreview.invalidate(template);
                if (changed != null) changed.run();
            }).withActionHeader(ICON, "Group preset", iconOnly).withPreviews((graphics, preset, px, py, pw, ph, alpha) -> {
                if (preset == null) return;
                if (LabelPresetStore.isBlockOnlyPreset(preset)) {
                    PresetLibraryBlockPreviewRenderer.render(graphics, preset, px, py, pw, ph);
                    return;
                }
                var waypoint = previewWaypoints.computeIfAbsent(preset, p -> previewWaypoint(template, p));
                LabelPresetPreviewRenderer.renderWaypoint(graphics, preset.composition, preset.globals,
                    waypoint, px, py, pw, ph, 50);
            }, 88, 34);
        return picker;
    }

    static Waypoint previewWaypoint(WaypointTemplates.Template template, LabelPreset preset) {
        var preview = new WaypointTemplates.Template();
        preview.name = template.name;
        preview.group = withPreset(template.group, preset.id);
        return TemplatePreviewRenderer.templatePreviewWaypoint(preview);
    }

    static WaypointTemplates.Group withPreset(WaypointTemplates.Group source, String presetId) {
        var group = TemplateGroupAppearance.copy(source);
        group.sourcePresetId = presetId;
        group.labelComposition = null;
        group.labelGlobals = null;
        group.labelType = Waypoint.LabelType.STYLIST;
        group.displayMode = Waypoint.DisplayMode.BOTH;
        group.collapsed = true;
        group.collapsedIconId = group.iconId;
        return group;
    }
}
