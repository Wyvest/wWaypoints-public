package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.wwaypoints.client.WaypointTemplates;
import java.util.List;

/** Stateless shared drawing for the template editor. */
final class TemplateEditorRenderSupport {
	private TemplateEditorRenderSupport() {}

	static void renderFrame(GuiGraphics g, Font font, Component title, float scale, int width, int height, int x, int y, int w, int h, int headerH) {
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix(); com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale); g.fill(0, 0, width, height, UiTheme.overlayDim());
		g.fill(x - 8, y - 8, x + w + 8, y + h + 8, 0xE80B0D10); com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x - 8, y - 8, w + 16, h + 16, 0x80606A75);
		g.fill(x, y, x + w, y + h, 0x70101010); com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, UiTheme.panelBorder());
		g.fill(x, y, x + w, y + headerH, UiTheme.panelHeaderBg()); g.drawCenteredString(font, title, x + w / 2, y + 5, UiTheme.text());
	}

	static String ellipsize(Font font, String text, int width) {
		String value = text != null ? text : ""; if (width <= 0) return ""; String dots = "...";
		return font.width(value) > width && width > font.width(dots) ? font.plainSubstrByWidth(value, width - font.width(dots)) + dots : font.plainSubstrByWidth(value, width);
	}

	static void renderSubtitle(GuiGraphics g, Font font, int x, int y, int headerH, int pad) {
		g.drawString(font, Component.literal("Manage, reorder, and share your templates."), x + pad + 8, y + headerH + 18, UiTheme.textMuted(), false);
	}

	static void renderFooter(GuiGraphics g, Font font, String status, long until, int x, int y, int w, int h, int pad, int btnH) {
		if (status != null && !status.isBlank() && System.currentTimeMillis() <= until) return;
		int contentX = x + pad + 8; String hint = "Drag and drop to reorder templates."; int maxW = Math.max(40, x + w - pad - 80 - 7 - 88 - contentX - 14);
		if (font.width(hint) > maxW && maxW > font.width("...")) hint = font.plainSubstrByWidth(hint, maxW - font.width("...")) + "...";
		g.drawString(font, Component.literal(hint), contentX, y + h - pad - btnH - 15, UiTheme.textMuted(), false);
	}

	static void renderScrollbar(GuiGraphics g, int count, int visible, int x, int y, int h, UiListViewport.ScrollbarThumb thumb, boolean dragging) {
		if (count <= visible || thumb == null) return; g.fill(x, y, x + 4, y + h, 0x301D232A); g.fill(x, thumb.y(), x + 4, thumb.y() + thumb.height(), dragging ? 0xFFE5EDF7 : 0xAA7A8490);
	}

	static void renderDragDots(GuiGraphics g, int x, int y, int color) {
		for (int row = 0; row < 3; row++) for (int col = 0; col < 2; col++) g.fill(x + col * 8, y + row * 8, x + col * 8 + 4, y + row * 8 + 4, color);
	}

	static void renderDragPreview(GuiGraphics g, Font font, List<WaypointTemplates.Template> templates, String draggingName, boolean moved, int targetIndex, double currentY, MyPresetRowLayout layout, int targetY, int minY, int maxY, int rowH, int nameW) {
		if (draggingName == null || !moved || targetIndex < 0) return;
		int rowX = layout.rowX(), rowW = layout.rowW();
		g.fill(rowX + 4, targetY - 2, rowX + rowW - 4, targetY + 1, UiTheme.accent());
		WaypointTemplates.Template dragging = null;
		for (WaypointTemplates.Template template : templates) if (template != null && draggingName.equals(template.name)) { dragging = template; break; }
		if (dragging == null) return;
		int y = Math.max(minY, Math.min(maxY, (int)Math.round(currentY - rowH / 2.0)));
		g.fill(rowX, y, rowX + rowW, y + rowH - 4, UiTheme.rowSelectedBg()); com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowX, y, rowW, rowH - 4, UiTheme.accent());
		String label = dragging.name != null ? dragging.name : "Template";
		if (font.width(label) > nameW && nameW > font.width("...")) label = font.plainSubstrByWidth(label, nameW - font.width("...")) + "...";
		if (nameW > 0) g.drawString(font, Component.literal(label), layout.nameX(), y + (rowH - font.lineHeight) / 2 - 1, UiTheme.text(), false);
	}

	static void renderImportModal(GuiGraphics g, Font font, boolean open, int panelX, int panelY, int panelW, int panelH, int x, int y, int w, int h, long opened, int mouseX, int mouseY) {
		if (open) ImportDropModalUi.render(g, font, panelX, panelY, panelW, panelH, x, y, w, h, opened, mouseX, mouseY, "Import Template", "Drag and drop your .wtemplate file here");
	}
}
