package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.compat.TextureCompat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Bounded cache of immutable template geometry and antialiased GPU thumbnails. */
final class TemplateStructurePreview {
    private static final Map<WaypointTemplates.Template, Entry> CACHE = new LinkedHashMap<>(16, .75F, true);
    private static long nextId;
    private TemplateStructurePreview() { }

    static TemplateStructureModel.Stats stats(WaypointTemplates.Template template) {
        return template != null ? entry(template).model.stats() : new TemplateStructureModel.Stats(0, 0, 0, 0);
    }

    static void invalidate(WaypointTemplates.Template template) {
        Entry previous = CACHE.remove(template);
        if (previous != null) previous.release();
    }

    private static Entry entry(WaypointTemplates.Template template) {
        Entry entry = CACHE.get(template);
        int count = template.members != null ? template.members.size() : 0;
        // Stored structure is replaced on capture/import; the editor only replaces group appearance.
        if (entry == null || entry.members != template.members || entry.group != template.group || entry.count != count) {
            if (entry != null) entry.release();
            entry = new Entry(template.members, template.group, count, TemplateStructureModel.build(template));
            CACHE.put(template, entry);
            if (CACHE.size() > 16) {
                var oldest = CACHE.entrySet().iterator();
                oldest.next().getValue().release();
                oldest.remove();
            }
        }
        return entry;
    }

    static void render(GuiGraphics graphics, WaypointTemplates.Template template, int x, int y, int size) {
        if (template == null || size < 8) return;
        Entry entry = entry(template);
        if (entry.model.boxes().isEmpty()) {
            graphics.drawCenteredString(Minecraft.getInstance().font, Component.literal("Empty"),
                x + size / 2, y + (size - 9) / 2, UiTheme.textSubtle());
            return;
        }
        long revision = com.wwaypoints.client.dev.TemplatePreviewDevState.revision();
        if (entry.devRevision != revision) {
            entry.release(); entry.devRevision = revision;
            entry.frame = TemplateStructureCamera.frame(entry.model.boxes());
        }
        if (entry.labels == null) entry.labels = TemplateStructureLabels.build(template);
        int rasterSize = Math.max(64, Math.min(TemplateStructureRaster.MAX_SIZE, size * 4));
        Identifier texture = entry.textures.get(rasterSize);
        if (texture == null) {
            var raster = TemplateStructureRaster.build(entry.model, rasterSize);
            NativeImage image = new NativeImage(rasterSize, rasterSize, true);
            for (var span : raster.spans()) {
                int argb = span.argb();
                int abgr = (argb & 0xFF00FF00) | ((argb & 255) << 16) | ((argb >>> 16) & 255);
                for (int px = span.x0(); px < span.x1(); px++) TextureCompat.setPixelAbgr(image, px, span.y(), abgr);
            }
            texture = CompatId.of("wwaypoints", "dynamic/template_structure/" + nextId++);
            Minecraft.getInstance().getTextureManager().register(texture,
                TextureCompat.dynamic(() -> "Template structure preview", image));
            if (entry.textures.size() >= 3) entry.release();
            entry.textures.put(rasterSize, texture);
        }
        GuiCompat.blit(graphics, texture, x, y, 0, 0, size, size, rasterSize, rasterSize, rasterSize, rasterSize);
        TemplateStructureLabels.render(graphics, entry.labels, entry.frame, x, y, size);
    }

    private static final class Entry {
        TemplateStructureCamera.Frame frame;
        long devRevision = -1;
        java.util.List<TemplateStructureLabels.Label> labels;
        final Object members;
        final Object group;
        final int count;
        final TemplateStructureModel.Model model;
        final Map<Integer, Identifier> textures = new LinkedHashMap<>();
        Entry(Object members, Object group, int count, TemplateStructureModel.Model model) {
            this.members = members; this.group = group; this.count = count; this.model = model;
        }
        void release() {
            if (textures.isEmpty()) return;
            textures.values().forEach(Minecraft.getInstance().getTextureManager()::release);
            textures.clear();
        }
    }
}
