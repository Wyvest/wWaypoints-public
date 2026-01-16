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
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

public class WwSettingsScreen extends Screen {
	private static final int ACCENT = 0xFF4C9AFF;
	private static final int ACCENT_DIM = 0x804C9AFF;
	private static final int TEXT_MUTED = 0xFFBFC7D0;
	private static final int TEXT_SUBTLE = 0xFF8FA0B3;
	private static final int PANEL_BG = 0x50000000;
	private static final int HEADER_BG = 0x60000000;
	private static final String FILTER_ALL = "__all__";

	private enum Page {
		GENERAL("General"),
		WAYPOINTS("Waypoints"),
		DEFAULTS("Defaults"),
		DEFAULTS_SINGLE("Single"),
		DEFAULTS_CLUMP("Clump"),
		DEFAULTS_GROUP("Group"),
		DEFAULTS_APPLY("Apply to Existing"),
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

	private static List<SidebarEntry> sidebarEntries() {
		return List.of(
			new SidebarEntry(Page.GENERAL, 0),
			new SidebarEntry(Page.WAYPOINTS, 0),
			new SidebarEntry(Page.DEFAULTS, 0),
			new SidebarEntry(Page.DEFAULTS_SINGLE, 1),
			new SidebarEntry(Page.DEFAULTS_CLUMP, 1),
			new SidebarEntry(Page.DEFAULTS_GROUP, 1),
			new SidebarEntry(Page.DEFAULTS_APPLY, 1),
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
	private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
	private final Map<Page, Button> sidebarButtons = new EnumMap<>(Page.class);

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
	private Page lastPage = Page.GENERAL;
	private AbstractWidget fixedResetButton;
	private AbstractWidget fixedDoneButton;

	private enum DefaultsKind {
		SINGLE,
		CLUMP,
		GROUP
	}

	// Defaults > Apply to Existing state
	private String defaultsApplyTagId = FILTER_ALL;
	private String defaultsApplyGroupId = FILTER_ALL;
	private boolean defaultsApplyOnlyUnlocked = true;
	private boolean defaultsApplyScopeWaypoints = true;
	private boolean defaultsApplyScopeClumps = true;
	private boolean defaultsApplyScopeGroups = true;
	private boolean defaultsApplyDisplayMode = true;
	private boolean defaultsApplyLabel = true;
	private boolean defaultsApplyBlock = true;
	private boolean defaultsApplyColor = true;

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
		if (lastPage != page) {
			contentScroll = 0;
			lastPage = page;
		}

		this.clearWidgets();
		tooltips.clear();
		headers.clear();
		fixedWidgets.clear();
		contentBaseY.clear();
		sidebarButtons.clear();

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

		int sidebarTop = panelTop + 2;
		int sidebarBtnH = 18;
		int sidebarPad = 6;
		int sidebarY = sidebarTop + sidebarPad + headerHeight + headerGap;
		int sy = sidebarY;
		int indentStep = Math.max(10, Math.round(12 * ui));
		for (SidebarEntry entry : sidebarEntries()) {
			Page captured = entry.page;
			int indent = entry.indentLevel * indentStep;
			int bx = sidebarLeft + indent;
			int bw = Math.max(1, sidebarWidth - indent);
			Button btn = Button.builder(Component.literal(captured.label), b -> {
				if (page != captured) {
					page = captured;
					init();
				}
			}).bounds(bx, sy, bw, sidebarBtnH).build();
			addRenderableWidget(btn);
			fixedWidgets.add(btn);
			sidebarButtons.put(captured, btn);
			sy += sidebarBtnH + 2;
		}

		contentTop = panelTop + 2 + headerHeight + headerGap;
		buildPageContent(contentTop, btnH, rowGap);

		int bottomBtnH = btnH;
		int bottomMargin = Math.max(10, Math.round(12 * ui));
		int bottomGap = Math.max(8, Math.round(10 * ui));
		int doneY = this.height - bottomMargin - bottomBtnH;
		int fixedY = doneY - bottomGap - bottomBtnH;
		contentBottom = fixedY - Math.max(6, Math.round(8 * ui));

		Button resetButton = Button.builder(Component.literal("Reset This Page"), b -> {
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
		}).bounds(panelLeft, fixedY, panelWidth, bottomBtnH).build();
		resetButton.active = canResetPage(page);
		addRenderableWidget(resetButton);
		putTip(resetButton, "Resets settings owned by this page to defaults.");
		fixedResetButton = resetButton;
		fixedWidgets.add(resetButton);

		Button resetAllButton = Button.builder(Component.literal("Reset All Settings"), b -> {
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
		}).bounds(sidebarLeft, fixedY, sidebarWidth, bottomBtnH).build();
		addRenderableWidget(resetAllButton);
		putTip(resetAllButton, "Resets all wWaypoints settings to defaults.");
		fixedWidgets.add(resetAllButton);

		Button doneButton = Button.builder(Component.literal("Done"), b -> closeScreen())
			.bounds(this.width / 2 - 40, doneY, 80, bottomBtnH).build();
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
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);

		guiGraphics.fill(panelLeft - 6, panelTop - 6, panelRight + 6, panelBottom, PANEL_BG);
		guiGraphics.hLine(panelLeft - 6, panelRight + 6, panelTop - 6, 0x404C9AFF);
		guiGraphics.fill(panelLeft - 6, panelTop - 6, panelRight + 6, panelTop + 18, HEADER_BG);
		guiGraphics.hLine(panelLeft - 6, panelRight + 6, panelTop + 18, 0x204C9AFF);

		guiGraphics.fill(sidebarLeft - 6, panelTop - 6, sidebarRight + 6, panelBottom, PANEL_BG);
		guiGraphics.hLine(sidebarLeft - 6, sidebarRight + 6, panelTop - 6, 0x404C9AFF);
		guiGraphics.fill(sidebarLeft - 6, panelTop - 6, sidebarRight + 6, panelTop + 18, HEADER_BG);
		guiGraphics.hLine(sidebarLeft - 6, sidebarRight + 6, panelTop + 18, 0x204C9AFF);

		applyContentScroll();

		Button selected = sidebarButtons.get(page);
		if (selected != null) {
			guiGraphics.fill(selected.getX() - 2, selected.getY(), selected.getX() + selected.getWidth() + 2, selected.getY() + selected.getHeight(), 0x40335468);
		}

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

		guiGraphics.enableScissor(scFloor(panelLeft - 6), scFloor(contentTop), scCeil(panelRight + 6), scCeil(contentBottom));
		if (page == Page.TEMPLATES) {
			renderTemplatesList(guiGraphics, mx, my);
		}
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
			guiGraphics.drawString(this.font, Component.literal(header.text), panelLeft, yy, ACCENT, false);
		}

