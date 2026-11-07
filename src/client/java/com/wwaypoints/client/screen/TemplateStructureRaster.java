package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;

/** Bounded antialiased outline/fill raster, uploaded once instead of enlarged GUI pixels. */
final class TemplateStructureRaster {
    static final int MAX_SIZE = 768;
    record Span(int x0, int x1, int y, int argb) { }
    record Raster(int size, List<Span> spans) { }
    private TemplateStructureRaster() { }

    static Raster build(TemplateStructureModel.Model model, int requestedSize) {
        int size = Math.max(8, Math.min(MAX_SIZE, requestedSize));
        if (model.boxes().isEmpty()) return new Raster(size, List.of());
        var image = TemplateStructureDrawing.draw(model.boxes(), size);
        List<Span> spans = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size;) {
                int color = image.getRGB(x, y);
                int end = x + 1;
                while (end < size && image.getRGB(end, y) == color) end++;
                if ((color >>> 24) != 0) spans.add(new Span(x, end, y, color));
                x = end;
            }
        }
        return new Raster(size, List.copyOf(spans));
    }
}
