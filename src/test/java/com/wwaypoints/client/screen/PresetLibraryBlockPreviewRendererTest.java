package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.label.preset.LabelPreset;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PresetLibraryBlockPreviewRendererTest {
    @Test void inheritsWorldHighlightDefaultsAndUsesUncappedOpacity() {
        var config = new ModConfig();
        config.fillOpacityPercent = 80;
        config.outlineOpacityPercent = 40;
        config.outlineThickness = 4.5F;
        var preset = new LabelPreset();
        var style = PresetLibraryBlockPreviewRenderer.style(preset, config);
        assertEquals(PercentAlpha.toAlpha(80, 64), style.fill() >>> 24);
        assertEquals(PercentAlpha.toAlpha(40, 255), style.outline() >>> 24);
        assertEquals(4.5F, style.thickness());
        config.fillOpacityPercent = -1;
        assertEquals(64, PresetLibraryBlockPreviewRenderer.style(preset, config).fill() >>> 24);
    }

    @Test void livePresetEditsOverrideDefaultsIncludingZeroThicknessAndFixedColor() {
        var config = new ModConfig();
        var preset = new LabelPreset();
        preset.fillOpacityPercent = 100;
        preset.outlineOpacityPercent = 0;
        preset.outlineThickness = 0F;
        preset.colorRule = ModConfig.DefaultColorRule.FIXED;
        preset.fixedColorRgb = 0x33AA66;
        var style = PresetLibraryBlockPreviewRenderer.style(preset, config);
        assertEquals(0xFF33AA66, style.fill());
        assertEquals(0x0033AA66, style.outline());
        assertEquals(0F, style.thickness());
        preset.outlineThickness = 10F;
        assertEquals(10F, PresetLibraryBlockPreviewRenderer.style(preset, config).thickness());
    }

    @Test void preservesNativePixelWidthsAcrossMenuScales() {
        assertEquals(2F, PresetLibraryBlockPreviewRenderer.logicalLineWidth(2F, 1F));
        assertEquals(1F, PresetLibraryBlockPreviewRenderer.logicalLineWidth(2F, 2F));
        assertEquals(0.5F, PresetLibraryBlockPreviewRenderer.logicalLineWidth(2F, 4F));
        assertEquals(0F, PresetLibraryBlockPreviewRenderer.logicalLineWidth(0F, 3F));
    }
}
