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
	private static final int ACCENT = 0xFF4C9AFF;
	private static final int ACCENT_DIM = 0x804C9AFF;
	private static final int TEXT_MUTED = 0xFFBFC7D0;
	private static final int TEXT_SUBTLE = 0xFF8FA0B3;
	private static final int PANEL_BG = 0x50000000;
	private static final int HEADER_BG = 0x60000000;

	private enum Tab {
		GENERAL("General"),
		CUSTOMIZATION("Customization"),
		ADVANCED("Advanced");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	private record Header(int y, String text) {}

	private final Screen parent;
	private Tab tab = Tab.GENERAL;
	private Component statusMessage;
	private long statusMessageUntilMs;
	private int keybindsStartY;

	private final Map<AbstractWidget, List<Component>> tooltips = new IdentityHashMap<>();
	private final List<Header> headers = new ArrayList<>();

	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelBottom;
	private int panelRight;
	private int contentTop;
	private int contentBottom;
	private float screenScale = 1.0f;

	private int contentScroll;
	private int contentMaxScroll;
	private final Map<AbstractWidget, Integer> contentBaseY = new IdentityHashMap<>();
	private int keybindsStartYBase;
	private Tab lastTab = Tab.GENERAL;
	private AbstractWidget fixedResetButton;
	private AbstractWidget fixedDoneButton;

	public WwSettingsScreen(Screen parent) {
		super(Component.literal("wWaypoints Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		if (lastTab != tab) {
			contentScroll = 0;
			lastTab = tab;
		}

		this.clearWidgets();
		tooltips.clear();
		headers.clear();
		keybindsStartY = 0;
		keybindsStartYBase = 0;
		contentBaseY.clear();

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
		panelWidth = Math.min(420, this.width - margin * 2);
		panelLeft = (this.width - panelWidth) / 2;
		panelRight = panelLeft + panelWidth;

		int headerHeight = Math.max(16, Math.round(18 * ui));
		int headerGap = Math.max(4, Math.round(6 * ui));
		int btnH = Math.max(14, Math.round(20 * ui));
		int rowGap = Math.max(3, Math.round(6 * ui));

		int tabY = panelTop + 2;
		int tabH = 18;
		int tabGap = 4;
		int tabCount = Tab.values().length;
		int tabW = (panelWidth - tabGap * Math.max(0, tabCount - 1)) / Math.max(1, tabCount);
		int tx = panelLeft;
		for (Tab t : Tab.values()) {
			Tab captured = t;
			Button btn = Button.builder(Component.literal(t.label), b -> {
				tab = captured;
				init();
			}).bounds(tx, tabY, tabW, tabH).build();
			if (t == tab) {
				btn.active = false;
			}
			addRenderableWidget(btn);
			tx += tabW + tabGap;
		}

		contentTop = tabY + tabH + headerGap + 2;
		buildTabContent(contentTop, btnH, rowGap);

		int bottomBtnH = btnH;
		int bottomMargin = Math.max(10, Math.round(12 * ui));
		int bottomGap = Math.max(8, Math.round(10 * ui));
		int doneY = this.height - bottomMargin - bottomBtnH;
		int resetY = doneY - bottomGap - bottomBtnH;
		contentBottom = resetY - Math.max(6, Math.round(8 * ui));

		Button resetButton = Button.builder(Component.literal("Reset to Defaults"), b -> {
			if (this.minecraft == null) {
				return;
			}
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					wWaypointsClient.resetConfigToDefaults();
				}
				WwSettingsScreen next = new WwSettingsScreen(parent);
				next.tab = this.tab;
				this.minecraft.setScreen(next);
			}, Component.literal("Reset all settings to default?"), Component.literal("This cannot be undone."));
			this.minecraft.setScreen(confirm);
		}).bounds(panelLeft, resetY, panelWidth, bottomBtnH).build();
		addRenderableWidget(resetButton);
		putTip(resetButton, "Resets wWaypoints settings to defaults.");
		fixedResetButton = resetButton;

		Button doneButton = Button.builder(Component.literal("Done"), b -> closeScreen())
			.bounds(this.width / 2 - 40, doneY, 80, bottomBtnH).build();
		addRenderableWidget(doneButton);
		fixedDoneButton = doneButton;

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

		guiGraphics.enableScissor(scFloor(panelLeft - 6), scFloor(contentTop), scCeil(panelRight + 6), scCeil(contentBottom));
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

		if (tab == Tab.GENERAL) {
			int y = (keybindsStartYBase > 0 ? keybindsStartYBase : (contentTop + 46)) - contentScroll;
			guiGraphics.drawString(this.font, Component.literal("Keybinds"), panelLeft, y, TEXT_MUTED, false);
			y += 12;
			guiGraphics.drawString(this.font, Component.literal("Create quick waypoint: " + keyName(wWaypointsClient.getCreateWaypointKey())), panelLeft, y, TEXT_SUBTLE, false);
			y += 10;
			guiGraphics.drawString(this.font, Component.literal("Open waypoint menu: " + keyName(wWaypointsClient.getOpenWaypointMenuKey())), panelLeft, y, TEXT_SUBTLE, false);
			y += 10;
			guiGraphics.drawString(this.font, Component.literal("Open settings: " + keyName(wWaypointsClient.getOpenWaypointSettingsKey())), panelLeft, y, TEXT_SUBTLE, false);
			y += 10;
			guiGraphics.drawString(this.font, Component.literal("Hide waypoints: " + keyName(wWaypointsClient.getHideWaypointsKey())), panelLeft, y, TEXT_SUBTLE, false);
			y += 10;
			guiGraphics.drawString(this.font, Component.literal("Clear unlocked: " + keyName(wWaypointsClient.getClearUnlockedKey())), panelLeft, y, TEXT_SUBTLE, false);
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

	private void buildTabContent(int startY, int btnH, int rowGap) {
		int y = startY;
		switch (tab) {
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

				Button holdMode = Button.builder(holdQuickbindModeLabel(), b -> {
					wWaypointsClient.getConfig().holdQuickbindMode = nextHoldQuickbindMode(wWaypointsClient.getConfig().holdQuickbindMode);
					b.setMessage(holdQuickbindModeLabel());
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(holdMode);
				putTip(holdMode, "Precision: Hold to place a single waypoint precisely.", "Paint: Hold to paint waypoints into a clump.");
				y += btnH + rowGap;

				Button clumpEditDefaultToggle = Button.builder(onOffLabel("Clump Edit Default", wWaypointsClient.getConfig().clumpEditDefault), b -> {
					wWaypointsClient.getConfig().clumpEditDefault = !wWaypointsClient.getConfig().clumpEditDefault;
					b.setMessage(onOffLabel("Clump Edit Default", wWaypointsClient.getConfig().clumpEditDefault));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(clumpEditDefaultToggle);
				putTip(clumpEditDefaultToggle, "When ON, newly created clumps start with Edit Clump enabled.", "Applies to Paint + Clump Nearby clumps.");
				y += btnH + rowGap;

				Button deathWaypoints = Button.builder(onOffLabel("Death Waypoints", wWaypointsClient.getConfig().deathWaypoints), b -> {
					wWaypointsClient.getConfig().deathWaypoints = !wWaypointsClient.getConfig().deathWaypoints;
					b.setMessage(onOffLabel("Death Waypoints", wWaypointsClient.getConfig().deathWaypoints));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(deathWaypoints);
				putTip(deathWaypoints, "When ON, dying creates a temporary waypoint at your death location.", "It fades out and deletes when you get close.");
				y += btnH + rowGap;

				Button editTemplates = Button.builder(Component.literal("Edit templates"), b -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new TemplateEditorScreen(this));
					}
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(editTemplates);
				putTip(editTemplates, "Manage client-local waypoint group templates.", "Templates can be applied in any world/server/dimension.");
				y += btnH + rowGap;

				keybindsStartY = y + 12;
				keybindsStartYBase = keybindsStartY;
			}
			case CUSTOMIZATION -> {
				y = addHeader(y, "Customization");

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

				Button throughWallsToggleButton = Button.builder(onOffLabel("Blocks Through Walls", wWaypointsClient.getConfig().renderThroughWalls), b -> {
					wWaypointsClient.getConfig().renderThroughWalls = !wWaypointsClient.getConfig().renderThroughWalls;
					b.setMessage(onOffLabel("Blocks Through Walls", wWaypointsClient.getConfig().renderThroughWalls));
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
					"On: random colors for waypoints + clumps (distinct palettes).",
					"Clumps Only: clumps random, singles white.",
					"Off: singles white, clumps grayscale.");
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

				Button ignoreFovToggle = Button.builder(onOffLabel("Ignore FOV", wWaypointsClient.getConfig().ignoreFov), b -> {
					WwConfig cfg = wWaypointsClient.getConfig();
					cfg.ignoreFov = !cfg.ignoreFov;
					if (cfg.ignoreFov) {
						Minecraft mc = Minecraft.getInstance();
						if (mc != null && mc.options != null) {
							cfg.ignoreFovBaselineDeg = (float) mc.options.fov().get();
						}
					}
					b.setMessage(onOffLabel("Ignore FOV", cfg.ignoreFov));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(ignoreFovToggle);
				putTip(ignoreFovToggle, "When ON, waypoint label scaling ignores FOV changes so zoom mods can zoom into waypoints.");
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

				y = addHeader(y, "Hoplite");

				Button supplyDropToggle = Button.builder(onOffLabel("Auto Supply Drop Waypoints", wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints), b -> {
					wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints = !wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints;
					b.setMessage(onOffLabel("Auto Supply Drop Waypoints", wWaypointsClient.getConfig().hopliteAutoSupplyDropWaypoints));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(supplyDropToggle);
				putTip(supplyDropToggle,
					"When ON, chat messages that mention \"supply drop\" automatically create a temporary waypoint at Y=64.",
					"The waypoint fades out and deletes when you get close.");
				y += btnH + rowGap;

				Button autoPickToggle = Button.builder(onOffLabel("Auto Pick Creates Waypoint", wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint), b -> {
					wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint = !wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint;
					b.setMessage(onOffLabel("Auto Pick Creates Waypoint", wWaypointsClient.getConfig().hopliteAutoPickCreatesWaypoint));
					wWaypointsClient.saveConfig();
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(autoPickToggle);
				putTip(autoPickToggle, "When ON, Hoplite Trapper Auto Pickaxe usage creates/updates a waypoint at the mining endpoint.");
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

				y = addHeader(y, "Import");

				Button xaeroImport = Button.builder(Component.literal("Import Xaero Minimap Waypoints"), b -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new com.wwaypoints.importers.xaero.XaeroImportScreen(this));
					}
				}).bounds(panelLeft, y, panelWidth, btnH).build();
				addRenderableWidget(xaeroImport);
				putTip(xaeroImport, "Imports Xaero minimap waypoints (.minecraft/xaero/minimap) into wWaypoints.", "Read-only: does not modify Xaero files.");
			}
		}
	}

	private void captureContentBaseY() {
		contentBaseY.clear();
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget w)) continue;
			int y = w.getY();
			// Exclude tab row and bottom bar buttons from scrolling.
			if (y < contentTop) continue;
			if (w == fixedResetButton || w == fixedDoneButton) continue;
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
		if (tab == Tab.GENERAL) {
			maxY = Math.max(maxY, keybindsStartYBase + 72);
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

	private static WwConfig.HoldQuickbindMode nextHoldQuickbindMode(WwConfig.HoldQuickbindMode cur) {
		WwConfig.HoldQuickbindMode mode = cur != null ? cur : WwConfig.HoldQuickbindMode.PRECISION;
		return mode == WwConfig.HoldQuickbindMode.PRECISION ? WwConfig.HoldQuickbindMode.PAINT : WwConfig.HoldQuickbindMode.PRECISION;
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
			case ON -> "On";
			case CLUMPS_ONLY -> "Clumps Only";
			case OFF -> "Off";
		});
	}

	private static Component holdQuickbindModeLabel() {
		WwConfig.HoldQuickbindMode mode = wWaypointsClient.getConfig().holdQuickbindMode;
		mode = mode != null ? mode : WwConfig.HoldQuickbindMode.PRECISION;
		return Component.literal("Hold Quickbind Mode: " + (mode == WwConfig.HoldQuickbindMode.PAINT ? "Paint" : "Precision"));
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

	private static int clampPercent(int value) {
		return Math.max(0, Math.min(100, value));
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
