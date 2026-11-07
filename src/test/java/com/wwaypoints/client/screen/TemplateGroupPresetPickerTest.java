package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemplateGroupPresetPickerTest {
    @Test void choosingPresetReplacesCapturedLabelStyleAndPreservesUnrelatedAppearance() {
        var source = new WaypointTemplates.Group();
        source.sourcePresetId = "old";
        source.iconId = "minecraft:stone";
        source.colorRgb = 0xAABBCC;
        source.locked = true;
        source.fillOpacityPercentOverride = 30;
        source.labelComposition = new LabelComposition();
        source.labelGlobals = new LabelGlobals();
        var updated = TemplateGroupPresetPicker.withPreset(source, "new");
        assertEquals("new", updated.sourcePresetId);
        assertNull(updated.labelComposition);
        assertNull(updated.labelGlobals);
        assertEquals(source.iconId, updated.iconId);
        assertEquals(source.colorRgb, updated.colorRgb);
        assertEquals(30, updated.fillOpacityPercentOverride);
        assertTrue(updated.locked);
        assertTrue(updated.collapsed);
        assertEquals(Waypoint.LabelType.STYLIST, updated.labelType);
        assertEquals("old", source.sourcePresetId);
        assertNotNull(source.labelComposition);
    }
    @Test void optionSampleUsesTheActualGroupNameColorAndIconWithoutChangingIt() {
        var template = new WaypointTemplates.Template();
        template.name = "Trap";
        template.group = new WaypointTemplates.Group();
        template.group.colorRgb = 0x00FF00;
        template.group.hueDeg = 120;
        template.group.saturation = 1;
        template.group.value = 1;
        template.group.iconId = "minecraft:diamond";
        template.group.sourcePresetId = "original";
        var preset = new com.wwaypoints.client.label.preset.LabelPreset();
        preset.id = "option";
        var sample = TemplateGroupPresetPicker.previewWaypoint(template, preset);
        assertEquals("Trap", sample.getName());
        assertEquals(0x00FF00, sample.getColor());
        assertEquals("minecraft:diamond", sample.getIconId());
        assertEquals("option", sample.getSourcePresetId());
        assertEquals("original", template.group.sourcePresetId);
    }
}
