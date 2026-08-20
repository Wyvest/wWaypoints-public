package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

public final class TemplateGroupSettingsScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static final int PANEL_W = 460;
	private static final int PANEL_H = 260;
	private static final int PAD = 14;

	private final Screen parent;
	private final String templateName;
	private final Runnable onClose;

	private WaypointTemplates.Group draft;
	private float screenScale = 1.0f;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;

	private record RowText(int y, String label, String description, int x, int w) {}

	private final List<RowText> rowTexts = new ArrayList<>();

	private UiDropdown<LabelPreset> labelPresetDropdown;
	private AbstractWidget iconRow;

	public TemplateGroupSettingsScreen(Screen parent, String templateName, Runnable onClose) {
		super(Component.literal("Template Group Settings"));
		this.parent = parent;
		this.templateName = templateName;
		this.onClose = onClose;
	}

	@Override
	protected void init() {
		clearWidgets();
		rowTexts.clear();
		UiDropdown.closeAnyMenu();

		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		panelW = Math.min(PANEL_W, Math.max(260, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(210, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		WaypointTemplates.Template t = WaypointTemplates.getByName(templateName);
		if (t == null || t.group == null) {
			closeScreen();
			return;
		}
		if (draft == null) {
			draft = cloneGroup(t.group);
		}
		draft.collapsed = true;

		int rowH = 20;
		int gap = 6;

		int contentX = panelX + PAD;
		int contentW = panelW - PAD * 2;
		int controlW = Math.min(200, Math.max(140, contentW / 2));
		int controlX = panelX + panelW - PAD - controlW;
		int labelX = contentX;
		int labelW = Math.max(0, controlX - labelX - 10);

		int y = panelY + 34;

		List<LabelPreset> presets = LabelPresetStore.visiblePresets();
		if (presets.isEmpty()) {
			presets = LabelPresetStore.myPresets();
		}
		LabelPreset selectedPreset = LabelPresetStore.findById(draft.sourcePresetId);
		if (selectedPreset == null) {
			selectedPreset = LabelPresetStore.defaultPreset();
		}
		final String selectedPresetId = selectedPreset != null ? selectedPreset.id : null;
		if (selectedPreset != null && presets.stream().noneMatch(p -> p != null && selectedPresetId != null && selectedPresetId.equals(p.id))) {
			List<LabelPreset> withSelected = new ArrayList<>(presets);
			withSelected.add(0, selectedPreset);
			presets = withSelected;
		}
		final List<LabelPreset> presetChoices = presets;
		labelPresetDropdown = new UiDropdown<>(0, 0, 10, rowH,
			presetChoices,
			selectedPreset,
			p -> p != null && p.name != null && !p.name.isBlank() ? p.name : "Preset",
			p -> {
				if (p != null && p.id != null && !p.id.isBlank()) {
					draft.sourcePresetId = p.id;
					draft.labelType = Waypoint.LabelType.STYLIST;
					draft.displayMode = Waypoint.DisplayMode.BOTH;
				}
			}
		);
		y = addSettingRow(y, rowH, gap, labelX, labelW, "Label Preset", "Applied to the template group label.", labelPresetDropdown, controlX, controlW);

		int bottomY = panelY + panelH - PAD - rowH;
		UiButton cancel = new UiButton(panelX + panelW - PAD - 150, bottomY, 70, rowH, Component.literal("Cancel"), this::closeScreen);
		addRenderableWidget(cancel);

		UiButton save = new UiButton(panelX + panelW - PAD - 70, bottomY, 70, rowH, Component.literal("Save"), this::saveAndClose, false, UiButton.Style.PRIMARY);
		addRenderableWidget(save);
	}

	private void saveAndClose() {
		if (draft == null) {
			closeScreen();
			return;
		}
		if (draft.iconId == null || draft.iconId.isBlank()) {
			draft.iconId = "minecraft:grass_block";
		}
		if (draft.sourcePresetId == null || draft.sourcePresetId.isBlank() || LabelPresetStore.findById(draft.sourcePresetId) == null) {
			LabelPreset fallback = LabelPresetStore.defaultPreset();
			draft.sourcePresetId = fallback != null ? fallback.id : "";
		}
		draft.collapsed = true;
		draft.labelType = Waypoint.LabelType.STYLIST;
		draft.displayMode = Waypoint.DisplayMode.BOTH;
		draft.collapsedIconId = draft.iconId;
		WaypointTemplates.updateGroupSettings(templateName, cloneGroup(draft));
		if (onClose != null) {
			onClose.run();
		}
		closeScreen();
	}

	private void closeScreen() {
		if (this.minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	private static Waypoint.LabelType normalizeTemplateLabelType(Waypoint.LabelType v) {
		if (v == null || v == Waypoint.LabelType.NONE) {
			return Waypoint.LabelType.TEXT;
		}
		return v;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);

		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, UiTheme.OVERLAY_DIM);
		}
		guiGraphics.fill(panelX - 6, panelY - 6, panelX + panelW + 6, panelY + panelH + 6,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_SHADOW : 0x30000000);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : UiTheme.PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
		guiGraphics.drawString(this.font, Component.literal("Template Group Settings"), panelX + PAD, panelY + 12, UiTheme.TEXT, false);

		for (RowText t : rowTexts) {
			if (t == null) continue;
			guiGraphics.drawString(this.font, Component.literal(t.label != null ? t.label : ""), t.x, t.y + 6, UiTheme.TEXT, false);
			if (t.description != null && !t.description.isBlank()) {
				guiGraphics.drawString(this.font, Component.literal(t.description), t.x, t.y + 6 + this.font.lineHeight + 1, UiTheme.TEXT_SUBTLE, false);
			}
		}

		super.render(guiGraphics, mx, my, delta);
		UiDropdown.renderGlobalMenu(guiGraphics, mx, my);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (UiDropdown.handleGlobalClick(scaled)) {
			return true;
		}
		return super.mouseClicked(scaled, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		return super.mouseReleased(scaled);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (UiDropdown.handleGlobalScroll(mx, my, deltaY)) {
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void addRowText(int y, int x, int w, String label, String description) {
		if (label == null) label = "";
		if (description != null && description.isBlank()) description = null;
		rowTexts.add(new RowText(y, label, description, x, Math.max(0, w)));
	}

	private int addSettingRow(int y, int rowH, int rowGap, int labelX, int labelW, String label, String description, AbstractWidget control, int controlX, int controlW) {
		if (control != null) {
			control.setX(controlX);
			control.setY(y);
			control.setWidth(controlW);
			CompatWidget.setHeight(control, rowH);
			addRenderableWidget(control);
		}
		addRowText(y, labelX, labelW, label, description);
		return y + rowH + rowGap;
	}

	private int addToggleRow(
		int y,
		int rowH,
		int rowGap,
		int labelX,
		int labelW,
		int controlX,
		int controlW,
		String label,
		String description,
		java.util.function.BooleanSupplier getter,
		java.util.function.Consumer<Boolean> setter,
		boolean enabled
	) {
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int toggleX = controlX + controlW - toggleW;
		UiToggle toggle = new UiToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);
		addRowText(y, labelX, labelW, label, description);
		return y + rowH + rowGap;
	}

	private static WaypointTemplates.Group cloneGroup(WaypointTemplates.Group g) {
		WaypointTemplates.Group out = new WaypointTemplates.Group();
		if (g == null) {
			return out;
		}
		out.colorRgb = g.colorRgb;
		out.hueDeg = g.hueDeg;
		out.saturation = g.saturation;
		out.value = g.value;
		out.iconId = g.iconId;
		out.collapsedIconId = g.collapsedIconId;
		out.collapsed = g.collapsed;
		out.displayMode = g.displayMode;
		out.labelType = g.labelType;
		out.iconLabelMode = g.iconLabelMode;
		out.locked = g.locked;
		out.renderThroughWallsOverride = g.renderThroughWallsOverride;
		out.outlineOpacityPercentOverride = g.outlineOpacityPercentOverride;
		out.fillOpacityPercentOverride = g.fillOpacityPercentOverride;
		out.outlineThicknessOverride = g.outlineThicknessOverride;
		out.iconScaleOverride = g.iconScaleOverride;
		out.showDistanceOverride = g.showDistanceOverride;
		out.labelFadeStartBlocksOverride = g.labelFadeStartBlocksOverride;
		out.labelFadeEndBlocksOverride = g.labelFadeEndBlocksOverride;
		out.sourcePresetId = g.sourcePresetId;
		out.labelComposition = g.labelComposition != null ? com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(g.labelComposition) : null;
		out.labelGlobals = g.labelGlobals != null ? com.wwaypoints.client.label.preset.LabelGlobals.copy(g.labelGlobals) : null;
		out.pendingBlockIconResolution = g.pendingBlockIconResolution;
		return out;
	}

	private final class IconPickerRowWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
		private final Runnable onClick;
		private final java.util.function.Supplier<String> iconIdSupplier;
		private boolean pressedVisual;

		private IconPickerRowWidget(int x, int y, int w, int h, Component message, Runnable onClick, java.util.function.Supplier<String> iconIdSupplier) {
			super(x, y, w, h, message != null ? message : Component.empty());
			this.onClick = onClick;
			this.iconIdSupplier = iconIdSupplier;
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
				pressedVisual = true;
				if (onClick != null) {
					onClick.run();
				}
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
			if (event != null && event.button() == 0) {
				pressedVisual = false;
			}
			return super.mouseReleased(event);
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();

			UiStyle.drawRowBackground(guiGraphics, x, y, w, h, isHovered, pressedVisual, active);

			int segW = 26;
			int segX = x + w - segW;
			guiGraphics.fill(segX - 1, y + 1, segX, y + h - 1, UiStyle.SEGMENT_DIVIDER);
			guiGraphics.fill(segX, y, x + w, y + h, 0x18000000);
			guiGraphics.fill(segX + 1, y + 1, x + w - 1, y + 2, 0x18FFFFFF);
			UiStyle.drawDropdownCaret(guiGraphics, segX, y, segW, h, active);

			int iconX = x + 10;
			int iconY = y + (h - 16) / 2;
			String iconId = iconIdSupplier != null ? iconIdSupplier.get() : null;
			if (iconId == null || iconId.isBlank()) {
				iconId = "minecraft:grass_block";
			}
			try {
				WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);
			} catch (Exception ignored) {
			}

			int textX = iconX + 18 + 6;
			int textW = Math.max(0, segX - 8 - textX);
			String name = WaypointIcons.displayName(iconId);
			String s = name != null ? name : "";
			String ellipsis = "...";
			if (TemplateGroupSettingsScreen.this.font.width(s) > textW && textW > TemplateGroupSettingsScreen.this.font.width(ellipsis)) {
				s = TemplateGroupSettingsScreen.this.font.plainSubstrByWidth(s, textW - TemplateGroupSettingsScreen.this.font.width(ellipsis)) + ellipsis;
			} else {
				s = TemplateGroupSettingsScreen.this.font.plainSubstrByWidth(s, textW);
			}
			int color = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
			guiGraphics.drawString(TemplateGroupSettingsScreen.this.font, Component.literal(s), textX, y + (h - 8) / 2, color, false);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}
}
