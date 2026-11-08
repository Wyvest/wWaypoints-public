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

    @Test void outlineKeepsItsProportionalWeightAcrossResizeScales() {
        for (int size : new int[] {24, 32, 43, 64, 85, 100, 128, 171, 240}) {
            for (float thickness : new float[] {.5F, 2F, 4.5F, 10F}) {
                var style = new PresetLibraryBlockPreviewRenderer.PreviewStyle(0, 0xFF3399FF, thickness);
                var image = PresetLibraryBlockPreviewRaster.draw(size, size, style);
                var points = PresetLibraryBlockPreviewRaster.points(size, size);
                double leftEdge = points[4][0];
                int y = (int) ((points[4][1] + points[7][1]) / 2);
                double expectedWidth = thickness * size / 100.0;
                double coverage = 0;
                for (int x = (int) Math.floor(leftEdge - expectedWidth / 2 - 1); x <= (int) Math.ceil(leftEdge + expectedWidth / 2 + 1); x++) {
                    if (x >= 0 && x < size) coverage += (image.getRGB(x, y) >>> 24) / 255.0;
                }
                assertEquals(expectedWidth, coverage, .15, "size=" + size + ", thickness=" + thickness);
            }
        }
    }

    @Test void cubeGeometryScalesWithoutFixedPixelMargins() {
        var reference = PresetLibraryBlockPreviewRaster.points(100, 80);
        for (int factor : new int[] {2, 3, 4}) {
            var scaled = PresetLibraryBlockPreviewRaster.points(100 * factor, 80 * factor);
            for (int i = 0; i < reference.length; i++) {
                assertEquals(reference[i][0] * factor, scaled[i][0], .0001);
                assertEquals(reference[i][1] * factor, scaled[i][1], .0001);
            }
        }
    }

    @Test void disabledOutlineAndFillLeaveThePreviewTransparent() {
        for (int size : new int[] {32, 64, 85}) {
            var image = PresetLibraryBlockPreviewRaster.draw(size, size,
                new PresetLibraryBlockPreviewRenderer.PreviewStyle(0, 0xFF3399FF, 0));
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) assertEquals(0, image.getRGB(x, y) >>> 24);
            }
        }
    }
}
