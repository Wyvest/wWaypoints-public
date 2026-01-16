package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

public class WwSettingsScreen extends Screen {
	private static final int ACCENT = GlassyTheme.ACCENT;
	private static final int ACCENT_DIM = GlassyTheme.ACCENT_DIM;
	private static final int TEXT_MUTED = GlassyTheme.TEXT_MUTED;
	private static final int TEXT_SUBTLE = GlassyTheme.TEXT_SUBTLE;

	private enum Page {
		GENERAL("General"),
		WAYPOINTS("Waypoints"),
		DEFAULTS("Defaults"),
		DEFAULTS_SINGLE("Single"),
		DEFAULTS_CLUMP("Clump"),
		DEFAULTS_GROUP("Group"),
		QUICK_CONTROLS("Quick controls"),
		TEMPLATES("Templates"),
		HOPLITE("Hoplite"),
		IMPORT("Import"),
		ADVANCED("Advanced");

		final String label;

		Page(String label) {
			this.label = label;
		}
	}

	private record Header(int y, String text) {}
	private record SidebarEntry(Page page, int indentLevel) {}
	private record SidebarRow(Page page, int x, int y, int w, int h, int indentLevel) {}
	private record RowText(int y, String label, String description, int x, int w) {}

	private static List<SidebarEntry> sidebarEntries() {
		return List.of(
			new SidebarEntry(Page.GENERAL, 0),
			new SidebarEntry(Page.WAYPOINTS, 0),
			new SidebarEntry(Page.DEFAULTS, 0),
			new SidebarEntry(Page.DEFAULTS_SINGLE, 1),
			new SidebarEntry(Page.DEFAULTS_CLUMP, 1),
			new SidebarEntry(Page.DEFAULTS_GROUP, 1),
			new SidebarEntry(Page.QUICK_CONTROLS, 0),
			new SidebarEntry(Page.TEMPLATES, 0),
			new SidebarEntry(Page.HOPLITE, 0),
			new SidebarEntry(Page.IMPORT, 0),
			new SidebarEntry(Page.ADVANCED, 0)
		);
	}

	private final Screen parent;
	private Page page = Page.GENERAL;
	private Component statusMessage;
	private long statusMessageUntilMs;

	private final Map<AbstractWidget, List<Component>> tooltips = new IdentityHashMap<>();
	private final List<Header> headers = new ArrayList<>();
	private final List<RowText> rowTexts = new ArrayList<>();
	private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
	private final List<SidebarRow> sidebarRows = new ArrayList<>();

	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelBottom;
	private int panelRight;
	private int sidebarLeft;
	private int sidebarRight;
	private int sidebarWidth;
	private int contentTop;
	private int contentBottom;
	private float screenScale = 1.0f;

	private int contentScroll;
	private int contentMaxScroll;
	private final Map<AbstractWidget, Integer> contentBaseY = new IdentityHashMap<>();
	private final Map<AbstractWidget, Boolean> contentBaseActive = new IdentityHashMap<>();
	private Page lastPage = Page.GENERAL;
	private AbstractWidget fixedResetButton;
	private AbstractWidget fixedDoneButton;

	private enum DefaultsKind {
		SINGLE,
		CLUMP,
		GROUP
	}

	// Templates page state (embedded TemplateEditorScreen-like UI)
	private java.util.List<com.wwaypoints.client.WaypointTemplates.Template> templates = java.util.List.of();
	private int templatesScrollRow;
	private int templatesSelectedIdx = -1;
	private int templatesListX;
	private int templatesListY;
	private int templatesListW;
	private int templatesListH;
	private int templatesVisibleRows;
	private int templatesRowH;

	public WwSettingsScreen(Screen parent) {
		super(Component.literal("wWaypoints Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		GlassyDropdown.closeAnyMenu();
		if (lastPage != page) {
			contentScroll = 0;
			lastPage = page;
		}

		this.clearWidgets();
		tooltips.clear();
		headers.clear();
		rowTexts.clear();
		fixedWidgets.clear();
		contentBaseY.clear();
		contentBaseActive.clear();
		sidebarRows.clear();

		Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		float ui = computeUiScale();
		int margin = 16;
		panelTop = 40;
		panelBottom = this.height - 46;
		sidebarWidth = Math.min(190, Math.max(140, this.width / 6));
		int gap = 10;
		sidebarLeft = margin;
		sidebarRight = sidebarLeft + sidebarWidth;
		panelLeft = sidebarRight + gap;
		int availablePanelW = Math.max(1, this.width - panelLeft - margin);
		panelWidth = Math.min(560, availablePanelW);
		panelRight = panelLeft + panelWidth;

		int headerHeight = Math.max(16, Math.round(18 * ui));
		int headerGap = Math.max(4, Math.round(6 * ui));
		int btnH = Math.max(14, Math.round(20 * ui));
		int rowGap = Math.max(3, Math.round(6 * ui));

		int bottomBtnH = btnH;
		int bottomMargin = Math.max(10, Math.round(12 * ui));
		int bottomGap = Math.max(8, Math.round(10 * ui));
		int fixedY = this.height - bottomMargin - bottomBtnH;
		contentBottom = fixedY - Math.max(8, Math.round(10 * ui));

		int sidebarTop = panelTop + 2;
		int sidebarRowH = 18;
		int sidebarPad = 8;
		int sidebarY = sidebarTop + sidebarPad + headerHeight + headerGap;
		int sy = sidebarY;
		int indentStep = Math.max(10, Math.round(12 * ui));
		for (SidebarEntry entry : sidebarEntries()) {
			Page captured = entry.page;
			int indent = entry.indentLevel * indentStep;
			int bx = sidebarLeft + indent;
			int bw = Math.max(1, sidebarWidth - indent);
			sidebarRows.add(new SidebarRow(captured, bx, sy, bw, sidebarRowH, entry.indentLevel));
			sy += sidebarRowH + 2;
		}

		contentTop = panelTop + 2 + headerHeight + headerGap;
		buildPageContent(contentTop, btnH, rowGap);

		GlassyButton resetButton = new GlassyButton(panelLeft, fixedY, 140, bottomBtnH, Component.literal("Reset Page"), () -> {
			if (this.minecraft == null) {
				return;
			}
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					resetThisPage();
					wWaypointsClient.saveConfig();
				}
				WwSettingsScreen next = new WwSettingsScreen(parent);
				next.page = this.page;
				this.minecraft.setScreen(next);
			}, Component.literal("Reset this page?"), Component.literal("This cannot be undone."));
			this.minecraft.setScreen(confirm);
		});
		resetButton.active = canResetPage(page);
		addRenderableWidget(resetButton);
		putTip(resetButton, "Resets settings owned by this page to defaults.");
		fixedResetButton = resetButton;
		fixedWidgets.add(resetButton);