		if (statusMessage != null && System.currentTimeMillis() < statusMessageUntilMs) {
			guiGraphics.drawCenteredString(this.font, statusMessage, this.width / 2, this.height - 72, 0xFFFFFFFF);
		}

		renderFocusOutlines(guiGraphics, mx, my);
		guiGraphics.pose().popMatrix();
		// Tooltips are rendered after Screen#render returns; schedule them in unscaled screen space.
		renderTooltips(guiGraphics, mx, my, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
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

				Button sneakTargetToggle = Button.builder(onOffLabel("Sneak Targets Block", wWaypointsClient.getConfig().sneakTargetedBlockInteractions), b -> {
					wWaypointsClient.getConfig().sneakTargetedBlockInteractions = !wWaypointsClient.getConfig().sneakTargetedBlockInteractions;
					b.setMessage(onOffLabel("Sneak Targets Block", wWaypointsClient.getConfig().sneakTargetedBlockInteractions));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(sneakTargetToggle);
				putTip(sneakTargetToggle,
					"When ON and you are sneaking, the waypoint hotkeys act on the targeted block instead of the block below your feet.",
					"Applies to creating/toggling waypoints and opening the waypoint menu.");
				y += btnH + rowGap;

				Button deathWaypoints = Button.builder(onOffLabel("Death Waypoints", wWaypointsClient.getConfig().deathWaypoints), b -> {
					wWaypointsClient.getConfig().deathWaypoints = !wWaypointsClient.getConfig().deathWaypoints;
					b.setMessage(onOffLabel("Death Waypoints", wWaypointsClient.getConfig().deathWaypoints));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(deathWaypoints);
				putTip(deathWaypoints, "When ON, dying creates a temporary waypoint at your death location.", "It fades out and deletes when you get close.");
				y += btnH + rowGap;


			}
			case WAYPOINTS -> {
				y = addHeader(y, "Waypoints");

				y = addHeader(y, "Rendering");

				Button renderWaypointsModeButton = Button.builder(renderModeLabel(), b -> {
					wWaypointsClient.getConfig().waypointRenderMode = nextRenderMode(wWaypointsClient.getConfig().waypointRenderMode);
					b.setMessage(renderModeLabel());
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(renderWaypointsModeButton);
				putTip(renderWaypointsModeButton,
					"Render All: blocks + icon + text",
					"Labels Only: text labels only",
					"Blocks Only: blocks + icon only",
					"None: render nothing");
				y += btnH + rowGap + 10;

				y = addHeader(y, "Block Rendering");

				Button throughWallsToggleButton = Button.builder(onOffLabel("Block Through Walls", wWaypointsClient.getConfig().renderThroughWalls), b -> {
					wWaypointsClient.getConfig().renderThroughWalls = !wWaypointsClient.getConfig().renderThroughWalls;
					b.setMessage(onOffLabel("Block Through Walls", wWaypointsClient.getConfig().renderThroughWalls));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(throughWallsToggleButton);
				putTip(throughWallsToggleButton, "When ON, block highlights draw through blocks.", "Labels always draw through blocks.");
				y += btnH + rowGap;

				AbstractSliderButton outlineOpacitySlider = new PercentSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().outlineOpacityPercent,
					v -> {
						wWaypointsClient.getConfig().outlineOpacityPercent = v;
						wWaypointsClient.saveConfig();
					},
					v -> Component.literal("Outline Opacity: " + v + "%")
				);
				addRenderableWidget(outlineOpacitySlider);
				putTip(outlineOpacitySlider, "How opaque waypoint outlines are.", "0% = invisible, 100% = solid.");
				y += btnH + rowGap;

				AbstractSliderButton fillOpacitySlider = new PercentSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().fillOpacityPercent,
					v -> {
						wWaypointsClient.getConfig().fillOpacityPercent = v;
						wWaypointsClient.saveConfig();
					},
					v -> Component.literal("Fill Opacity: " + v + "%")
				);
				addRenderableWidget(fillOpacitySlider);
				putTip(fillOpacitySlider, "How opaque waypoint fills are.", "0% = invisible, 100% = solid.");
				y += btnH + rowGap;

				AbstractSliderButton outlineThicknessSlider = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().outlineThickness,
					v -> {
						wWaypointsClient.getConfig().outlineThickness = v;
						wWaypointsClient.saveConfig();
					},
					0.0f,
					10.0f,
					0.5f,
					v -> Component.literal(String.format(Locale.ROOT, "Outline Thickness: %.1f", v))
				);
				addRenderableWidget(outlineThicknessSlider);
				putTip(outlineThicknessSlider, "Thickness of the waypoint outline.", "Higher = thicker border.");
				y += btnH + rowGap + 10;

				y = addHeader(y, "Colors");

				Button randomColorsToggle = Button.builder(randomColorsModeLabel(), b -> {
					wWaypointsClient.getConfig().randomColorsMode = nextRandomColorsMode(wWaypointsClient.getConfig().randomColorsMode);
					b.setMessage(randomColorsModeLabel());
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(randomColorsToggle);
				putTip(randomColorsToggle,
					"Always: random colors for waypoints + clumps (distinct palettes).",
					"Clumps Only: clumps random, singles white.",
					"Never: singles white, clumps grayscale.");
				y += btnH + rowGap + 10;

				y = addHeader(y, "Label Customization");

				AbstractSliderButton labelEyeOffset = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().labelEyeOffset,
					v -> {
						wWaypointsClient.getConfig().labelEyeOffset = v;
						wWaypointsClient.saveConfig();
					},
					0.0f,
					8.0f,
					0.05f,
					v -> Component.literal(String.format(Locale.ROOT, "Label Height: %.2f blocks", v))
				);
				addRenderableWidget(labelEyeOffset);
				putTip(labelEyeOffset, "How high labels render above their waypoint position.");
				y += btnH + rowGap;

				AbstractSliderButton labelFade = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().labelFadeOutRange,
					v -> {
						wWaypointsClient.getConfig().labelFadeOutRange = v;
						wWaypointsClient.saveConfig();
					},
					0.10f,
					5.00f,
					0.10f,
					v -> Component.literal(String.format(Locale.ROOT, "Label Fade Out Range: %.1f blocks", v))
				);
				addRenderableWidget(labelFade);
				putTip(labelFade, "Within this distance, labels fully disappear.", "Default: 1.0 blocks.");
				y += btnH + rowGap + 10;

				y = addHeader(y, "Label Stylist");

				Button stylistButton = Button.builder(Component.literal("Open Label Stylist..."), b -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new WaypointStylistScreen(this));
					}
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(stylistButton);
				putTip(stylistButton, "Edit global label defaults with a live in-game preview.");
			}
			case ADVANCED -> {
				y = addHeader(y, "Advanced");

				AbstractSliderButton groupCollapseDistanceSlider = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().groupCollapseDistance,
					v -> {
						wWaypointsClient.getConfig().groupCollapseDistance = v;
						wWaypointsClient.saveConfig();
					},
					8.0f,
					128.0f,
					1.0f,
					v -> Component.literal(String.format(Locale.ROOT, "Group Collapse: %.0f blocks", v))
				);
				addRenderableWidget(groupCollapseDistanceSlider);
				putTip(groupCollapseDistanceSlider,
					"When a waypoint is inside a group, it fades out past this distance.",
					"Outside this range, the group marker renders instead (if configured).");
				y += btnH + rowGap;

				Button ignoreFovToggle = Button.builder(onOffLabel(Component.translatable("wwaypoints.setting.zoom_with_fov"), wWaypointsClient.getConfig().ignoreFov), b -> {
					WwConfig cfg = wWaypointsClient.getConfig();
					cfg.ignoreFov = !cfg.ignoreFov;
					if (cfg.ignoreFov) {
						Minecraft mc = Minecraft.getInstance();
						if (mc != null && mc.options != null) {
							cfg.ignoreFovBaselineDeg = (float) mc.options.fov().get();
						}
					}
					b.setMessage(onOffLabel(Component.translatable("wwaypoints.setting.zoom_with_fov"), cfg.ignoreFov));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(ignoreFovToggle);
				putTip(ignoreFovToggle, Component.translatable("wwaypoints.setting.zoom_with_fov.tip"));
				y += btnH + rowGap + 10;

				y = addHeader(y, "Hide keybind threshold");

				EditBox hideThreshold = new EditBox(this.font, panelLeft, y, panelWidth, btnH, Component.literal("Hide threshold"));
				hideThreshold.setValue(Integer.toString(Math.max(0, wWaypointsClient.getConfig().hideWaypointsDistanceThreshold)));
				hideThreshold.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
				hideThreshold.setResponder(s -> {
					if (s == null || s.isEmpty()) {
						return;
					}
					try {
						int v = Integer.parseInt(s);
						v = Math.max(0, Math.min(100_000, v));
						wWaypointsClient.getConfig().hideWaypointsDistanceThreshold = v;
						wWaypointsClient.saveConfig();
					} catch (NumberFormatException ignored) {
					}
				});
				addRenderableWidget(hideThreshold);
				putTip(hideThreshold,
					"When the Hide Waypoints keybind is active, waypoints farther than this distance are hidden.",
					"0 = hide all waypoints.");
				y += btnH + rowGap + 10;

				y = addHeader(y, "UI scale");

				final AbstractSliderButton menuScaleSlider = new RangedFloatSlider(panelLeft, 0, panelWidth, btnH,
					() -> wWaypointsClient.getConfig().waypointMenuGuiScale,
					v -> {
						wWaypointsClient.getConfig().waypointMenuGuiScale = v;
						wWaypointsClient.saveConfig();
					},
					1.0f,
					5.0f,
					1.0f,
					v -> Component.literal(String.format(Locale.ROOT, "Waypoint UI Scale: %d", Math.round(v)))
				);
				menuScaleSlider.active = wWaypointsClient.getConfig().ignoreMinecraftGuiScale;

				Button ignoreGuiScaleToggle = Button.builder(onOffLabel("Ignore Minecraft GUI Scale", wWaypointsClient.getConfig().ignoreMinecraftGuiScale), b -> {
					wWaypointsClient.getConfig().ignoreMinecraftGuiScale = !wWaypointsClient.getConfig().ignoreMinecraftGuiScale;
					b.setMessage(onOffLabel("Ignore Minecraft GUI Scale", wWaypointsClient.getConfig().ignoreMinecraftGuiScale));
					menuScaleSlider.active = wWaypointsClient.getConfig().ignoreMinecraftGuiScale;
					wWaypointsClient.saveConfig();
					init();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(ignoreGuiScaleToggle);
				putTip(ignoreGuiScaleToggle,
					"When ON, waypoint-related menus use the configured UI scale instead of Minecraft's GUI scale.",
					"Useful at large GUI scales where menus may not fit on screen.");
				y += btnH + rowGap;

				menuScaleSlider.setX(panelLeft);
				menuScaleSlider.setY(y);
				menuScaleSlider.setWidth(panelWidth);
				addRenderableWidget(menuScaleSlider);
				putTip(menuScaleSlider, "Only used when Ignore Minecraft GUI Scale is ON.", "Lower = more screen space.", "Higher = bigger UI.");
				y += btnH + rowGap + 10;

				y = addHeader(y, "Extras (Non-waypoints)");

				Button toggleSneakImprovementsToggle = Button.builder(onOffLabel("Toggle Sneak Improvements", wWaypointsClient.getConfig().toggleSneakImprovements), b -> {
					wWaypointsClient.getConfig().toggleSneakImprovements = !wWaypointsClient.getConfig().toggleSneakImprovements;
					b.setMessage(onOffLabel("Toggle Sneak Improvements", wWaypointsClient.getConfig().toggleSneakImprovements));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(toggleSneakImprovementsToggle);
				putTip(toggleSneakImprovementsToggle,
					Component.literal("When ON, toggle sneak stays active in GUIs and improves right click interactions while toggle-sneaking."),
					Component.literal("When OFF, toggle sneak does not apply while a GUI is open."),
					Component.literal("Use at your own risk").withStyle(ChatFormatting.YELLOW),
					Component.literal("This may behave differently on some servers. If you run into issues, turn it off.").withStyle(ChatFormatting.GRAY)
				);
				y += btnH + rowGap;

				Button signGuiToggle = Button.builder(onOffLabel("Sign GUI Popup", wWaypointsClient.getConfig().signGuiPopup), b -> {
					wWaypointsClient.getConfig().signGuiPopup = !wWaypointsClient.getConfig().signGuiPopup;
					b.setMessage(onOffLabel("Sign GUI Popup", wWaypointsClient.getConfig().signGuiPopup));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(signGuiToggle);
				putTip(signGuiToggle, "When OFF, placing signs will not open the sign editor.");
				y += btnH + rowGap;

				Button hiddenEffectsToggle = Button.builder(onOffLabel("Show Hidden Potion Effects (HUD)", wWaypointsClient.getConfig().showHiddenPotionEffectsOnHud), b -> {
					wWaypointsClient.getConfig().showHiddenPotionEffectsOnHud = !wWaypointsClient.getConfig().showHiddenPotionEffectsOnHud;
					b.setMessage(onOffLabel("Show Hidden Potion Effects (HUD)", wWaypointsClient.getConfig().showHiddenPotionEffectsOnHud));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(hiddenEffectsToggle);
				putTip(hiddenEffectsToggle, "When ON, effects with hideParticles=true still show on the HUD.", "When OFF, vanilla behavior hides them.");
				y += btnH + rowGap + 10;
			}
			case DEFAULTS -> buildDefaultsLandingPage(startY, btnH, rowGap);
			case DEFAULTS_SINGLE -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.SINGLE);
			case DEFAULTS_CLUMP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.CLUMP);
			case DEFAULTS_GROUP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.GROUP);
			case DEFAULTS_APPLY -> buildDefaultsApplyPage(startY, btnH, rowGap);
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
			case DEFAULTS, DEFAULTS_APPLY, TEMPLATES, IMPORT -> false;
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
			case DEFAULTS, DEFAULTS_APPLY, TEMPLATES, IMPORT -> {
			}
		}
	}

	private void buildDefaultsLandingPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Defaults");

		Button hint = Button.builder(Component.literal("Select a Defaults page in the sidebar"), b -> {})
			.bounds(panelLeft, y, panelWidth, btnH).build();
		hint.active = false;
		addRenderableWidget(hint);
		putTip(hint, "Defaults control how newly created waypoints/clumps/groups look.", "Use Apply to Existing if you want to change existing items.");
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

		net.minecraft.client.gui.components.CycleButton.Builder<com.wwaypoints.client.Waypoint.DisplayMode> dmBuilder =
			net.minecraft.client.gui.components.CycleButton.builder(
				v -> Component.literal(switch (v) {
					case BOTH -> "Both";
					case LABEL_ONLY -> "Label only";
					case BLOCK_ONLY -> "Block only";
					case HIDDEN -> "Hidden";
				}),
				d.displayMode != null ? d.displayMode : com.wwaypoints.client.Waypoint.DisplayMode.BOTH
			);
		dmBuilder.withValues(List.of(
			com.wwaypoints.client.Waypoint.DisplayMode.BOTH,
			com.wwaypoints.client.Waypoint.DisplayMode.LABEL_ONLY,
			com.wwaypoints.client.Waypoint.DisplayMode.BLOCK_ONLY,
			com.wwaypoints.client.Waypoint.DisplayMode.HIDDEN
		));
		var displayMode = dmBuilder.create(panelLeft, y, panelWidth, btnH, Component.literal("Display Mode"), (b, v) -> {
			d.displayMode = v;
			if (v != null && v.includesLabel() && (d.labelType == null || d.labelType == com.wwaypoints.client.Waypoint.LabelType.NONE)) {
				d.labelType = com.wwaypoints.client.Waypoint.LabelType.INITIAL;
			}
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(displayMode);
		y += btnH + rowGap;

		boolean labelEnabled = d.displayMode != null && d.displayMode.includesLabel();
		if (labelEnabled) {
			net.minecraft.client.gui.components.CycleButton.Builder<com.wwaypoints.client.Waypoint.LabelType> ltBuilder =
				net.minecraft.client.gui.components.CycleButton.builder(
					v -> Component.literal(switch (v) {
						case TEXT -> "Text";
						case ICON -> "Icon";
						case INITIAL -> "Initial";
						case NONE -> "None";
					}),
					(d.labelType != null && d.labelType != com.wwaypoints.client.Waypoint.LabelType.NONE) ? d.labelType : com.wwaypoints.client.Waypoint.LabelType.INITIAL
				);
			ltBuilder.withValues(List.of(com.wwaypoints.client.Waypoint.LabelType.TEXT, com.wwaypoints.client.Waypoint.LabelType.ICON, com.wwaypoints.client.Waypoint.LabelType.INITIAL));
			var labelType = ltBuilder.create(panelLeft, y, panelWidth, btnH, Component.literal("Label Type"), (b, v) -> {
				d.labelType = v;
				wWaypointsClient.saveConfig();
			});
			addRenderableWidget(labelType);
			y += btnH + rowGap;
		}

		net.minecraft.client.gui.components.CycleButton.Builder<WwConfig.DefaultColorRule> crBuilder =
			net.minecraft.client.gui.components.CycleButton.builder(
				v -> Component.literal(switch (v) {
					case FIXED -> "Fixed";
					case RANDOM -> "Random";
					case INHERIT -> "Inherit";
				}),
				d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM
			);
		crBuilder.withValues(List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM, WwConfig.DefaultColorRule.INHERIT));
		var colorRule = crBuilder.create(panelLeft, y, panelWidth, btnH, Component.literal("Color Rule"), (b, v) -> {
			d.colorRule = v;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(colorRule);
		y += btnH + rowGap;

		boolean fixed = d.colorRule == WwConfig.DefaultColorRule.FIXED;
		if (fixed) {
			int sw = btnH;
			ColorSwatchButton swatch = new ColorSwatchButton(panelLeft, y, sw, () -> d.fixedColorRgb, () -> {
				if (this.minecraft == null) return;
				this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
					d.fixedColorRgb = rgb;
					wWaypointsClient.saveConfig();
				}));
			});
			addRenderableWidget(swatch);
			putTip(swatch, "Pick the fixed color for new items.");

			net.minecraft.client.gui.components.EditBox hex = new net.minecraft.client.gui.components.EditBox(this.font, panelLeft + sw + 6, y, Math.max(1, panelWidth - sw - 6), btnH, Component.literal("Hex"));
			hex.setHint(Component.literal("#RRGGBB"));
			hex.setValue(String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 0xFFFFFF));
			hex.setResponder(v -> {
				Integer parsed = parseRgb(v);
				if (parsed != null) {
					d.fixedColorRgb = parsed;
					wWaypointsClient.saveConfig();
				}
			});
			addRenderableWidget(hex);
			putTip(hex, "Optional: type a color hex code.");
			y += btnH + rowGap;
		}

		Button showDistance = Button.builder(onOffLabel("Show Distance", d.showDistance), b -> {
			d.showDistance = !d.showDistance;
			b.setMessage(onOffLabel("Show Distance", d.showDistance));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		showDistance.active = labelEnabled;
		addRenderableWidget(showDistance);
		if (!labelEnabled) {
			putTip(showDistance, "Disabled because Display Mode does not include labels.");
		}
		y += btnH + rowGap;

		boolean blockEnabled = d.displayMode != null && d.displayMode.includesBlock();
		Button blockThroughWalls = Button.builder(onOffLabel("Block Through Walls", d.blockThroughWalls), b -> {
			d.blockThroughWalls = !d.blockThroughWalls;
			b.setMessage(onOffLabel("Block Through Walls", d.blockThroughWalls));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		blockThroughWalls.active = blockEnabled;
		addRenderableWidget(blockThroughWalls);
		if (!blockEnabled) {
			putTip(blockThroughWalls, "Disabled because Display Mode does not include blocks.");
		}
		y += btnH + rowGap + 6;

		if (kind == DefaultsKind.CLUMP && cfg != null) {
			Button clumpEditDefault = Button.builder(onOffLabel("Edit clumps by default", cfg.clumpEditDefault), b -> {
				cfg.clumpEditDefault = !cfg.clumpEditDefault;
				b.setMessage(onOffLabel("Edit clumps by default", cfg.clumpEditDefault));
				wWaypointsClient.saveConfig();
			}).bounds(panelLeft, y, panelWidth, btnH).build();
			addRenderableWidget(clumpEditDefault);
			y += btnH + rowGap + 6;
		}

		if (kind == DefaultsKind.GROUP && cfg != null) {
			Button inherit = Button.builder(onOffLabel("New items inherit group defaults", cfg.newItemsInheritGroupDefaults), b -> {
				cfg.newItemsInheritGroupDefaults = !cfg.newItemsInheritGroupDefaults;
				b.setMessage(onOffLabel("New items inherit group defaults", cfg.newItemsInheritGroupDefaults));
				wWaypointsClient.saveConfig();
			}).bounds(panelLeft, y, panelWidth, btnH).build();
			addRenderableWidget(inherit);
			putTip(inherit, "When ON, newly created items inside a group inherit that group's defaults.");
			y += btnH + rowGap + 6;
		}

		Button extra = Button.builder(onOffLabel("Extra options", d.extraOptions), b -> {
			d.extraOptions = !d.extraOptions;
			b.setMessage(onOffLabel("Extra options", d.extraOptions));
			wWaypointsClient.saveConfig();
			init();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(extra);
		y += btnH + rowGap;

		if (d.extraOptions) {
			DefaultPercentSlider outlineOpacity = new DefaultPercentSlider(panelLeft, y, panelWidth, btnH,
				() -> d.outlineOpacityPercent,
				v -> {
					d.outlineOpacityPercent = v;
					wWaypointsClient.saveConfig();
				},
				v -> Component.literal("Outline Opacity: " + (v < 0 ? "Default" : (v + "%")))
			);
			outlineOpacity.active = blockEnabled;
			addRenderableWidget(outlineOpacity);
			if (!blockEnabled) {
				putTip(outlineOpacity, "Disabled because Display Mode does not include blocks.");
			}
			y += btnH + rowGap;

			DefaultPercentSlider fillOpacity = new DefaultPercentSlider(panelLeft, y, panelWidth, btnH,
				() -> d.fillOpacityPercent,
				v -> {
					d.fillOpacityPercent = v;
					wWaypointsClient.saveConfig();
				},
				v -> Component.literal("Fill Opacity: " + (v < 0 ? "Default" : (v + "%")))
			);
			fillOpacity.active = blockEnabled;
			addRenderableWidget(fillOpacity);
			if (!blockEnabled) {
				putTip(fillOpacity, "Disabled because Display Mode does not include blocks.");
			}
			y += btnH + rowGap;

			AbstractSliderButton outlineThickness = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
				() -> d.outlineThickness != null ? d.outlineThickness : Float.NaN,
				v -> {
					d.outlineThickness = v;
					wWaypointsClient.saveConfig();
				},
				0.0f,
				10.0f,
				0.5f,
				v -> Component.literal(Float.isNaN(v) ? "Outline Thickness: Default" : String.format(Locale.ROOT, "Outline Thickness: %.1f", v))
			);
			outlineThickness.active = blockEnabled;
			addRenderableWidget(outlineThickness);
			if (!blockEnabled) {
				putTip(outlineThickness, "Disabled because Display Mode does not include blocks.");
			}
			y += btnH + rowGap;

			AbstractSliderButton labelScale = new RangedFloatSlider(panelLeft, y, panelWidth, btnH,
				() -> d.iconScale != null ? d.iconScale : Float.NaN,
				v -> {
					d.iconScale = v;
					wWaypointsClient.saveConfig();
				},
				0.5f,
				4.0f,
				0.1f,
				v -> Component.literal(Float.isNaN(v) ? "Label Scale: Default" : String.format(Locale.ROOT, "Label Scale: %.1f", v))
			);
			labelScale.active = labelEnabled;
			addRenderableWidget(labelScale);
			if (!labelEnabled) {
				putTip(labelScale, "Disabled because Display Mode does not include labels.");
			}
		}
	}

	private void buildDefaultsApplyPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Apply Defaults to Existing");

		WwConfig cfg = wWaypointsClient.getConfig();
		com.wwaypoints.client.WaypointManager manager = wWaypointsClient.waypointManager;

		List<String> tagValues = new ArrayList<>();
		tagValues.add(FILTER_ALL);
		tagValues.addAll(com.wwaypoints.client.WwTags.allTagIds(cfg));
		if (!tagValues.contains(defaultsApplyTagId)) {
			defaultsApplyTagId = FILTER_ALL;
		}
		net.minecraft.client.gui.components.CycleButton.Builder<String> tagBuilder = net.minecraft.client.gui.components.CycleButton.builder(
			id -> Component.literal(id.equals(FILTER_ALL) ? "Tag: All" : ("Tag: " + com.wwaypoints.client.WwTags.displayName(cfg, id))),
			defaultsApplyTagId
		);
		tagBuilder.withValues(tagValues);
		var tagFilter = tagBuilder.create(panelLeft, y, panelWidth, btnH, Component.empty(), (b, v) -> defaultsApplyTagId = v != null ? v : FILTER_ALL);
		addRenderableWidget(tagFilter);
		y += btnH + rowGap;

		List<com.wwaypoints.client.Waypoint> groups = new ArrayList<>();
		for (com.wwaypoints.client.Waypoint wp : manager.getWaypoints()) {
			if (wp != null && wp.getType() == com.wwaypoints.client.Waypoint.Type.GROUP) {
				groups.add(wp);
			}
		}
		groups.sort(java.util.Comparator.comparing(g -> {
			String n = g.getName() != null ? g.getName().trim() : "";
			return n.toLowerCase(Locale.ROOT);
		}));
		List<String> groupValues = new ArrayList<>();
		groupValues.add(FILTER_ALL);
		for (com.wwaypoints.client.Waypoint g : groups) {
			groupValues.add(g.getId());
		}
		if (!groupValues.contains(defaultsApplyGroupId)) {
			defaultsApplyGroupId = FILTER_ALL;
		}
		net.minecraft.client.gui.components.CycleButton.Builder<String> groupBuilder = net.minecraft.client.gui.components.CycleButton.builder(v -> {
			if (v.equals(FILTER_ALL)) return Component.literal("Group: All");
			com.wwaypoints.client.Waypoint g = manager.getById(v);
			String name = g != null && g.getName() != null ? g.getName().trim() : "";
			if (name.isEmpty()) name = "(Unnamed group)";
			return Component.literal("Group: " + name);
		}, defaultsApplyGroupId);
		groupBuilder.withValues(groupValues);
		var groupFilter = groupBuilder.create(panelLeft, y, panelWidth, btnH, Component.empty(), (b, v) -> defaultsApplyGroupId = v != null ? v : FILTER_ALL);
		addRenderableWidget(groupFilter);
		y += btnH + rowGap + 6;

		Button onlyUnlocked = Button.builder(onOffLabel("Only unlocked", defaultsApplyOnlyUnlocked), b -> {
			defaultsApplyOnlyUnlocked = !defaultsApplyOnlyUnlocked;
			b.setMessage(onOffLabel("Only unlocked", defaultsApplyOnlyUnlocked));
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(onlyUnlocked);
		y += btnH + rowGap + 6;

		int gap = 6;
		int w3 = Math.max(1, (panelWidth - gap * 2) / 3);
		Button scopeWp = Button.builder(onOffLabel("Waypoints", defaultsApplyScopeWaypoints), b -> {
			defaultsApplyScopeWaypoints = !defaultsApplyScopeWaypoints;
			b.setMessage(onOffLabel("Waypoints", defaultsApplyScopeWaypoints));
		}).bounds(panelLeft, y, w3, btnH).build();
		addRenderableWidget(scopeWp);
		Button scopeCl = Button.builder(onOffLabel("Clumps", defaultsApplyScopeClumps), b -> {
			defaultsApplyScopeClumps = !defaultsApplyScopeClumps;
			b.setMessage(onOffLabel("Clumps", defaultsApplyScopeClumps));
		}).bounds(panelLeft + w3 + gap, y, w3, btnH).build();
		addRenderableWidget(scopeCl);
		Button scopeGr = Button.builder(onOffLabel("Groups", defaultsApplyScopeGroups), b -> {
			defaultsApplyScopeGroups = !defaultsApplyScopeGroups;
			b.setMessage(onOffLabel("Groups", defaultsApplyScopeGroups));
		}).bounds(panelLeft + (w3 + gap) * 2, y, panelWidth - (w3 + gap) * 2, btnH).build();
		addRenderableWidget(scopeGr);
		y += btnH + rowGap + 6;

		int w2 = Math.max(1, (panelWidth - gap) / 2);
		Button apDisplay = Button.builder(onOffLabel("Display", defaultsApplyDisplayMode), b -> {
			defaultsApplyDisplayMode = !defaultsApplyDisplayMode;
			b.setMessage(onOffLabel("Display", defaultsApplyDisplayMode));
		}).bounds(panelLeft, y, w2, btnH).build();
		addRenderableWidget(apDisplay);
		Button apLabel = Button.builder(onOffLabel("Label", defaultsApplyLabel), b -> {
			defaultsApplyLabel = !defaultsApplyLabel;
			b.setMessage(onOffLabel("Label", defaultsApplyLabel));
		}).bounds(panelLeft + w2 + gap, y, panelWidth - w2 - gap, btnH).build();
		addRenderableWidget(apLabel);
		y += btnH + rowGap;

		Button apBlock = Button.builder(onOffLabel("Block", defaultsApplyBlock), b -> {
			defaultsApplyBlock = !defaultsApplyBlock;
			b.setMessage(onOffLabel("Block", defaultsApplyBlock));
		}).bounds(panelLeft, y, w2, btnH).build();
		addRenderableWidget(apBlock);
		Button apColor = Button.builder(onOffLabel("Color", defaultsApplyColor), b -> {
			defaultsApplyColor = !defaultsApplyColor;
			b.setMessage(onOffLabel("Color", defaultsApplyColor));
		}).bounds(panelLeft + w2 + gap, y, panelWidth - w2 - gap, btnH).build();
		addRenderableWidget(apColor);
		y += btnH + rowGap + 6;

		Button applyNow = Button.builder(Component.literal("Apply Now"), b -> {
			if (this.minecraft == null) return;
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					applyDefaultsToExisting();
					wWaypointsClient.saveWaypoints();
					showStatus(Component.literal("Defaults applied."), ChatFormatting.GREEN);
				}
				this.minecraft.setScreen(this);
			}, Component.literal("Apply defaults to matching items?"), Component.literal("This overwrites existing settings."));
			this.minecraft.setScreen(confirm);
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(applyNow);
		putTip(applyNow, "This does not run automatically.");
	}

	private void applyDefaultsToExisting() {
		WwConfig cfg = wWaypointsClient.getConfig();
		com.wwaypoints.client.WaypointManager manager = wWaypointsClient.waypointManager;
		if (cfg == null || manager == null) {
			return;
		}

		String tag = defaultsApplyTagId != null ? defaultsApplyTagId : FILTER_ALL;
		String group = defaultsApplyGroupId != null ? defaultsApplyGroupId : FILTER_ALL;

		for (com.wwaypoints.client.Waypoint wp : manager.getWaypoints()) {
			if (wp == null) continue;
			if (wp.getType() == com.wwaypoints.client.Waypoint.Type.NORMAL && !defaultsApplyScopeWaypoints) continue;
			if (wp.getType() == com.wwaypoints.client.Waypoint.Type.CLUMP && !defaultsApplyScopeClumps) continue;
			if (wp.getType() == com.wwaypoints.client.Waypoint.Type.GROUP && !defaultsApplyScopeGroups) continue;
			if (wp.getType() != com.wwaypoints.client.Waypoint.Type.NORMAL && wp.getType() != com.wwaypoints.client.Waypoint.Type.CLUMP && wp.getType() != com.wwaypoints.client.Waypoint.Type.GROUP) continue;
			if (defaultsApplyOnlyUnlocked && wp.isLocked()) continue;

			if (!FILTER_ALL.equals(tag) && !com.wwaypoints.client.WwTags.matches(wp, tag)) continue;

			if (!FILTER_ALL.equals(group)) {
				if (wp.getType() == com.wwaypoints.client.Waypoint.Type.GROUP) {
					if (!group.equals(wp.getId())) continue;
				} else {
					String gid = manager.getGroupIdForWaypoint(wp.getId());
					if (gid == null || !gid.equals(group)) continue;
				}
			}

			WwConfig.TypeDefaults d = switch (wp.getType()) {
				case CLUMP -> cfg.clumpDefaults;
				case GROUP -> cfg.groupDefaults;
				default -> cfg.singleWaypointDefaults;
			};
			if (d == null) continue;

			if (defaultsApplyDisplayMode) {
				wp.setDisplayMode(d.displayMode != null ? d.displayMode : com.wwaypoints.client.Waypoint.DisplayMode.BOTH);
			}

			if (defaultsApplyLabel) {
				boolean labelEnabled = wp.getDisplayMode().includesLabel();
				if (labelEnabled) {
					com.wwaypoints.client.Waypoint.LabelType lt = (d.labelType != null && d.labelType != com.wwaypoints.client.Waypoint.LabelType.NONE) ? d.labelType : com.wwaypoints.client.Waypoint.LabelType.INITIAL;
					wp.setLabelType(lt);
				}
				wp.setShowDistanceOverride(d.showDistance);
				if (d.iconScale != null && Float.isFinite(d.iconScale)) {
					wp.setIconScaleOverride(d.iconScale);
				} else {
					wp.clearIconScaleOverride();
				}
			}

			if (defaultsApplyBlock) {
				wp.setRenderThroughWallsOverride(d.blockThroughWalls);
				if (d.outlineOpacityPercent >= 0) wp.setOutlineOpacityPercentOverride(d.outlineOpacityPercent); else wp.clearOutlineOpacityPercentOverride();
				if (d.fillOpacityPercent >= 0) wp.setFillOpacityPercentOverride(d.fillOpacityPercent); else wp.clearFillOpacityPercentOverride();
				if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
					wp.setOutlineThicknessOverride(d.outlineThickness);
				} else {
					wp.clearOutlineThicknessOverride();
				}
			}

			if (defaultsApplyColor) {
				applyColorRule(cfg, manager, wp, d);
			}
		}
	}

	private static void applyColorRule(WwConfig cfg, com.wwaypoints.client.WaypointManager manager, com.wwaypoints.client.Waypoint wp, WwConfig.TypeDefaults d) {
		WwConfig.DefaultColorRule rule = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
		switch (rule) {
			case FIXED -> wp.setColor(d.fixedColorRgb);
			case RANDOM -> wp.setColor(wWaypointsClient.pickNewWaypointColor(wp.getType()));
			case INHERIT -> {
				if (wp.getType() == com.wwaypoints.client.Waypoint.Type.GROUP) {
					wp.setColor(d.fixedColorRgb);
					return;
				}
				String gid = manager.getGroupIdForWaypoint(wp.getId());
				com.wwaypoints.client.Waypoint group = gid != null ? manager.getById(gid) : null;
				if (group != null) {
					wp.setColor(group.getColor());
				}
			}
		}
	}

	private void buildQuickControlsPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Quick controls");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int gap = 6;
		int w3 = Math.max(1, (panelWidth - gap * 2) / 3);
		Button minimal = Button.builder(Component.literal("Minimal"), b -> {
			cfg.perWaypointEditor.quickShowDistance = true;
			cfg.perWaypointEditor.quickLabelScale = false;
			cfg.perWaypointEditor.quickBlockThroughWalls = false;
			cfg.perWaypointEditor.quickOutlineOpacity = false;
			cfg.perWaypointEditor.quickFillOpacity = false;
			cfg.perWaypointEditor.quickOutlineThickness = false;
			wWaypointsClient.saveConfig();
			init();
		}).bounds(panelLeft, y, w3, btnH).build();
		addRenderableWidget(minimal);

		Button recommended = Button.builder(Component.literal("Recommended"), b -> {
			cfg.perWaypointEditor = new WwConfig.PerWaypointEditorCustomization();
			wWaypointsClient.saveConfig();
			init();
		}).bounds(panelLeft + w3 + gap, y, w3, btnH).build();
		addRenderableWidget(recommended);

		Button everything = Button.builder(Component.literal("Everything"), b -> {
			cfg.perWaypointEditor.quickShowDistance = true;
			cfg.perWaypointEditor.quickLabelScale = true;
			cfg.perWaypointEditor.quickBlockThroughWalls = true;
			cfg.perWaypointEditor.quickOutlineOpacity = true;
			cfg.perWaypointEditor.quickFillOpacity = true;
			cfg.perWaypointEditor.quickOutlineThickness = true;
			wWaypointsClient.saveConfig();
			init();
		}).bounds(panelLeft + (w3 + gap) * 2, y, panelWidth - (w3 + gap) * 2, btnH).build();
		addRenderableWidget(everything);
		y += btnH + rowGap + 6;

		y = addHeader(y, "Choose which overrides appear in the waypoint editor");

		y = addHeader(y, "Label");
		Button dist = Button.builder(onOffLabel("Show Distance", cfg.perWaypointEditor.quickShowDistance), b -> {
			cfg.perWaypointEditor.quickShowDistance = !cfg.perWaypointEditor.quickShowDistance;
			b.setMessage(onOffLabel("Show Distance", cfg.perWaypointEditor.quickShowDistance));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(dist);
		y += btnH + rowGap;

		Button scale = Button.builder(onOffLabel("Label Scale", cfg.perWaypointEditor.quickLabelScale), b -> {
			cfg.perWaypointEditor.quickLabelScale = !cfg.perWaypointEditor.quickLabelScale;
			b.setMessage(onOffLabel("Label Scale", cfg.perWaypointEditor.quickLabelScale));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(scale);
		y += btnH + rowGap + 6;

		y = addHeader(y, "Block");
		Button walls = Button.builder(onOffLabel("Block Through Walls", cfg.perWaypointEditor.quickBlockThroughWalls), b -> {
			cfg.perWaypointEditor.quickBlockThroughWalls = !cfg.perWaypointEditor.quickBlockThroughWalls;
			b.setMessage(onOffLabel("Block Through Walls", cfg.perWaypointEditor.quickBlockThroughWalls));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(walls);
		y += btnH + rowGap;

		Button out = Button.builder(onOffLabel("Outline Opacity", cfg.perWaypointEditor.quickOutlineOpacity), b -> {
			cfg.perWaypointEditor.quickOutlineOpacity = !cfg.perWaypointEditor.quickOutlineOpacity;
			b.setMessage(onOffLabel("Outline Opacity", cfg.perWaypointEditor.quickOutlineOpacity));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(out);
		y += btnH + rowGap;

		Button fill = Button.builder(onOffLabel("Fill Opacity", cfg.perWaypointEditor.quickFillOpacity), b -> {
			cfg.perWaypointEditor.quickFillOpacity = !cfg.perWaypointEditor.quickFillOpacity;
			b.setMessage(onOffLabel("Fill Opacity", cfg.perWaypointEditor.quickFillOpacity));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(fill);
		y += btnH + rowGap;

		Button thick = Button.builder(onOffLabel("Outline Thickness", cfg.perWaypointEditor.quickOutlineThickness), b -> {
			cfg.perWaypointEditor.quickOutlineThickness = !cfg.perWaypointEditor.quickOutlineThickness;
			b.setMessage(onOffLabel("Outline Thickness", cfg.perWaypointEditor.quickOutlineThickness));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(thick);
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

		Button apply = Button.builder(Component.literal("Apply"), b -> applySelectedTemplate())
			.bounds(panelLeft, templatesListY + templatesListH + rowGap, 90, btnH).build();
		addRenderableWidget(apply);

		Button rename = Button.builder(Component.literal("Rename"), b -> renameSelectedTemplate())
			.bounds(panelLeft + 96, templatesListY + templatesListH + rowGap, 90, btnH).build();
		addRenderableWidget(rename);

		Button editGroup = Button.builder(Component.literal("Edit Group"), b -> editSelectedTemplateGroup())
			.bounds(panelLeft + 192, templatesListY + templatesListH + rowGap, 90, btnH).build();
		addRenderableWidget(editGroup);

		Button delete = Button.builder(Component.literal("Delete"), b -> deleteSelectedTemplate())
			.bounds(panelLeft + 288, templatesListY + templatesListH + rowGap, 90, btnH).build();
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

	private void buildDefaultsPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Defaults");

		Button single = Button.builder(Component.literal("Single Waypoint Defaults…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new DefaultsTypeScreen(this, DefaultsTypeScreen.Kind.SINGLE_WAYPOINT));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(single);
		y += btnH + rowGap;

		Button clump = Button.builder(Component.literal("Clump Defaults…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new DefaultsTypeScreen(this, DefaultsTypeScreen.Kind.CLUMP));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(clump);
		y += btnH + rowGap;

		Button group = Button.builder(Component.literal("Group Defaults…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new DefaultsTypeScreen(this, DefaultsTypeScreen.Kind.GROUP));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(group);
		y += btnH + rowGap + 10;

		Button apply = Button.builder(Component.literal("Apply defaults to existing…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new ApplyDefaultsScreen(this));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(apply);
		putTip(apply, "Applies defaults to existing waypoints/clumps/groups. Does not run automatically.");
		y += btnH + rowGap;

		Button inherit = Button.builder(onOffLabel("New items inherit group defaults", wWaypointsClient.getConfig().newItemsInheritGroupDefaults), b -> {
			WwConfig cfg = wWaypointsClient.getConfig();
			cfg.newItemsInheritGroupDefaults = !cfg.newItemsInheritGroupDefaults;
			b.setMessage(onOffLabel("New items inherit group defaults", cfg.newItemsInheritGroupDefaults));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(inherit);
		putTip(inherit, "When ON, newly created items inside a group inherit that group's defaults.");
	}

	private void buildPerWaypointEditorPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Per Waypoint Editor");
		WwConfig cfg = wWaypointsClient.getConfig();

		Button dist = Button.builder(onOffLabel("Quick: Show Distance", cfg.perWaypointEditor.quickShowDistance), b -> {
			cfg.perWaypointEditor.quickShowDistance = !cfg.perWaypointEditor.quickShowDistance;
			b.setMessage(onOffLabel("Quick: Show Distance", cfg.perWaypointEditor.quickShowDistance));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(dist);
		y += btnH + rowGap;

		Button scale = Button.builder(onOffLabel("Quick: Label Scale", cfg.perWaypointEditor.quickLabelScale), b -> {
			cfg.perWaypointEditor.quickLabelScale = !cfg.perWaypointEditor.quickLabelScale;
			b.setMessage(onOffLabel("Quick: Label Scale", cfg.perWaypointEditor.quickLabelScale));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(scale);
		y += btnH + rowGap;

		Button walls = Button.builder(onOffLabel("Quick: Block Through Walls", cfg.perWaypointEditor.quickBlockThroughWalls), b -> {
			cfg.perWaypointEditor.quickBlockThroughWalls = !cfg.perWaypointEditor.quickBlockThroughWalls;
			b.setMessage(onOffLabel("Quick: Block Through Walls", cfg.perWaypointEditor.quickBlockThroughWalls));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(walls);
		y += btnH + rowGap;

		Button out = Button.builder(onOffLabel("Quick: Outline Opacity", cfg.perWaypointEditor.quickOutlineOpacity), b -> {
			cfg.perWaypointEditor.quickOutlineOpacity = !cfg.perWaypointEditor.quickOutlineOpacity;
			b.setMessage(onOffLabel("Quick: Outline Opacity", cfg.perWaypointEditor.quickOutlineOpacity));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(out);
		y += btnH + rowGap;

		Button fill = Button.builder(onOffLabel("Quick: Fill Opacity", cfg.perWaypointEditor.quickFillOpacity), b -> {
			cfg.perWaypointEditor.quickFillOpacity = !cfg.perWaypointEditor.quickFillOpacity;
			b.setMessage(onOffLabel("Quick: Fill Opacity", cfg.perWaypointEditor.quickFillOpacity));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(fill);
		y += btnH + rowGap;

		Button thick = Button.builder(onOffLabel("Quick: Outline Thickness", cfg.perWaypointEditor.quickOutlineThickness), b -> {
			cfg.perWaypointEditor.quickOutlineThickness = !cfg.perWaypointEditor.quickOutlineThickness;
			b.setMessage(onOffLabel("Quick: Outline Thickness", cfg.perWaypointEditor.quickOutlineThickness));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(thick);
	}

	private void buildKeybindsPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Keybinds");
		Button open = Button.builder(Component.literal("Open Minecraft Controls…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new net.minecraft.client.gui.screens.options.controls.ControlsScreen(this, this.minecraft.options));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(open);
		putTip(open, "Edit keybinds in Minecraft's Controls menu.");
	}

	private void buildTemplatesPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Templates");
		Button open = Button.builder(Component.literal("Open Templates…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new TemplateEditorScreen(this));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(open);
		putTip(open, "Templates are saved waypoint groups to print/apply. They are not style presets.");
	}

	private void buildHoplitePage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Hoplite");

		Button supplyDropToggle = Button.builder(onOffLabel("Auto Supply Drop Waypoints", wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints), b -> {
			wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints = !wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints;
			b.setMessage(onOffLabel("Auto Supply Drop Waypoints", wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(supplyDropToggle);
		y += btnH + rowGap;

		Button supplyDropAppearance = Button.builder(Component.literal("Edit appearance…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.SUPPLY_DROP));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(supplyDropAppearance);
		y += btnH + rowGap + 10;

		Button autoPickToggle = Button.builder(onOffLabel("Auto Pick Creates Waypoint", wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint), b -> {
			wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint = !wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint;
			b.setMessage(onOffLabel("Auto Pick Creates Waypoint", wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint));
			wWaypointsClient.saveConfig();
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(autoPickToggle);
		y += btnH + rowGap;

		Button autoPickAppearance = Button.builder(Component.literal("Edit appearance…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.AUTO_PICK));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(autoPickAppearance);
	}

	private void buildImportPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Import");

		Button xaeroImport = Button.builder(Component.literal("Xaero Minimap…"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new com.wwaypoints.importers.xaero.XaeroImportScreen(this));
			}
		}).bounds(panelLeft, y, panelWidth, btnH).build();
		addRenderableWidget(xaeroImport);
		putTip(xaeroImport, "Imports Xaero minimap waypoints (.minecraft/xaero/minimap) into wWaypoints.", "Read-only: does not modify Xaero files.");
	}

	private void captureContentBaseY() {
		contentBaseY.clear();
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget w)) continue;
			int y = w.getY();
			// Exclude non-content widgets (sidebar + fixed footer buttons) from scrolling.
			if (y < contentTop) continue;
			if (fixedWidgets.contains(w)) continue;
			contentBaseY.put(w, y);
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
			w.active = visible;
		}
	}

	private int addHeader(int y, String text) {
		headers.add(new Header(y, text));
		return y + 16;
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
	}
}
