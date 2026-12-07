package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class PresetDeleteConfirmScreen extends ScaledModalScreen {
	private static final int WIDTH = 356;
	private static final int COMPACT_WIDTH = 270;
	private static final int REMAP_HEIGHT = 218;
	private static final int CONFIRM_HEIGHT = 126;
	private static final int CONTENT_INSET = 16;
	private static final int REPLACEMENT_TOP = 131;
	private static final int PREVIEW_SIZE = 30;

	record AffectCounts(int currentWorld, int otherWorlds) {
		int total() {
			return currentWorld + otherWorlds;
		}
	}

	private final LabelPreset preset;
	private final AffectCounts counts;
	private final List<LabelPreset> replacements;
	private final PresetLibraryRenderer previewRenderer;
	private final Consumer<LabelPreset> onConfirm;
	private LabelPreset selectedReplacement;

	PresetDeleteConfirmScreen(Screen parent, LabelPreset preset, AffectCounts counts,
		List<LabelPreset> replacements, PresetLibraryRenderer previewRenderer, Consumer<LabelPreset> onConfirm) {
		super(parent, Component.literal("Delete Preset"), WIDTH, dialogHeight(counts), dialogHeight(counts));
		this.preset = preset;
		this.counts = counts;
		this.replacements = replacements;
		this.previewRenderer = previewRenderer;
		this.onConfirm = onConfirm;
		if (requiresRemap()) selectedReplacement = replacements.get(0);
	}

	private static int dialogHeight(AffectCounts counts) {
		return counts.total() > 0 ? REMAP_HEIGHT : CONFIRM_HEIGHT;
	}

	private boolean requiresRemap() {
		return counts.total() > 0;
	}

	@Override
	protected int minimumLayoutWidth() {
		return COMPACT_WIDTH + 24;
	}

	@Override
	protected int minimumLayoutHeight() {
		return minimumPanelHeight + 24;
	}

	@Override
	protected void initModal() {
		UiDropdown.closeAnyMenu();
		int x = panelX + CONTENT_INSET;
		int right = panelX + panelWidth - CONTENT_INSET;
		int footerY = panelY + panelHeight - CONTENT_INSET - buttonHeight;

		addModalWidget(new UiButton(right - 90, footerY, 90, buttonHeight, Component.literal("Cancel"), this::closeToParent));
		if (requiresRemap()) {
			int dropdownX = x + PREVIEW_SIZE + 6;
			int dropdownWidth = right - dropdownX;
			addModalWidget(new UiDropdown<>(dropdownX, panelY + REPLACEMENT_TOP, dropdownWidth, PREVIEW_SIZE,
				replacements, selectedReplacement,
				replacement -> UiRenderUtil.ellipsize(font, LabelPresetStore.displayName(replacement), dropdownWidth - PREVIEW_SIZE - 30),
				replacement -> selectedReplacement = replacement)
				.withPreviews((graphics, replacement, px, py, pw, ph, alpha) ->
					previewRenderer.renderPresetPreviewBox(graphics, replacement, px, py, pw, ph), PREVIEW_SIZE - 6, PREVIEW_SIZE)
				.withMaxVisibleRows(4));
		}
		addModalWidget(new UiButton(x, footerY, 128, buttonHeight,
			Component.literal(requiresRemap() ? "Remap & Delete" : "Delete Preset"),
			() -> {
				onConfirm.accept(selectedReplacement);
				closeToParent();
			}, false, UiButton.Style.DANGER));
		addModalWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	@Override
	protected void renderModalHeaderTitle(GuiGraphics graphics) {
		graphics.drawString(font, title, panelX + CONTENT_INSET,
			UiRenderUtil.centeredTextY(panelY, PANEL_HEADER_HEIGHT, font.lineHeight), UiTheme.TEXT, false);
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = panelX + CONTENT_INSET;
		int width = panelWidth - CONTENT_INSET * 2;
		String prefix = "Delete ";
		String name = UiRenderUtil.ellipsize(font, LabelPresetStore.displayName(preset), width - font.width(prefix + "?"));
		graphics.drawString(font, prefix + name + "?", x, panelY + 39, UiTheme.TEXT, false);
		if (!requiresRemap()) {
			graphics.drawString(font, "You have modified this preset.", x, panelY + 56, UiTheme.TEXT_MUTED, false);
			return;
		}

		int countsY = panelY + 56;
		graphics.fill(x, countsY, x + width, countsY + 48, UiTheme.CONTROL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, countsY, width, 48, UiTheme.CONTROL_BORDER);
		drawCount(graphics, PresetLibraryScreen.GLOBAL_ICON, x + 10, countsY + 4, "This world", counts.currentWorld());
		drawCount(graphics, PresetLibraryScreen.DATA_ICON, x + 10, countsY + 24, "Other saves", counts.otherWorlds());
		graphics.drawString(font, "Remap these waypoints to:", x, panelY + 115, UiTheme.TEXT_MUTED, false);
		previewRenderer.renderPresetPreviewBox(graphics, selectedReplacement, x, panelY + REPLACEMENT_TOP, PREVIEW_SIZE, PREVIEW_SIZE);
	}

	private void drawCount(GuiGraphics graphics, net.minecraft.resources.Identifier icon, int x, int y, String label, int count) {
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, x, y + 2, 0F, 0F, 16, 16, 16, 16, UiTheme.TEXT);
		graphics.drawString(font, label + ": " + count + (count == 1 ? " waypoint" : " waypoints"),
			x + 24, UiRenderUtil.centeredTextY(y, 20, font.lineHeight), UiTheme.TEXT_MUTED, false);
	}

	@Override
	protected void renderModalOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
		UiDropdown.renderGlobalMenu(graphics, mouseX, mouseY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return UiDropdown.handleGlobalClick(scaleDropdownEvent(event), doubleClick) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return UiDropdown.handleGlobalDrag(scaleDropdownEvent(event)) || super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return UiDropdown.handleGlobalRelease(event) || super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		if (UiDropdown.handleGlobalScroll(mouseX / screenScale, mouseY / screenScale, deltaY)) return true;
		//? if >=1.20.2 {
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
	}

	private MouseButtonEvent scaleDropdownEvent(MouseButtonEvent event) {
		return event == null ? null : new MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
	}

	@Override
	public void removed() {
		UiDropdown.closeAnyMenu();
		super.removed();
	}
}