		GlassyButton resetAllButton = new GlassyButton(sidebarLeft, fixedY, sidebarWidth, bottomBtnH, Component.literal("Reset All"), () -> {
			if (this.minecraft == null) {
				return;
			}
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					wWaypointsClient.resetConfigToDefaults();
				}
				WwSettingsScreen next = new WwSettingsScreen(parent);
				next.page = this.page;
				this.minecraft.setScreen(next);
			}, Component.literal("Reset all settings to default?"), Component.literal("This cannot be undone."));
			this.minecraft.setScreen(confirm);
		});
		addRenderableWidget(resetAllButton);
		putTip(resetAllButton, "Resets all wWaypoints settings to defaults.");
		fixedWidgets.add(resetAllButton);

		GlassyButton doneButton = new GlassyButton(panelRight - 90, fixedY, 90, bottomBtnH, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(doneButton);
		fixedDoneButton = doneButton;
		fixedWidgets.add(doneButton);

		captureContentBaseY();
		recomputeContentScrollBounds();
		applyContentScroll();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, GlassyTheme.OVERLAY_DIM);

		int sidebarX0 = sidebarLeft - 6;
		int sidebarX1 = sidebarRight + 6;
		int panelX0 = panelLeft - 6;
		int panelX1 = panelRight + 6;
		int y0 = panelTop - 6;
		int y1 = panelBottom;

		guiGraphics.fill(sidebarX0, y0, sidebarX1, y1, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(sidebarX0, y0, sidebarX1 - sidebarX0, y1 - y0, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(sidebarX0, y0, sidebarX1, y0 + 24, GlassyTheme.PANEL_HEADER_BG);

		guiGraphics.fill(panelX0, y0, panelX1, y1, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(panelX0, y0, panelX1 - panelX0, y1 - y0, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(panelX0, y0, panelX1, y0 + 24, GlassyTheme.PANEL_HEADER_BG);

		// Sidebar header
		guiGraphics.drawCenteredString(this.font, Component.literal("~ wWaypoints ~"), sidebarLeft + sidebarWidth / 2, panelTop + 2, GlassyTheme.TEXT);

		// Sidebar rows
		for (SidebarRow row : sidebarRows) {
			boolean hovered = mx >= row.x && mx <= (row.x + row.w) && my >= row.y && my <= (row.y + row.h);
			boolean selected = row.page == page;
			if (selected) {
				guiGraphics.fill(row.x, row.y, row.x + row.w, row.y + row.h, GlassyTheme.ROW_SELECTED_BG);
				guiGraphics.fill(row.x, row.y, row.x + 2, row.y + row.h, GlassyTheme.ROW_SELECTED_STRIP);
			} else if (hovered) {
				guiGraphics.fill(row.x, row.y, row.x + row.w, row.y + row.h, GlassyTheme.ROW_HOVER_BG);
			}
			String label = row.page.label;
			int color = selected ? GlassyTheme.TEXT : GlassyTheme.TEXT_MUTED;
			guiGraphics.drawString(this.font, Component.literal(label), row.x + 8, row.y + (row.h - 8) / 2, color, false);
		}

		applyContentScroll();

		// Render fixed widgets (tabs + bottom buttons) without clipping,
		// then render scrollable content with a scissor so it cannot overlap the header/tabs.
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && contentBaseY.containsKey(w)) {
				continue;
			}
			if (child instanceof Renderable r) {
				r.render(guiGraphics, mx, my, delta);
			}
		}

		guiGraphics.enableScissor(scFloor(panelX0), scFloor(contentTop), scCeil(panelX1), scCeil(contentBottom));
		if (page == Page.TEMPLATES) {
			renderTemplatesList(guiGraphics, mx, my);
		}
		renderRowTexts(guiGraphics);
		for (var child : this.children()) {
			if (child instanceof AbstractWidget w && contentBaseY.containsKey(w)) {
				if (child instanceof Renderable r) {
					r.render(guiGraphics, mx, my, delta);
				}
			}
		}
		guiGraphics.disableScissor();

		for (Header header : headers) {
			int yy = header.y - contentScroll;
			if (yy < contentTop || yy > contentBottom) {
				continue;
			}
			guiGraphics.drawString(this.font, Component.literal(header.text), panelLeft + 14, yy, ACCENT, false);
		}

		if (statusMessage != null && System.currentTimeMillis() < statusMessageUntilMs) {
			guiGraphics.drawCenteredString(this.font, statusMessage, this.width / 2, this.height - 72, 0xFFFFFFFF);
		}

		GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);

		renderFocusOutlines(guiGraphics, mx, my);
		guiGraphics.pose().popMatrix();
		// Tooltips are rendered after Screen#render returns; schedule them in unscaled screen space.
		renderTooltips(guiGraphics, mx, my, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());

		if (GlassyDropdown.handleGlobalClick(scaled)) {
			return true;
		}

		if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			for (SidebarRow row : sidebarRows) {
				if (scaled.x() >= row.x && scaled.x() <= (row.x + row.w) && scaled.y() >= row.y && scaled.y() <= (row.y + row.h)) {
					GlassyDropdown.closeAnyMenu();
					if (page != row.page) {
						page = row.page;
						init();
					}
					return true;
				}
			}
		}

		if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && page == Page.TEMPLATES && isMouseOverTemplatesList(scaled.x(), scaled.y())) {
			int idx = templatesIndexAt(scaled.x(), scaled.y());
			if (idx >= 0) {
				templatesSelectedIdx = idx;
				if (doubleClick) {
					editSelectedTemplateGroup();
					return true;
				}
				init();
				return true;
			}
			return true;
		}
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseClicked(scaled, doubleClick));
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseReleased(scaled));
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale));
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (GlassyDropdown.handleGlobalScroll(mx, my, deltaY)) {
			return true;
		}
		if (page == Page.TEMPLATES && isMouseOverTemplatesList(mx, my) && templates.size() > templatesVisibleRows) {
			int maxRow = Math.max(0, templates.size() - templatesVisibleRows);
			templatesScrollRow = Mth.clamp(templatesScrollRow - (int) Math.signum(deltaY), 0, maxRow);
			return true;
		}
		if (contentMaxScroll > 0) {
			int step = 12;
			contentScroll = Mth.clamp(contentScroll - (int) Math.round(deltaY * step), 0, contentMaxScroll);
			applyContentScroll();
			return true;
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}

	private void buildPageContent(int startY, int btnH, int rowGap) {
		int y = startY;
		switch (page) {
			case GENERAL -> {
				y = addHeader(y, "General");
				WwConfig cfg = wWaypointsClient.getConfig();
				y = addToggleRow(y, btnH, rowGap,
					"Sneak targets block",
					"When sneaking, hotkeys target the block you're looking at.",
					() -> cfg.sneakTargetedBlockInteractions,
					v -> {
						cfg.sneakTargetedBlockInteractions = v;
						wWaypointsClient.saveConfig();
					},
					true
				);

				y = addToggleRow(y, btnH, rowGap,
					"Death waypoints",
					"Create a temporary waypoint at your death location.",
					() -> cfg.deathWaypoints,
					v -> {
						cfg.deathWaypoints = v;
						wWaypointsClient.saveConfig();
					},
					true
				);
			}
			case WAYPOINTS -> {
				y = addHeader(y, "Waypoints");

				y = addHeader(y, "Rendering");
				WwConfig cfg = wWaypointsClient.getConfig();
				var renderMode = new GlassyDropdown<>(0, 0, 10, btnH,
					List.of(WwConfig.WaypointRenderMode.ALL, WwConfig.WaypointRenderMode.LABELS_ONLY, WwConfig.WaypointRenderMode.BLOCKS_ONLY, WwConfig.WaypointRenderMode.NONE),
					cfg.waypointRenderMode != null ? cfg.waypointRenderMode : WwConfig.WaypointRenderMode.ALL,
					v -> switch (v) {
						case ALL -> "Both";
						case LABELS_ONLY -> "Label only";
						case BLOCKS_ONLY -> "Block only";
						case NONE -> "Hidden";
					},
					v -> {
						cfg.waypointRenderMode = v;
						wWaypointsClient.saveConfig();
					}
				);
				y = addSettingRow(y, btnH, rowGap, "Render", "Global display (does not delete waypoints).", renderMode);
				y += 6;

				y = addHeader(y, "Block Rendering");
				y = addToggleRow(y, btnH, rowGap,
					"Block through walls",
					"Only affects block rendering (labels always draw through blocks).",
					() -> cfg.renderThroughWalls,
					v -> {
						cfg.renderThroughWalls = v;
						wWaypointsClient.saveConfig();
					},
					true
				);

				AbstractSliderButton outlineOpacitySlider = new PercentSlider(0, 0, 10, btnH,
					() -> wWaypointsClient.getConfig().outlineOpacityPercent,
					v -> {
						wWaypointsClient.getConfig().outlineOpacityPercent = v;
						wWaypointsClient.saveConfig();
					},
					v -> Component.literal(v + "%")
				);
				y = addSettingRow(y, btnH, rowGap, "Outline opacity", "How opaque waypoint outlines are.", outlineOpacitySlider);
				putTip(outlineOpacitySlider, "How opaque waypoint outlines are.", "0% = invisible, 100% = solid.");

				AbstractSliderButton fillOpacitySlider = new PercentSlider(0, 0, 10, btnH,
					() -> wWaypointsClient.getConfig().fillOpacityPercent,
					v -> {
						wWaypointsClient.getConfig().fillOpacityPercent = v;
						wWaypointsClient.saveConfig();
					},
					v -> Component.literal(v + "%")
				);
				y = addSettingRow(y, btnH, rowGap, "Fill opacity", "How opaque waypoint fills are.", fillOpacitySlider);
				putTip(fillOpacitySlider, "How opaque waypoint fills are.", "0% = invisible, 100% = solid.");

				AbstractSliderButton outlineThicknessSlider = new RangedFloatSlider(0, 0, 10, btnH,
					() -> wWaypointsClient.getConfig().outlineThickness,
					v -> {
						wWaypointsClient.getConfig().outlineThickness = v;
						wWaypointsClient.saveConfig();
					},
					0.0f,
					10.0f,
					0.5f,
					v -> Component.literal(String.format(Locale.ROOT, "%.1f", v))
				);
				y = addSettingRow(y, btnH, rowGap, "Outline thickness", "Thickness of the waypoint outline.", outlineThicknessSlider);
				putTip(outlineThicknessSlider, "Thickness of the waypoint outline.", "Higher = thicker border.");
				y += 10;

				y = addHeader(y, "Colors");
				var randomColors = new GlassyDropdown<>(0, 0, 10, btnH,
					List.of(WwConfig.RandomColorsMode.ON, WwConfig.RandomColorsMode.CLUMPS_ONLY, WwConfig.RandomColorsMode.OFF),
					cfg.randomColorsMode != null ? cfg.randomColorsMode : WwConfig.RandomColorsMode.ON,
					v -> switch (v) {
						case ON -> "Always";
						case CLUMPS_ONLY -> "Clumps only";
						case OFF -> "Never";
					},
					v -> {
						cfg.randomColorsMode = v;
						wWaypointsClient.saveConfig();
					}
				);
				y = addSettingRow(y, btnH, rowGap, "Random colors", "Controls colors for newly created items.", randomColors);
				y += 6;

				y = addHeader(y, "Labels");

				AbstractSliderButton labelEyeOffset = new RangedFloatSlider(0, 0, 10, btnH,
					() -> wWaypointsClient.getConfig().labelEyeOffset,
					v -> {
						wWaypointsClient.getConfig().labelEyeOffset = v;
						wWaypointsClient.saveConfig();
					},
					0.0f,
					8.0f,
					0.05f,
					v -> Component.literal(String.format(Locale.ROOT, "%.2f", v))
				);
				y = addSettingRow(y, btnH, rowGap, "Label height", "How high labels render above their waypoint position.", labelEyeOffset);
				putTip(labelEyeOffset, "How high labels render above their waypoint position.");

				AbstractSliderButton labelFade = new RangedFloatSlider(0, 0, 10, btnH,
					() -> wWaypointsClient.getConfig().labelFadeOutRange,
					v -> {
						wWaypointsClient.getConfig().labelFadeOutRange = v;
						wWaypointsClient.saveConfig();
					},
					0.10f,
					5.00f,
					0.10f,
					v -> Component.literal(String.format(Locale.ROOT, "%.1f", v))
				);
				y = addSettingRow(y, btnH, rowGap, "Label fade range", "Within this distance, labels fully disappear.", labelFade);
				putTip(labelFade, "Within this distance, labels fully disappear.", "Default: 1.0 blocks.");
				y += 10;

				y = addHeader(y, "Label Stylist");
				GlassyButton stylistButton = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new WaypointStylistScreen(this));
					}
				});
				y = addSettingRow(y, btnH, rowGap, "Label stylist", "Edit global label defaults with a live preview.", stylistButton);
			}
			case ADVANCED -> {
				y = addHeader(y, "Advanced");

				WwConfig cfg = wWaypointsClient.getConfig();

				AbstractSliderButton groupCollapseDistanceSlider = new RangedFloatSlider(0, 0, 10, btnH,
					() -> cfg.groupCollapseDistance,
					v -> {
						cfg.groupCollapseDistance = v;
						wWaypointsClient.saveConfig();
					},
					8.0f,
					128.0f,
					1.0f,
					v -> Component.literal(String.format(Locale.ROOT, "%.0f", v))
				);
				y = addSettingRow(y, btnH, rowGap, "Group collapse", "Waypoints inside groups fade out past this distance.", groupCollapseDistanceSlider);
				putTip(groupCollapseDistanceSlider,
					"When a waypoint is inside a group, it fades out past this distance.",
					"Outside this range, the group marker renders instead (if configured).");
				y += 6;

				String zoomLabel = Component.translatable("wwaypoints.setting.zoom_with_fov").getString();
				String zoomDesc = Component.translatable("wwaypoints.setting.zoom_with_fov.tip").getString();
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					zoomLabel,
					zoomDesc,
					() -> cfg.ignoreFov,
					v -> {
						cfg.ignoreFov = v;
						if (cfg.ignoreFov) {
							Minecraft mc = Minecraft.getInstance();
							if (mc != null && mc.options != null) {
								cfg.ignoreFovBaselineDeg = (float) mc.options.fov().get();
							}
						}
						wWaypointsClient.saveConfig();
					},
					true
				);
				y += 10;

				EditBox hideThreshold = new EditBox(this.font, 0, 0, 10, btnH, Component.literal("Hide threshold"));
				hideThreshold.setValue(Integer.toString(Math.max(0, cfg.hideWaypointsDistanceThreshold)));
				hideThreshold.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
				hideThreshold.setResponder(s -> {
					if (s == null || s.isEmpty()) {
						return;
					}
					try {
						int v = Integer.parseInt(s);
						v = Math.max(0, Math.min(100_000, v));
						cfg.hideWaypointsDistanceThreshold = v;
						wWaypointsClient.saveConfig();
					} catch (NumberFormatException ignored) {
					}
				});
				y = addSettingRow(y, btnH, rowGap, "Hide threshold", "While Hide Waypoints is active: hide items farther than this (0 = hide all).", hideThreshold);
				y += 10;

				y = addHeader(y, "UI scale");
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Ignore Minecraft GUI scale",
					"When ON, waypoint-related menus use the configured UI scale instead.",
					() -> cfg.ignoreMinecraftGuiScale,
					v -> {
						cfg.ignoreMinecraftGuiScale = v;
						wWaypointsClient.saveConfig();
						init();
					},
					true
				);

				final AbstractSliderButton menuScaleSlider = new RangedFloatSlider(0, 0, 10, btnH,
					() -> cfg.waypointMenuGuiScale,
					v -> {
						cfg.waypointMenuGuiScale = v;
						wWaypointsClient.saveConfig();
					},
					1.0f,
					5.0f,
					1.0f,
					v -> Component.literal(String.format(Locale.ROOT, "%d", Math.round(v)))
				);
				menuScaleSlider.active = cfg.ignoreMinecraftGuiScale;
				y = addSettingRow(
					y,
					btnH,
					rowGap,
					"Waypoint UI scale",
					cfg.ignoreMinecraftGuiScale ? "Only used when Ignore Minecraft GUI scale is ON." : "Disabled: enable Ignore Minecraft GUI scale.",
					menuScaleSlider
				);
				y += 10;

				y = addHeader(y, "Extras");
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Toggle sneak improvements",
					"Improves toggle-sneak behavior while GUIs are open.",
					() -> cfg.toggleSneakImprovements,
					v -> {
						cfg.toggleSneakImprovements = v;
						wWaypointsClient.saveConfig();
					},
					true
				);
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Sign GUI popup",
					"When OFF, placing signs will not open the sign editor.",
					() -> cfg.signGuiPopup,
					v -> {
						cfg.signGuiPopup = v;
						wWaypointsClient.saveConfig();
					},
					true
				);
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Show hidden potion effects (HUD)",
					"When ON, effects with hideParticles=true still show on the HUD.",
					() -> cfg.showHiddenPotionEffectsOnHud,
					v -> {
						cfg.showHiddenPotionEffectsOnHud = v;
						wWaypointsClient.saveConfig();
					},
					true
				);
			}
			case DEFAULTS -> buildDefaultsLandingPage(startY, btnH, rowGap);
			case DEFAULTS_SINGLE -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.SINGLE);
			case DEFAULTS_CLUMP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.CLUMP);
			case DEFAULTS_GROUP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.GROUP);
			case QUICK_CONTROLS -> buildQuickControlsPage(startY, btnH, rowGap);
			case TEMPLATES -> buildTemplatesEmbeddedPage(startY, btnH, rowGap);
			case HOPLITE -> buildHoplitePage(startY, btnH, rowGap);
			case IMPORT -> buildImportPage(startY, btnH, rowGap);
		}
	}

	private static boolean canResetPage(Page page) {
		if (page == null) {
			return false;
		}
		return switch (page) {
			case DEFAULTS, TEMPLATES, IMPORT -> false;
			default -> true;
		};
	}

	private void resetThisPage() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		WwConfig defaults = new WwConfig();
		com.wwaypoints.client.WwConfigStorage.sanitize(defaults);

		switch (page) {
			case GENERAL -> {
				cfg.sneakTargetedBlockInteractions = defaults.sneakTargetedBlockInteractions;
				cfg.deathWaypoints = defaults.deathWaypoints;
			}
			case WAYPOINTS -> {
				cfg.waypointRenderMode = defaults.waypointRenderMode;
				cfg.renderThroughWalls = defaults.renderThroughWalls;
				cfg.outlineOpacityPercent = defaults.outlineOpacityPercent;
				cfg.fillOpacityPercent = defaults.fillOpacityPercent;
				cfg.outlineThickness = defaults.outlineThickness;
				cfg.randomColorsMode = defaults.randomColorsMode;
				cfg.labelEyeOffset = defaults.labelEyeOffset;
				cfg.labelFadeOutRange = defaults.labelFadeOutRange;
			}
			case DEFAULTS_SINGLE -> cfg.singleWaypointDefaults = defaults.singleWaypointDefaults;
			case DEFAULTS_CLUMP -> {
				cfg.clumpDefaults = defaults.clumpDefaults;
				cfg.clumpEditDefault = defaults.clumpEditDefault;
			}
			case DEFAULTS_GROUP -> {
				cfg.groupDefaults = defaults.groupDefaults;
				cfg.newItemsInheritGroupDefaults = defaults.newItemsInheritGroupDefaults;
			}
			case QUICK_CONTROLS -> cfg.perWaypointEditor = defaults.perWaypointEditor;
			case HOPLITE -> {
				cfg.hopliteAutoSupplyDropWaypoints = defaults.hopliteAutoSupplyDropWaypoints;
				cfg.hopliteAutoPickCreatesWaypoint = defaults.hopliteAutoPickCreatesWaypoint;
				cfg.hopliteSupplyDropAppearance = defaults.hopliteSupplyDropAppearance;
				cfg.hopliteAutoPickAppearance = defaults.hopliteAutoPickAppearance;
			}
			case ADVANCED -> {
				cfg.groupCollapseDistance = defaults.groupCollapseDistance;
				cfg.ignoreFov = defaults.ignoreFov;
				cfg.ignoreFovBaselineDeg = defaults.ignoreFovBaselineDeg;
				cfg.hideWaypointsDistanceThreshold = defaults.hideWaypointsDistanceThreshold;
				cfg.ignoreMinecraftGuiScale = defaults.ignoreMinecraftGuiScale;
				cfg.waypointMenuGuiScale = defaults.waypointMenuGuiScale;
				cfg.toggleSneakImprovements = defaults.toggleSneakImprovements;
				cfg.signGuiPopup = defaults.signGuiPopup;
				cfg.showHiddenPotionEffectsOnHud = defaults.showHiddenPotionEffectsOnHud;
			}
			case DEFAULTS, TEMPLATES, IMPORT -> {
			}
		}
	}

	private void buildDefaultsLandingPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Defaults");
		addRowText(y, "Select a Defaults page in the sidebar", "Defaults affect newly created items.", panelLeft + 14, panelWidth - 28);
	}

	private WwConfig.TypeDefaults defaultsFor(DefaultsKind kind) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return new WwConfig.TypeDefaults();
		}
		return switch (kind) {
			case SINGLE -> cfg.singleWaypointDefaults;
			case CLUMP -> cfg.clumpDefaults;
			case GROUP -> cfg.groupDefaults;
		};
	}

	private void buildDefaultsTypePage(int startY, int btnH, int rowGap, DefaultsKind kind) {
		int y = startY;
		WwConfig cfg = wWaypointsClient.getConfig();
		WwConfig.TypeDefaults d = defaultsFor(kind);
		String title = "Defaults: " + switch (kind) {
			case SINGLE -> "Single";
			case CLUMP -> "Clump";
			case GROUP -> "Group";
		};
		y = addHeader(y, title);

		com.wwaypoints.client.Waypoint.DisplayMode dmValue = d.displayMode != null ? d.displayMode : com.wwaypoints.client.Waypoint.DisplayMode.BOTH;
		boolean labelEnabled = dmValue.includesLabel();
		boolean blockEnabled = dmValue.includesBlock();

		var displayMode = new GlassyDropdown<>(0, 0, 10, btnH,
			List.of(
				com.wwaypoints.client.Waypoint.DisplayMode.BOTH,
				com.wwaypoints.client.Waypoint.DisplayMode.LABEL_ONLY,
				com.wwaypoints.client.Waypoint.DisplayMode.BLOCK_ONLY,
				com.wwaypoints.client.Waypoint.DisplayMode.HIDDEN
			),
			dmValue,
			v -> switch (v) {
				case BOTH -> "Both";
				case LABEL_ONLY -> "Label only";
				case BLOCK_ONLY -> "Block only";
				case HIDDEN -> "Hidden";
			},
			v -> {
				d.displayMode = v;
				if (v != null && v.includesLabel() && (d.labelType == null || d.labelType == com.wwaypoints.client.Waypoint.LabelType.NONE)) {
					d.labelType = com.wwaypoints.client.Waypoint.LabelType.INITIAL;
				}
				wWaypointsClient.saveConfig();
				init();
			}
		);
		y = addSettingRow(y, btnH, rowGap, "Display mode", "How new items render in-world.", displayMode);

		if (labelEnabled) {
			com.wwaypoints.client.Waypoint.LabelType ltValue =
				(d.labelType != null && d.labelType != com.wwaypoints.client.Waypoint.LabelType.NONE)
					? d.labelType
					: com.wwaypoints.client.Waypoint.LabelType.INITIAL;

			var labelType = new GlassyDropdown<>(0, 0, 10, btnH,
				List.of(
					com.wwaypoints.client.Waypoint.LabelType.TEXT,
					com.wwaypoints.client.Waypoint.LabelType.ICON,
					com.wwaypoints.client.Waypoint.LabelType.INITIAL
				),
				ltValue,
				v -> switch (v) {
					case TEXT -> "Text";
					case ICON -> "Icon";
					case INITIAL -> "Initial";
					case NONE -> "None";
				},
				v -> {
					d.labelType = v;
					wWaypointsClient.saveConfig();
				}
			);
			y = addSettingRow(y, btnH, rowGap, "Label type", "Only used when Display mode includes labels.", labelType);
		}

		WwConfig.DefaultColorRule crValue = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
		var colorRule = new GlassyDropdown<>(0, 0, 10, btnH,
			List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM, WwConfig.DefaultColorRule.INHERIT),
			crValue,
			v -> switch (v) {
				case FIXED -> "Fixed";
				case RANDOM -> "Random";
				case INHERIT -> "Inherit";
			},
			v -> {
				d.colorRule = v;
				wWaypointsClient.saveConfig();
				init();
			}
		);
		y = addSettingRow(y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRule);

		if (crValue == WwConfig.DefaultColorRule.FIXED) {
			int pad = 14;
			int controlW = controlWidthForRows();
			int controlX = panelRight - pad - controlW;
			int labelX = panelLeft + pad;
			int labelW = Math.max(0, controlX - labelX - 10);

			addRowText(y, "Fixed color", "Pick a fixed color for new items.", labelX, labelW);
			Runnable openPicker = () -> {
				if (this.minecraft == null) return;
				this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
					d.fixedColorRgb = rgb;
					wWaypointsClient.saveConfig();
				}));
			};

			int sw = Math.min(btnH, 18);
			int swX = controlX + controlW - sw;
			int pickW = Math.max(60, controlW - sw - 6);
			String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 0xFFFFFF);
			GlassyButton pick = new GlassyButton(controlX, y, pickW, btnH, Component.literal(hex), openPicker);
			ColorSwatchButton swatch = new ColorSwatchButton(swX, y + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
			addRenderableWidget(pick);
			addRenderableWidget(swatch);
			putTip(pick, "Pick the fixed color for new items.");
			putTip(swatch, "Pick the fixed color for new items.");
			y += btnH + rowGap;
		}

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Show distance",
			labelEnabled ? "Show distance under labels." : "Disabled: Display mode does not include labels.",
			() -> d.showDistance,
			v -> {
				d.showDistance = v;
				wWaypointsClient.saveConfig();
			},
			labelEnabled
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Block through walls",
			blockEnabled ? "Only affects block rendering." : "Disabled: Display mode does not include blocks.",
			() -> d.blockThroughWalls,
			v -> {
				d.blockThroughWalls = v;
				wWaypointsClient.saveConfig();
			},
			blockEnabled
		);

		if (kind == DefaultsKind.CLUMP && cfg != null) {
			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"Edit clumps by default",
				"When ON, clumps open in the clump editor by default.",
				() -> cfg.clumpEditDefault,
				v -> {
					cfg.clumpEditDefault = v;
					wWaypointsClient.saveConfig();
				},
				true
			);
		}

		if (kind == DefaultsKind.GROUP && cfg != null) {
			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"New items inherit group defaults",
				"When ON, newly created items inside a group inherit that group's defaults.",
				() -> cfg.newItemsInheritGroupDefaults,
				v -> {
					cfg.newItemsInheritGroupDefaults = v;
					wWaypointsClient.saveConfig();
				},
				true
			);
		}

		y += 6;
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Extra options",
			"Show advanced defaults (opacity, thickness, scale).",
			() -> d.extraOptions,
			v -> {
				d.extraOptions = v;
				wWaypointsClient.saveConfig();
				init();
			},
			true
		);

		if (d.extraOptions) {
			DefaultPercentSlider outlineOpacity = new DefaultPercentSlider(0, 0, 10, btnH,
				() -> d.outlineOpacityPercent,
				v -> {
					d.outlineOpacityPercent = v;
					wWaypointsClient.saveConfig();
				},
				v -> Component.literal(v < 0 ? "Default" : (v + "%"))
			);
			outlineOpacity.active = blockEnabled;
			y = addSettingRow(y, btnH, rowGap, "Outline opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineOpacity);

			DefaultPercentSlider fillOpacity = new DefaultPercentSlider(0, 0, 10, btnH,
				() -> d.fillOpacityPercent,
				v -> {
					d.fillOpacityPercent = v;
					wWaypointsClient.saveConfig();
				},
				v -> Component.literal(v < 0 ? "Default" : (v + "%"))
			);
			fillOpacity.active = blockEnabled;
			y = addSettingRow(y, btnH, rowGap, "Fill opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", fillOpacity);

			AbstractSliderButton outlineThickness = new RangedFloatSlider(0, 0, 10, btnH,
				() -> d.outlineThickness != null ? d.outlineThickness : Float.NaN,
				v -> {
					d.outlineThickness = v;
					wWaypointsClient.saveConfig();
				},
				0.0f,
				10.0f,
				0.5f,
				v -> Component.literal(Float.isNaN(v) ? "Default" : String.format(Locale.ROOT, "%.1f", v))
			);
			outlineThickness.active = blockEnabled;
			y = addSettingRow(y, btnH, rowGap, "Outline thickness", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineThickness);

			AbstractSliderButton labelScale = new RangedFloatSlider(0, 0, 10, btnH,
				() -> d.iconScale != null ? d.iconScale : Float.NaN,
				v -> {
					d.iconScale = v;
					wWaypointsClient.saveConfig();
				},
				0.5f,
				4.0f,
				0.1f,
				v -> Component.literal(Float.isNaN(v) ? "Default" : String.format(Locale.ROOT, "%.1f", v))
			);
			labelScale.active = labelEnabled;
			y = addSettingRow(y, btnH, rowGap, "Label scale", labelEnabled ? null : "Disabled: Display mode does not include labels.", labelScale);
		}
	}

	private void buildQuickControlsPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Quick controls");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int pad = 14;
		addRowText(y, "Choose which overrides appear in the waypoint editor", "Unchecked controls move into “More options”.", panelLeft + pad, panelWidth - pad * 2);
		y += btnH + rowGap + 6;

		int gap = 6;
		int totalW = Math.max(1, panelWidth - pad * 2);
		int w3 = Math.max(1, (totalW - gap * 2) / 3);
		int bx = panelLeft + pad;

		GlassyButton minimal = new GlassyButton(bx, y, w3, btnH, Component.literal("Minimal"), () -> {
			cfg.perWaypointEditor.quickShowDistance = true;
			cfg.perWaypointEditor.quickLabelScale = false;
			cfg.perWaypointEditor.quickBlockThroughWalls = false;
			cfg.perWaypointEditor.quickOutlineOpacity = false;
			cfg.perWaypointEditor.quickFillOpacity = false;
			cfg.perWaypointEditor.quickOutlineThickness = false;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(minimal);

		GlassyButton recommended = new GlassyButton(bx + w3 + gap, y, w3, btnH, Component.literal("Recommended"), () -> {
			cfg.perWaypointEditor = new WwConfig.PerWaypointEditorCustomization();
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(recommended);

		GlassyButton everything = new GlassyButton(bx + (w3 + gap) * 2, y, totalW - (w3 + gap) * 2, btnH, Component.literal("Everything"), () -> {
			cfg.perWaypointEditor.quickShowDistance = true;
			cfg.perWaypointEditor.quickLabelScale = true;
			cfg.perWaypointEditor.quickBlockThroughWalls = true;
			cfg.perWaypointEditor.quickOutlineOpacity = true;
			cfg.perWaypointEditor.quickFillOpacity = true;
			cfg.perWaypointEditor.quickOutlineThickness = true;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(everything);
		y += btnH + rowGap + 10;

		y = addHeader(y, "Label");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Show distance",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickShowDistance,
			v -> {
				cfg.perWaypointEditor.quickShowDistance = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Label scale",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickLabelScale,
			v -> {
				cfg.perWaypointEditor.quickLabelScale = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y += 6;

		y = addHeader(y, "Block");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Block through walls",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickBlockThroughWalls,
			v -> {
				cfg.perWaypointEditor.quickBlockThroughWalls = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Outline opacity",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickOutlineOpacity,
			v -> {
				cfg.perWaypointEditor.quickOutlineOpacity = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Fill opacity",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickFillOpacity,
			v -> {
				cfg.perWaypointEditor.quickFillOpacity = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		addToggleRow(
			y,
			btnH,
			rowGap,
			"Outline thickness",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickOutlineThickness,
			v -> {
				cfg.perWaypointEditor.quickOutlineThickness = v;
				wWaypointsClient.saveConfig();
			},
			true
		);
	}

	private void buildTemplatesEmbeddedPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Templates");

		templates = new ArrayList<>(com.wwaypoints.client.WaypointTemplates.all());
		if (templatesSelectedIdx >= templates.size()) {
			templatesSelectedIdx = -1;
		}

		int listY = y + 4;
		int listH = Math.max(40, (contentBottom - listY) - (btnH + rowGap + 2));
		templatesRowH = Math.max(18, btnH + 6);
		templatesVisibleRows = Math.max(1, listH / templatesRowH);
		int maxRow = Math.max(0, templates.size() - templatesVisibleRows);
		templatesScrollRow = Mth.clamp(templatesScrollRow, 0, maxRow);

		templatesListX = panelLeft;
		templatesListY = listY;
		templatesListW = panelWidth;
		templatesListH = listH;

		int btnY = templatesListY + templatesListH + rowGap;
		int btnW = 92;
		int btnGap = 6;
		GlassyButton apply = new GlassyButton(panelLeft, btnY, btnW, btnH, Component.literal("Apply"), this::applySelectedTemplate);
		addRenderableWidget(apply);

		GlassyButton rename = new GlassyButton(panelLeft + (btnW + btnGap), btnY, btnW, btnH, Component.literal("Rename"), this::renameSelectedTemplate);
		addRenderableWidget(rename);

		GlassyButton editGroup = new GlassyButton(panelLeft + (btnW + btnGap) * 2, btnY, btnW, btnH, Component.literal("Edit"), this::editSelectedTemplateGroup);
		addRenderableWidget(editGroup);

		GlassyButton delete = new GlassyButton(panelLeft + (btnW + btnGap) * 3, btnY, btnW, btnH, Component.literal("Delete"), this::deleteSelectedTemplate);
		addRenderableWidget(delete);

		boolean ok = templatesSelectedIdx >= 0 && templatesSelectedIdx < templates.size();
		apply.active = ok;
		rename.active = ok;
		editGroup.active = ok;
		delete.active = ok;
	}

	private boolean isMouseOverTemplatesList(double mouseX, double mouseY) {
		return page == Page.TEMPLATES
			&& templatesListW > 0 && templatesListH > 0
			&& mouseX >= templatesListX && mouseX <= templatesListX + templatesListW
			&& mouseY >= templatesListY && mouseY <= templatesListY + templatesListH;
	}

	private int templatesIndexAt(double mouseX, double mouseY) {
		if (!isMouseOverTemplatesList(mouseX, mouseY) || templatesRowH <= 0) {
			return -1;
		}
		int row = (int) ((mouseY - templatesListY) / templatesRowH);
		if (row < 0 || row >= templatesVisibleRows) return -1;
		int idx = templatesScrollRow + row;
		return idx >= 0 && idx < templates.size() ? idx : -1;
	}

	private com.wwaypoints.client.WaypointTemplates.Template selectedTemplate() {
		return (templatesSelectedIdx >= 0 && templatesSelectedIdx < templates.size()) ? templates.get(templatesSelectedIdx) : null;
	}

	private void applySelectedTemplate() {
		com.wwaypoints.client.WaypointTemplates.Template t = selectedTemplate();
		if (t == null) return;
		if (wWaypointsClient.applyTemplate(t)) {
			String name = t.name != null ? t.name : "Template";
			showStatus(Component.literal("Template applied: " + name), ChatFormatting.GREEN);
		} else {
			showStatus(Component.literal("Cannot apply template: waypoints in the way"), ChatFormatting.RED);
		}
	}

	private void renameSelectedTemplate() {
		com.wwaypoints.client.WaypointTemplates.Template t = selectedTemplate();
		if (t == null || t.name == null || this.minecraft == null) return;
		this.minecraft.setScreen(new TemplateRenameScreen(this, t.name, newName -> {
			if (newName != null && !newName.isBlank()) {
				com.wwaypoints.client.WaypointTemplates.renameTemplate(t.name, newName);
			}
		}));
	}

	private void editSelectedTemplateGroup() {
		com.wwaypoints.client.WaypointTemplates.Template t = selectedTemplate();
		if (t == null || t.name == null || this.minecraft == null) return;
		this.minecraft.setScreen(new TemplateGroupSettingsScreen(this, t.name, () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(this);
			}
		}));
	}

	private void deleteSelectedTemplate() {
		com.wwaypoints.client.WaypointTemplates.Template t = selectedTemplate();
		if (t == null || t.name == null || this.minecraft == null) return;
		Screen prev = this;
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			Minecraft mc = Minecraft.getInstance();
			if (confirmed) {
				com.wwaypoints.client.WaypointTemplates.deleteTemplate(t.name);
				templatesSelectedIdx = -1;
			}
			if (mc != null) {
				mc.setScreen(prev);
			}
		}, Component.literal("Delete template?"), Component.literal("This cannot be undone.")));
	}

	private void renderTemplatesList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (templatesListW <= 0 || templatesListH <= 0) {
			return;
		}

		guiGraphics.fill(templatesListX, templatesListY, templatesListX + templatesListW, templatesListY + templatesListH, 0x20101010);
		guiGraphics.renderOutline(templatesListX, templatesListY, templatesListW, templatesListH, 0x30303030);

		if (templates.isEmpty()) {
			guiGraphics.drawCenteredString(this.font, Component.literal("No templates yet"), templatesListX + templatesListW / 2, templatesListY + templatesListH / 2 - 4, TEXT_SUBTLE);
			return;
		}

		int end = Math.min(templates.size(), templatesScrollRow + templatesVisibleRows);
		for (int i = templatesScrollRow; i < end; i++) {
			int rowY = templatesListY + (i - templatesScrollRow) * templatesRowH;
			boolean hovered = isMouseOverTemplatesList(mouseX, mouseY) && mouseY >= rowY && mouseY <= rowY + templatesRowH;
			boolean selected = i == templatesSelectedIdx;
			int bg = selected ? 0x50335468 : hovered ? 0x2A2A2A2A : 0;
			if (bg != 0) {
				guiGraphics.fill(templatesListX + 1, rowY, templatesListX + templatesListW - 1, rowY + templatesRowH, bg);
			}

			com.wwaypoints.client.WaypointTemplates.Template t = templates.get(i);
			if (t == null) continue;
			String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
			net.minecraft.world.item.ItemStack stack = com.wwaypoints.client.WaypointIcons.stack(iconId);
			int iconX = templatesListX + 4;
			int iconY = rowY + Math.max(2, (templatesRowH - 16) / 2);
			guiGraphics.renderItem(stack, iconX, iconY);

			int count = t.members != null ? t.members.size() : 0;
			String name = t.name != null ? t.name : "Template";
			String countText = count + " wp";
			int countW = this.font.width(countText);

			int textX = templatesListX + 26;
			int textY = rowY + Math.max(2, (templatesRowH - 8) / 2);
			int maxNameW = Math.max(0, templatesListW - 6 - countW - (textX - templatesListX) - 6);
			String drawName = name;
			if (this.font.width(name) > maxNameW && maxNameW > this.font.width("…")) {
				drawName = this.font.plainSubstrByWidth(name, maxNameW - this.font.width("…")) + "…";
			}
			guiGraphics.drawString(this.font, Component.literal(drawName), textX, textY, 0xFFE6E6E6, false);
			guiGraphics.drawString(this.font, Component.literal(countText), templatesListX + templatesListW - 6 - countW, textY, TEXT_SUBTLE, false);
		}

		if (templates.size() > templatesVisibleRows) {
			int trackX = templatesListX + templatesListW - 3;
			int trackY0 = templatesListY + 1;
			int trackY1 = templatesListY + templatesListH - 1;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) templatesVisibleRows / (double) templates.size() * trackH));
			int maxRow = Math.max(1, templates.size() - templatesVisibleRows);
			int thumbY = trackY0 + (int) Math.round((templatesScrollRow / (double) maxRow) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}
	}

	private void buildHoplitePage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Hoplite");
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		y = addHeader(y, "Auto supply drop");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Enabled",
			"Automatically creates supply drop waypoints.",
			() -> cfg.hopliteAutoSupplyDropWaypoints,
			v -> {
				cfg.hopliteAutoSupplyDropWaypoints = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		GlassyButton supplyDropAppearance = new GlassyButton(0, 0, 10, btnH, Component.literal("Edit"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.SUPPLY_DROP));
			}
		});
		y = addSettingRow(y, btnH, rowGap, "Appearance", "How these waypoints render in-world.", supplyDropAppearance);
		y += 10;

		y = addHeader(y, "Auto pick");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Enabled",
			"Creates a waypoint when you auto-pick an item.",
			() -> cfg.hopliteAutoPickCreatesWaypoint,
			v -> {
				cfg.hopliteAutoPickCreatesWaypoint = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		GlassyButton autoPickAppearance = new GlassyButton(0, 0, 10, btnH, Component.literal("Edit"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.AUTO_PICK));
			}
		});
		addSettingRow(y, btnH, rowGap, "Appearance", "How these waypoints render in-world.", autoPickAppearance);
	}

	private void buildImportPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Import");
		GlassyButton xaeroImport = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new com.wwaypoints.importers.xaero.XaeroImportScreen(this));
			}
		});
		y = addSettingRow(y, btnH, rowGap, "Xaero minimap", "Imports Xaero minimap waypoints (.minecraft/xaero/minimap).", xaeroImport);
		putTip(xaeroImport, "Read-only: does not modify Xaero files.");
	}

	private void captureContentBaseY() {
		contentBaseY.clear();
		contentBaseActive.clear();
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget w)) continue;
			int y = w.getY();
			// Exclude non-content widgets (sidebar + fixed footer buttons) from scrolling.
			if (y < contentTop) continue;
			if (fixedWidgets.contains(w)) continue;
			contentBaseY.put(w, y);
			contentBaseActive.put(w, w.active);
		}
	}

	private void recomputeContentScrollBounds() {
		int viewH = Math.max(1, contentBottom - contentTop);
		int maxY = contentTop;
		for (Map.Entry<AbstractWidget, Integer> e : contentBaseY.entrySet()) {
			AbstractWidget w = e.getKey();
			int by = e.getValue();
			maxY = Math.max(maxY, by + w.getHeight());
		}
		int contentH = Math.max(0, maxY - contentTop);
		contentMaxScroll = Math.max(0, contentH - viewH + 8);
		contentScroll = Mth.clamp(contentScroll, 0, contentMaxScroll);
	}

	private void applyContentScroll() {
		for (Map.Entry<AbstractWidget, Integer> e : contentBaseY.entrySet()) {
			AbstractWidget w = e.getKey();
			int by = e.getValue();
			int ny = by - contentScroll;
			w.setY(ny);
			boolean visible = ny + w.getHeight() >= contentTop && ny <= contentBottom;
			w.visible = visible;
			boolean baseActive = contentBaseActive.getOrDefault(w, Boolean.TRUE);
			w.active = visible && baseActive;
		}
	}

	private int addHeader(int y, String text) {
		headers.add(new Header(y, text));
		return y + 16;
	}

	private int controlWidthForRows() {
		return Math.min(260, Math.max(160, (int) Math.round(panelWidth * 0.42)));
	}

	private int addSettingRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
		int pad = 14;
		int controlW = controlWidthForRows();
		int controlX = panelRight - pad - controlW;
		int labelX = panelLeft + pad;
		int labelW = Math.max(0, controlX - labelX - 10);

		if (control != null) {
			control.setX(controlX);
			control.setY(y);
			control.setWidth(controlW);
			control.setHeight(rowH);
			addRenderableWidget(control);
		}
		addRowText(y, label, description, labelX, labelW);
		return y + rowH + rowGap;
	}

	private int addToggleRow(int y, int rowH, int rowGap, String label, String description, java.util.function.BooleanSupplier getter, java.util.function.Consumer<Boolean> setter, boolean enabled) {
		int pad = 14;
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int toggleX = panelRight - pad - toggleW;
		int labelX = panelLeft + pad;
		int labelW = Math.max(0, toggleX - labelX - 10);

		GlassyToggle toggle = new GlassyToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);
		addRowText(y, label, description, labelX, labelW);
		return y + rowH + rowGap;
	}

	private void addRowText(int y, String label, String description, int x, int w) {
		if (label == null) label = "";
		if (description != null && description.isBlank()) description = null;
		rowTexts.add(new RowText(y, label, description, x, Math.max(0, w)));
	}

	private void renderRowTexts(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null) {
			return;
		}
		for (RowText row : rowTexts) {
			int yy = row.y - contentScroll;
			if (yy + 14 < contentTop || yy > contentBottom) {
				continue;
			}
			int x = row.x;
			int w = row.w;

			String label = row.label != null ? row.label : "";
			if (w > 0 && this.font.width(label) > w && w > this.font.width("…")) {
				label = this.font.plainSubstrByWidth(label, w - this.font.width("…")) + "…";
			}
			guiGraphics.drawString(this.font, Component.literal(label), x, yy + 2, GlassyTheme.TEXT, false);

			if (row.description != null && !row.description.isBlank()) {
				String desc = row.description;
				if (w > 0 && this.font.width(desc) > w && w > this.font.width("…")) {
					desc = this.font.plainSubstrByWidth(desc, w - this.font.width("…")) + "…";
				}
				guiGraphics.drawString(this.font, Component.literal(desc), x, yy + 12, GlassyTheme.TEXT_SUBTLE, false);
			}
		}
	}

	private float computeUiScale() {
		// Prefer fitting to smaller scaled resolutions (higher GUI scales) by shrinking our spacing slightly.
		if (this.width <= 0) return 1.0f;
		float t = this.width / 520.0f;
		return Math.max(0.75f, Math.min(1.0f, t));
	}

	private void renderFocusOutlines(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		int thickness = screenScale < 1.0f ? Math.max(1, (int) Math.ceil(1.0f / screenScale)) : 1;
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget widget)) {
				continue;
			}
			if (!widget.visible || !widget.active) {
				continue;
			}
			boolean hovered = widget.isMouseOver(mouseX, mouseY);
			if (!hovered && !widget.isFocused()) {
				continue;
			}
			renderThickOutline(guiGraphics, widget.getX() - 1, widget.getY() - 1, widget.getWidth() + 2, widget.getHeight() + 2, ACCENT_DIM, thickness);
		}
	}

	private static void renderThickOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color, int thickness) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int t = Math.max(1, thickness);
		int x2 = x + w;
		int y2 = y + h;
		// Top/bottom
		guiGraphics.fill(x, y, x2, Math.min(y2, y + t), color);
		guiGraphics.fill(x, Math.max(y, y2 - t), x2, y2, color);
		// Left/right
		guiGraphics.fill(x, y, Math.min(x2, x + t), y2, color);
		guiGraphics.fill(Math.max(x, x2 - t), y, x2, y2, color);
	}

	private int scFloor(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private int scCeil(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private boolean runWithScrollableWidgetsDisabledIfOutside(double mouseY, java.util.function.BooleanSupplier action) {
		if (action == null) {
			return false;
		}
		if (mouseY >= contentTop && mouseY <= contentBottom) {
			return action.getAsBoolean();
		}
		java.util.ArrayList<AbstractWidget> disabled = new java.util.ArrayList<>();
		java.util.ArrayList<Boolean> prev = new java.util.ArrayList<>();
		for (AbstractWidget w : contentBaseY.keySet()) {
			if (w == null) continue;
			disabled.add(w);
			prev.add(w.active);
			w.active = false;
		}
		try {
			return action.getAsBoolean();
		} finally {
			for (int i = 0; i < disabled.size(); i++) {
				disabled.get(i).active = prev.get(i);
			}
		}
	}


	private static Component onOffLabel(String label, boolean enabled) {
		return Component.literal(label + ": ")
			.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	private static Component onOffLabel(Component label, boolean enabled) {
		net.minecraft.network.chat.MutableComponent base = (label != null ? label.copy() : Component.empty().copy())
			.append(Component.literal(": "));
		return base.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	private static com.wwaypoints.client.WwConfig.WaypointRenderMode nextRenderMode(com.wwaypoints.client.WwConfig.WaypointRenderMode cur) {
		com.wwaypoints.client.WwConfig.WaypointRenderMode mode = cur != null ? cur : com.wwaypoints.client.WwConfig.WaypointRenderMode.ALL;
		return switch (mode) {
			case ALL -> com.wwaypoints.client.WwConfig.WaypointRenderMode.LABELS_ONLY;
			case LABELS_ONLY -> com.wwaypoints.client.WwConfig.WaypointRenderMode.BLOCKS_ONLY;
			case BLOCKS_ONLY -> com.wwaypoints.client.WwConfig.WaypointRenderMode.NONE;
			case NONE -> com.wwaypoints.client.WwConfig.WaypointRenderMode.ALL;
		};
	}

	private static Component renderModeLabel() {
		com.wwaypoints.client.WwConfig.WaypointRenderMode mode = wWaypointsClient.getConfig().waypointRenderMode;
		mode = mode != null ? mode : com.wwaypoints.client.WwConfig.WaypointRenderMode.ALL;
		return Component.literal("Render Waypoints: " + switch (mode) {
			case ALL -> "Render All";
			case LABELS_ONLY -> "Labels Only";
			case BLOCKS_ONLY -> "Blocks Only";
			case NONE -> "None";
		});
	}

	private static WwConfig.RandomColorsMode nextRandomColorsMode(WwConfig.RandomColorsMode cur) {
		WwConfig.RandomColorsMode mode = cur != null ? cur : WwConfig.RandomColorsMode.ON;
		return switch (mode) {
			case ON -> WwConfig.RandomColorsMode.CLUMPS_ONLY;
			case CLUMPS_ONLY -> WwConfig.RandomColorsMode.OFF;
			case OFF -> WwConfig.RandomColorsMode.ON;
		};
	}

	private static Component randomColorsModeLabel() {
		WwConfig.RandomColorsMode mode = wWaypointsClient.getConfig().randomColorsMode;
		mode = mode != null ? mode : WwConfig.RandomColorsMode.ON;
		return Component.literal("Random Colors: " + switch (mode) {
			case ON -> "Always";
			case CLUMPS_ONLY -> "Clumps Only";
			case OFF -> "Never";
		});
	}

	private void showStatus(Component message, ChatFormatting color) {
		this.statusMessage = message.copy().withStyle(color);
		this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
	}

	private void exportConfigToClipboard() {
		if (this.minecraft == null || this.minecraft.keyboardHandler == null) {
			showStatus(Component.literal("Clipboard not available."), ChatFormatting.RED);
			return;
		}
		String json = com.wwaypoints.client.WwConfigStorage.toJson(wWaypointsClient.getConfig());
		this.minecraft.keyboardHandler.setClipboard(json);
		showStatus(Component.literal("Exported settings to clipboard."), ChatFormatting.GREEN);
	}

	private void importConfigFromClipboard() {
		if (this.minecraft == null || this.minecraft.keyboardHandler == null) {
			showStatus(Component.literal("Clipboard not available."), ChatFormatting.RED);
			return;
		}
		String text = this.minecraft.keyboardHandler.getClipboard();
		com.wwaypoints.client.WwConfig cfg;
		try {
			cfg = com.wwaypoints.client.WwConfigStorage.fromJson(text);
		} catch (Exception e) {
			cfg = null;
		}
		if (cfg == null) {
			showStatus(Component.literal("Invalid JSON in clipboard."), ChatFormatting.RED);
			return;
		}
		wWaypointsClient.applyConfig(cfg);
		showStatus(Component.literal("Imported settings from clipboard."), ChatFormatting.GREEN);
		init();
	}

	private void putTip(AbstractWidget widget, String... lines) {
		if (widget == null || lines == null || lines.length == 0) {
			return;
		}
		List<Component> components = new ArrayList<>();
		for (String line : lines) {
			if (line == null || line.isBlank()) continue;
			components.add(Component.literal(line));
		}
		if (components.isEmpty()) {
			return;
		}
		tooltips.put(widget, components);
	}

	private void putTip(AbstractWidget widget, Component... lines) {
		if (widget == null || lines == null || lines.length == 0) {
			return;
		}
		List<Component> components = new ArrayList<>();
		for (Component line : lines) {
			if (line == null) continue;
			String s = line.getString();
			if (s == null || s.isBlank()) continue;
			components.add(line);
		}
		if (components.isEmpty()) {
			return;
		}
		tooltips.put(widget, components);
	}

	private void renderTooltips(GuiGraphics guiGraphics, int hoverMouseX, int hoverMouseY, int tooltipMouseX, int tooltipMouseY) {
		for (Map.Entry<AbstractWidget, List<Component>> entry : tooltips.entrySet()) {
			AbstractWidget widget = entry.getKey();
			if (widget == null || !widget.visible || !widget.isMouseOver(hoverMouseX, hoverMouseY)) {
				continue;
			}
			guiGraphics.setComponentTooltipForNextFrame(this.font, entry.getValue(), tooltipMouseX, tooltipMouseY);
			return;
		}
	}

	private static String keyName(net.minecraft.client.KeyMapping mapping) {
		if (mapping == null) {
			return "?";
		}
		Component c = mapping.getTranslatedKeyMessage();
		String s = c != null ? c.getString() : null;
		return (s == null || s.isBlank()) ? "?" : s;
	}

	private static Integer parseRgb(String hex) {
		if (hex == null) return null;
		String s = hex.trim();
		if (s.startsWith("#")) s = s.substring(1);
		if (s.length() != 6) return null;
		try {
			return Integer.parseInt(s, 16) & 0xFFFFFF;
		} catch (Exception ignored) {
			return null;
		}
	}

	private static int clampPercent(int value) {
		return Math.max(0, Math.min(100, value));
	}

	private static final class DefaultPercentSlider extends AbstractSliderButton {
		private final IntSupplier getter;
		private final IntConsumer setter;
		private final IntFunction<Component> label;

		private DefaultPercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.label = label;
			int v = getter != null ? getter.getAsInt() : -1;
			this.value = v < 0 ? 0.5 : Mth.clamp(v / 100.0, 0.0, 1.0);
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			int v = getter != null ? getter.getAsInt() : -1;
			this.setMessage(label != null ? label.apply(v) : Component.literal("Opacity"));
		}

		@Override
		protected void applyValue() {
			int v = (int) Math.round(this.value * 100.0);
			v = clampPercent(v);
			if (setter != null) {
				setter.accept(v);
			}
			updateMessage();
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.value, this.getMessage(), this.active, this.isHovered);
		}
	}

	private static final class PercentSlider extends AbstractSliderButton {
		private final IntConsumer setter;
		private final IntFunction<Component> label;

		private PercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label) {
			super(x, y, width, height, label.apply(clampPercent(getter.getAsInt())), clampPercent(getter.getAsInt()) / 100.0);
			this.setter = setter;
			this.label = label;
		}

		@Override
		protected void updateMessage() {
			int pct = (int) Math.round(this.value * 100.0);
			this.setMessage(label.apply(clampPercent(pct)));
		}

		@Override
		protected void applyValue() {
			int pct = (int) Math.round(this.value * 100.0);
			setter.accept(clampPercent(pct));
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.value, this.getMessage(), this.active, this.isHovered);
		}
	}

	private static final class RangedFloatSlider extends AbstractSliderButton {
		private final java.util.function.Supplier<Float> getter;
		private final java.util.function.Consumer<Float> setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.Function<Float, Component> label;

		private RangedFloatSlider(
			int x,
			int y,
			int width,
			int height,
			java.util.function.Supplier<Float> getter,
			java.util.function.Consumer<Float> setter,
			float min,
			float max,
			float step,
			java.util.function.Function<Float, Component> label
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step;
			this.label = label;
			float v = clamp(getter.get(), min, max);
			this.value = (v - min) / Math.max(0.0001f, (max - min));
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			float raw = (float) (min + (max - min) * this.value);
			float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
			float clamped = clamp(stepped, min, max);
			float denom = Math.max(0.0001f, (max - min));
			this.value = (clamped - min) / denom;
			this.setMessage(label.apply(clamped));
		}

		@Override
		protected void applyValue() {
			float raw = (float) (min + (max - min) * this.value);
			float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
			float clamped = clamp(stepped, min, max);
			float denom = Math.max(0.0001f, (max - min));
			this.value = (clamped - min) / denom;
			setter.accept(clamped);
		}

		private static float clamp(float v, float min, float max) {
			return Math.max(min, Math.min(max, v));
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.value, this.getMessage(), this.active, this.isHovered);
		}
	}

	private static void renderGlassySlider(
		GuiGraphics guiGraphics,
		int mouseX,
		int mouseY,
		int x,
		int y,
		int w,
		int h,
		double value,
		Component message,
		boolean active,
		boolean hovered
	) {
		int bg;
		if (!active) {
			bg = GlassyTheme.CONTROL_BG_DISABLED;
		} else if (hovered) {
			bg = GlassyTheme.CONTROL_BG_HOVER;
		} else {
			bg = GlassyTheme.CONTROL_BG;
		}
		int border = (hovered && active) ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER;
		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, border);

		int pad = 6;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = y + h - 7;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, 0x40FFFFFF);

		int knobW = 6;
		int knobH = 7;
		int knobMin = trackX0;
		int knobMax = Math.max(knobMin, trackX1 - knobW);
		int knobX = (int) Math.round(Mth.lerp(Mth.clamp(value, 0.0, 1.0), knobMin, knobMax));
		int knobY = trackY - 2;
		int knob = active ? GlassyTheme.ACCENT : 0x70FFFFFF;
		guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
		guiGraphics.renderOutline(knobX, knobY, knobW, knobH, 0x80FFFFFF);

		if (message != null) {
			int color = active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE;
			var font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, y + 4, color);
		}
	}
}
