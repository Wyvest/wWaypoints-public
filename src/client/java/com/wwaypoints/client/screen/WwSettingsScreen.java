package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.ConfirmScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.awt.FileDialog;
import java.awt.Frame;

import java.util.ArrayList;
import java.util.Comparator;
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
		WAYPOINTS_LABEL_STYLIST("Label stylist"),
		DEFAULTS("Defaults"),
		DEFAULTS_SINGLE("Single"),
		DEFAULTS_CLUMP("Clumps"),
		DEFAULTS_GROUP("Groups"),
		QUICK_SETTINGS("Quick Settings"),
		TEMPLATES("Templates"),
		TEMPLATES_TAGS("Tags"),
		HOPLITE("Hoplite"),
		HOPLITE_EXTRAS("Extras"),
		IMPORT("Import / Export");

		final String label;

		Page(String label) {
			this.label = label;
		}
	}

	private record Header(int y, String text) {}
	private record SidebarEntry(Page page, int indentLevel) {}
	private record SidebarRow(Page page, int x, int y, int w, int h, int indentLevel) {}
	private record RowText(int y, String label, String description, int x, int w, int labelColor, int descColor) {}

	private static final class TagsContextAction {
		private final String label;
		private final boolean destructive;
		private final Runnable action;

		private TagsContextAction(String label, boolean destructive, Runnable action) {
			this.label = label;
			this.destructive = destructive;
			this.action = action;
		}
	}

	private static final class TemplatesContextAction {
		private final String label;
		private final boolean destructive;
		private final Runnable action;

		private TemplatesContextAction(String label, boolean destructive, Runnable action) {
			this.label = label;
			this.destructive = destructive;
			this.action = action;
		}
	}

	private static List<SidebarEntry> sidebarEntries() {
		return List.of(
			new SidebarEntry(Page.GENERAL, 0),
			new SidebarEntry(Page.WAYPOINTS_LABEL_STYLIST, 0),
			new SidebarEntry(Page.DEFAULTS, 0),
			new SidebarEntry(Page.DEFAULTS_SINGLE, 1),
			new SidebarEntry(Page.DEFAULTS_CLUMP, 1),
			new SidebarEntry(Page.DEFAULTS_GROUP, 1),
			new SidebarEntry(Page.QUICK_SETTINGS, 0),
			new SidebarEntry(Page.TEMPLATES, 0),
			new SidebarEntry(Page.TEMPLATES_TAGS, 0),
			new SidebarEntry(Page.HOPLITE, 0),
			new SidebarEntry(Page.HOPLITE_EXTRAS, 0),
			new SidebarEntry(Page.IMPORT, 0)
		);
	}

	private final Screen parent;
	private Page page = Page.GENERAL;
	private Component statusMessage;
	private long statusMessageUntilMs;
	private static volatile Path lastNativeDialogDir;

	private final Map<AbstractWidget, List<Component>> tooltips = new IdentityHashMap<>();
	private static final Component SLIDER_RIGHT_CLICK_HINT = Component.literal("Right click to set value.");
	private final List<Header> headers = new ArrayList<>();
	private final List<RowText> rowTexts = new ArrayList<>();
	private final List<RowText> stylistRowTexts = new ArrayList<>();
	private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
	private final List<SidebarRow> sidebarRows = new ArrayList<>();
	private List<Component> floatingTooltip;

	private static boolean isShiftDown() {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
			|| InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
	}

	private static String sanitizeDefaultNameInput(String raw) {
		if (raw == null) {
			return "";
		}
		String s = raw.trim();
		if (s.equalsIgnoreCase("<default name>") || s.equalsIgnoreCase("<default empty>")) {
			return "";
		}
		return s;
	}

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
	private boolean templatesContextMenuOpen;
	private int templatesContextMenuX;
	private int templatesContextMenuY;
	private final List<TemplatesContextAction> templatesContextMenuActions = new ArrayList<>();
	private boolean templatesDragActive;
	private boolean templatesDragMoved;
	private int templatesDragStartIdx;
	private int templatesDragLastIdx;
	private double templatesDragStartY;

	// Templates > Tags page state
	private String tagsManageId = "__none__";
	private String tagsCreateText = "";
	private String tagsRenameText = "";

	// Templates > Tags page state (new manager UI)
	private List<WwConfig.CustomTag> tagsCustom = List.of();
	private int tagsCustomScrollRow;
	private String tagsCustomSelectedId;
	private int tagsCustomListX;
	private int tagsCustomListY;
	private int tagsCustomListW;
	private int tagsCustomListH;
	private int tagsCustomVisibleRows;
	private int tagsCustomRowH;

	private boolean tagsCustomContextMenuOpen;
	private int tagsCustomContextMenuX;
	private int tagsCustomContextMenuY;
	private String tagsCustomContextMenuTagId;
	private final List<TagsContextAction> tagsCustomContextMenuActions = new ArrayList<>();

	private EditBox tagsCustomEditBox;
	private String tagsCustomEditingId;
	private boolean tagsCustomEditingNew;
	private enum TagsCustomEditFinish { ENTER, CLICK_OUT }
	private boolean tagsCustomDragActive;
	private boolean tagsCustomDragMoved;
	private int tagsCustomDragStartIdx;
	private int tagsCustomDragLastIdx;
	private double tagsCustomDragStartY;
	private long tagsCustomDragStartAtMs;

	// Waypoints > Label stylist page state (embedded preview + left-scroll controls)
	private static final int[] STYLIST_PREVIEW_DISTANCES = new int[] { 10, 50, 200, 1000, 10_000, 100_000 };
	private final Waypoint stylistPreviewWaypoint = new Waypoint("stylist_preview", BlockPos.ZERO, "Sample Waypoint", 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
	private float stylistPreviewHueDeg = 210.0f;
	private float stylistPreviewS = 0.65f;
	private float stylistPreviewV = 0.85f;
	private boolean stylistPreviewColorDirty;
	private long stylistLastPreviewColorChangeAtMs;

	private int stylistLeftX;
	private int stylistLeftY;
	private int stylistLeftW;
	private int stylistLeftH;
	private int stylistRightX;
	private int stylistRightY;
	private int stylistRightW;
	private int stylistRightH;

	private int stylistHsvSquareX;
	private int stylistHsvSquareY;
	private int stylistHsvSquareSize;
	private int stylistHsvHueX;
	private int stylistHsvHueY;
	private int stylistHsvHueW;
	private boolean stylistHsvDragSv;
	private boolean stylistHsvDragHue;

	private double stylistLeftScroll;
	private int stylistLeftScrollTop;
	private int stylistLeftScrollBottom;
	private int stylistLeftScrollContentBottom;
	private int stylistHsvSquareBaseY;
	private int stylistHsvHueBaseY;
	private final List<AbstractWidget> stylistLeftScrollWidgets = new ArrayList<>();
	private final Map<AbstractWidget, Integer> stylistLeftScrollBaseYByWidget = new IdentityHashMap<>();
	private final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredVisible = new IdentityHashMap<>();
	private final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredActive = new IdentityHashMap<>();

	public WwSettingsScreen(Screen parent) {
		super(Component.literal("wWaypoints Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		GlassyDropdown.closeAnyMenu();
		if (lastPage == Page.WAYPOINTS_LABEL_STYLIST && lastPage != page) {
			stylistMaybeSavePreviewColor(true);
		}
		if (lastPage != page) {
			contentScroll = 0;
			lastPage = page;
		}

		this.clearWidgets();
		tooltips.clear();
		headers.clear();
		rowTexts.clear();
		stylistRowTexts.clear();
		fixedWidgets.clear();
		contentBaseY.clear();
		contentBaseActive.clear();
		sidebarRows.clear();
		stylistLeftScrollWidgets.clear();
		stylistLeftScrollBaseYByWidget.clear();
		stylistLeftScrollDesiredVisible.clear();
		stylistLeftScrollDesiredActive.clear();

		Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		float ui = computeUiScale();
		int margin = 8;
		panelTop = 32;
		panelBottom = this.height - 44;
		sidebarWidth = Math.min(190, Math.max(140, this.width / 6));
		int gap = 8;
		sidebarLeft = margin;
		sidebarRight = sidebarLeft + sidebarWidth;
		panelLeft = sidebarRight + gap;
		panelRight = Math.max(panelLeft + 1, this.width - margin);
		panelWidth = Math.max(1, panelRight - panelLeft);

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
		if (page == Page.WAYPOINTS_LABEL_STYLIST) {
			contentScroll = 0;
			contentMaxScroll = 0;
		}
		applyContentScroll();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		floatingTooltip = null;
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);

		WwConfig cfg = wWaypointsClient.getConfig();
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 55;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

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
		guiGraphics.drawCenteredString(this.font, Component.literal("wWaypoints"), sidebarLeft + sidebarWidth / 2, panelTop + 2, GlassyTheme.TEXT);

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
		if (page == Page.WAYPOINTS_LABEL_STYLIST) {
			renderWaypointLabelStylistPanels(guiGraphics, mx, my);

			int leftClipX0 = stylistLeftX - 6;
			int leftClipY0 = stylistLeftY + 18;
			int leftClipX1 = stylistLeftX + stylistLeftW + 6;
			int leftClipY1 = stylistLeftY + stylistLeftH;

			guiGraphics.enableScissor(scFloor(leftClipX0), scFloor(leftClipY0), scCeil(leftClipX1), scCeil(leftClipY1));
			renderStylistRowTextsWrapped(guiGraphics);
			for (var child : this.children()) {
				if (child instanceof AbstractWidget w && stylistLeftScrollBaseYByWidget.containsKey(w)) {
					if (child instanceof Renderable r) {
						r.render(guiGraphics, mx, my, delta);
					}
				}
			}
			// Restore full content clipping for any remaining draws.
			guiGraphics.disableScissor();
		} else {
			if (page == Page.TEMPLATES) {
				renderTemplatesList(guiGraphics, mx, my);
				renderTemplatesContextMenu(guiGraphics, mx, my);
			}
			if (page == Page.TEMPLATES_TAGS) {
				renderTagsCustomList(guiGraphics, mx, my);
			}
			renderRowTextsWrapped(guiGraphics);
			for (var child : this.children()) {
				if (child instanceof AbstractWidget w && contentBaseY.containsKey(w)) {
					if (child instanceof Renderable r) {
						r.render(guiGraphics, mx, my, delta);
					}
				}
			}
			if (page == Page.TEMPLATES_TAGS) {
				renderTagsCustomContextMenu(guiGraphics, mx, my);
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

		renderFocusOutlines(guiGraphics, mx, my);

		GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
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

		if (page == Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			WwConfig cfg = wWaypointsClient.getConfig();
			boolean colorEditable = cfg != null && cfg.colorLabels;
			if (stylistHitSv(scaled.x(), scaled.y())) {
				GlassyDropdown.closeAnyMenu();
				if (colorEditable) {
					stylistHsvDragSv = true;
					stylistUpdateSv(scaled.x(), scaled.y());
				}
				return true;
			}
			if (stylistHitHue(scaled.x(), scaled.y())) {
				GlassyDropdown.closeAnyMenu();
				if (colorEditable) {
					stylistHsvDragHue = true;
					stylistUpdateHue(scaled.y());
				}
				return true;
			}
		}

		if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			for (SidebarRow row : sidebarRows) {
				if (scaled.x() >= row.x && scaled.x() <= (row.x + row.w) && scaled.y() >= row.y && scaled.y() <= (row.y + row.h)) {
					GlassyDropdown.closeAnyMenu();
					closeTemplatesContextMenu();
					if (page != row.page) {
						page = row.page;
						init();
					}
					return true;
				}
			}
		}

		if (page == Page.TEMPLATES) {
			if (templatesContextMenuOpen && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
				if (handleTemplatesContextMenuClick(scaled.x(), scaled.y())) {
					return true;
				}
				if (!isMouseOverTemplatesContextMenu(scaled.x(), scaled.y())) {
					closeTemplatesContextMenu();
				}
			}

			if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && isMouseOverTemplatesList(scaled.x(), scaled.y())) {
				int idx = templatesIndexAt(scaled.x(), scaled.y());
				if (idx >= 0) {
					templatesSelectedIdx = idx;
					init(); // refresh button enabled states
					openTemplatesContextMenu((int) scaled.x(), (int) scaled.y());
				}
				return true;
			}

			if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && isMouseOverTemplatesList(scaled.x(), scaled.y())) {
				closeTemplatesContextMenu();
				int idx = templatesIndexAt(scaled.x(), scaled.y());
				if (idx >= 0) {
					templatesSelectedIdx = idx;
					if (doubleClick) {
						editSelectedTemplateGroup();
						return true;
					}
					templatesDragActive = true;
					templatesDragMoved = false;
					templatesDragStartIdx = idx;
					templatesDragLastIdx = idx;
					templatesDragStartY = scaled.y();
					init();
					return true;
				}
				return true;
			}
		}
		if (page == Page.TEMPLATES_TAGS) {
			// Clicking outside the rename field should immediately end editing.
			if (tagsCustomEditingId != null && tagsCustomEditBox != null && tagsCustomEditBox.visible && tagsCustomEditBox.isFocused()) {
				boolean overEdit = tagsCustomEditBox.isMouseOver(scaled.x(), scaled.y());
				if (!overEdit) {
					boolean ended = finishTagsCustomEdit(TagsCustomEditFinish.CLICK_OUT);
					if (ended) {
						// Re-run click handling after committing/cancelling so the click can interact with the UI.
						return mouseClicked(event, doubleClick);
					}
				}
			}

			// Left-clicking directly on the edit box should be handled by the widget (focus/selection).
			if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
				&& tagsCustomEditBox != null
				&& tagsCustomEditBox.visible
				&& tagsCustomEditBox.isMouseOver(scaled.x(), scaled.y())) {
				// Let the edit box consume the click.
			} else {
				if (tagsCustomContextMenuOpen && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
					if (handleTagsCustomContextMenuClick(scaled.x(), scaled.y())) {
						return true;
					}
					if (!isMouseOverTagsCustomContextMenu(scaled.x(), scaled.y())) {
						closeTagsCustomContextMenu();
					}
				}

				boolean overList = isMouseOverTagsCustomList(scaled.x(), scaled.y());
				if (overList) {
					int idx = tagsCustomIndexAt(scaled.x(), scaled.y());
					WwConfig.CustomTag tag = (idx >= 0 && idx < tagsCustom.size()) ? tagsCustom.get(idx) : null;
					String tagId = tag != null ? tag.id : null;

					// Right-click anywhere on the row opens the context menu reliably.
					if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
						closeTagsCustomContextMenu();
						tagsCustomSelectedId = tagId;
						if (tagId != null) {
							openTagsCustomContextMenu(tagId, (int) scaled.x(), (int) scaled.y());
						}
						return true; // swallow (no click-through)
					}

					if (scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
						tagsCustomSelectedId = tagId;
						if (tagId != null) {
							// Also allow left-clicking a small hit area on the right edge to open the menu.
							int listY0 = tagsCustomListY - contentScroll;
							int row = idx - tagsCustomScrollRow;
							int rowY0 = listY0 + row * tagsCustomRowH;
							int menuHitW = 26;
							int menuHitX0 = tagsCustomListX + tagsCustomListW - menuHitW;
							boolean hitMenu = scaled.x() >= menuHitX0
								&& scaled.x() <= tagsCustomListX + tagsCustomListW
								&& scaled.y() >= rowY0
								&& scaled.y() <= rowY0 + tagsCustomRowH;
							if (hitMenu) {
								closeTagsCustomContextMenu();
								openTagsCustomContextMenu(tagId, (int) scaled.x(), (int) scaled.y());
								return true;
							}
							if (tagsCustomEditingId == null && !doubleClick) {
								tagsCustomDragActive = true;
								tagsCustomDragMoved = false;
								tagsCustomDragStartIdx = idx;
								tagsCustomDragLastIdx = idx;
								tagsCustomDragStartY = scaled.y();
								tagsCustomDragStartAtMs = System.currentTimeMillis();
							}
							if (doubleClick) {
								startTagsCustomRename(tagId);
							}
						}
						return true; // swallow (no click-through)
					}
					return true;
				}
			}
		}
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseClicked(scaled, doubleClick));
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (page == Page.TEMPLATES && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			templatesDragActive = false;
			templatesDragMoved = false;
		}
		if (page == Page.TEMPLATES_TAGS && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			tagsCustomDragActive = false;
			tagsCustomDragMoved = false;
			tagsCustomDragStartAtMs = 0L;
		}
		if (page == Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			stylistHsvDragSv = false;
			stylistHsvDragHue = false;
		}
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseReleased(scaled));
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (page == Page.TEMPLATES && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && templatesDragActive && templatesSelectedIdx >= 0 && templatesSelectedIdx < templates.size()) {
			int idx = templatesIndexForDrag(scaled.y());
			if (idx >= 0) {
				if (!templatesDragMoved && Math.abs(scaled.y() - templatesDragStartY) > 6.0) {
					templatesDragMoved = true;
				}
				if (templatesDragMoved && idx != templatesDragLastIdx) {
					moveSelectedTemplateToIndex(idx);
					templatesDragLastIdx = idx;
					return true;
				}
				maybeAutoScrollTemplatesForDrag(scaled.y());
			}
		}
		if (page == Page.TEMPLATES_TAGS && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && tagsCustomDragActive && tagsCustomSelectedId != null) {
			int idx = tagsCustomIndexForDrag(scaled.y());
			if (idx >= 0) {
				if (!tagsCustomDragMoved) {
					long elapsedMs = tagsCustomDragStartAtMs > 0L ? (System.currentTimeMillis() - tagsCustomDragStartAtMs) : 0L;
					double dy = Math.abs(scaled.y() - tagsCustomDragStartY);
					// Avoid accidental reorders: require a slightly larger movement and a short hold.
					if (dy > 10.0 && elapsedMs > 75L) {
						tagsCustomDragMoved = true;
					} else {
						return true;
					}
				}
				if (tagsCustomDragMoved && idx != tagsCustomDragLastIdx) {
					moveCustomTagToIndex(tagsCustomSelectedId, idx);
					tagsCustomDragLastIdx = idx;
					return true;
				}
				maybeAutoScrollTagsCustomForDrag(scaled.y());
			}
		}
		if (page == Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			WwConfig cfg = wWaypointsClient.getConfig();
			boolean colorEditable = cfg != null && cfg.colorLabels;
			if (!colorEditable && (stylistHsvDragSv || stylistHsvDragHue)) {
				stylistHsvDragSv = false;
				stylistHsvDragHue = false;
				return true;
			}
			if (stylistHsvDragSv) {
				stylistUpdateSv(scaled.x(), scaled.y());
				return true;
			}
			if (stylistHsvDragHue) {
				stylistUpdateHue(scaled.y());
				return true;
			}
		}
		return runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale));
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (GlassyDropdown.handleGlobalScroll(mx, my, deltaY)) {
			return true;
		}
		if (page == Page.WAYPOINTS_LABEL_STYLIST && isMouseOverStylistLeftPanel(mx, my)) {
			int viewportH = stylistLeftScrollBottom - stylistLeftScrollTop;
			int contentH = Math.max(0, stylistLeftScrollContentBottom - stylistLeftScrollTop);
			double maxScroll = Math.max(0.0, contentH - viewportH);
			stylistLeftScroll = Mth.clamp(stylistLeftScroll - deltaY * 12.0, 0.0, maxScroll);
			updateStylistLeftScrollPositions();
			return true;
		}
		if (page == Page.TEMPLATES && isMouseOverTemplatesList(mx, my) && templates.size() > templatesVisibleRows) {
			closeTemplatesContextMenu();
			int maxRow = Math.max(0, templates.size() - templatesVisibleRows);
			templatesScrollRow = Mth.clamp(templatesScrollRow - (int) Math.signum(deltaY), 0, maxRow);
			return true;
		}
		if (page == Page.TEMPLATES_TAGS && isMouseOverTagsCustomList(mx, my) && tagsCustom.size() > tagsCustomVisibleRows) {
			closeTagsCustomContextMenu();
			int maxRow = Math.max(0, tagsCustom.size() - tagsCustomVisibleRows);
			tagsCustomScrollRow = Mth.clamp(tagsCustomScrollRow - (int) Math.signum(deltaY), 0, maxRow);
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
		if (page == Page.TEMPLATES_TAGS && event != null) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				if (tagsCustomEditingId != null) {
					cancelTagsCustomEdit();
					return true;
				}
				if (tagsCustomContextMenuOpen) {
					closeTagsCustomContextMenu();
					return true;
				}
			}
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				if (tagsCustomEditingId != null && tagsCustomEditBox != null && tagsCustomEditBox.visible && tagsCustomEditBox.isFocused()) {
					finishTagsCustomEdit(TagsCustomEditFinish.ENTER);
					return true;
				}
			}
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && templatesContextMenuOpen) {
			closeTemplatesContextMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		super.tick();
		if (page == Page.WAYPOINTS_LABEL_STYLIST) {
			stylistMaybeSavePreviewColor(false);
		}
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

				if (cfg.deathWaypoints) {
					y = addToggleRowWithButton(y, btnH, rowGap,
						"Death waypoints",
						"Create a temporary waypoint at your death location.",
						() -> cfg.deathWaypoints,
						v -> {
							boolean prev = cfg.deathWaypoints;
							cfg.deathWaypoints = v;
							wWaypointsClient.saveConfig();
							if (prev != v) {
								wWaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(v);
							}
							init();
						},
						true,
						"Configure",
						() -> {
							if (this.minecraft != null) {
								this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.DEATH));
							}
						}
					);
				} else {
					y = addToggleRow(
						y,
						btnH,
						rowGap,
						"Death waypoints",
						"Create a temporary waypoint at your death location.",
						() -> cfg.deathWaypoints,
						v -> {
							boolean prev = cfg.deathWaypoints;
							cfg.deathWaypoints = v;
							wWaypointsClient.saveConfig();
							if (prev != v) {
								wWaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(v);
							}
							init();
						},
						true
					);
				}

				y += 6;
				var sortOrder = new GlassyDropdown<>(0, 0, 10, btnH,
					List.of(WwConfig.WaypointMenuSortOrder.PROXIMITY, WwConfig.WaypointMenuSortOrder.ALPHABETICAL, WwConfig.WaypointMenuSortOrder.CUSTOM),
					cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : WwConfig.WaypointMenuSortOrder.PROXIMITY,
					v -> switch (v) {
						case PROXIMITY -> "Proximity";
						case ALPHABETICAL -> "Alphabetical";
						case CUSTOM -> "Custom";
					},
					v -> {
						cfg.waypointMenuSortOrder = v;
						wWaypointsClient.saveConfig();
					}
				);
				y = addSettingRow(y, btnH, rowGap, "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", sortOrder);

				y += 10;
				y = addHeader(y, "UI");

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
					v -> Component.literal(String.format(Locale.ROOT, "%d", Math.round(v))),
					2.0f
				);
				menuScaleSlider.active = cfg.ignoreMinecraftGuiScale;
				y = addSettingRow(
					y,
					btnH,
					rowGap,
					"Scale",
					cfg.ignoreMinecraftGuiScale ? "Only used when Ignore Minecraft GUI scale is ON." : "Disabled: enable Ignore Minecraft GUI scale.",
					menuScaleSlider
				);
				y += 6;

				AbstractSliderButton darkness = new PercentSlider(0, 0, 10, btnH,
					() -> cfg.menuBackgroundDarknessPercent,
					v -> {
						cfg.menuBackgroundDarknessPercent = Math.max(0, Math.min(100, v));
						wWaypointsClient.saveConfig();
					},
					v -> Component.literal(v + "%"),
					50
				);
				y = addSettingRow(y, btnH, rowGap, "Menu background darkness", "How dark the backdrop around menus is.", darkness);

				// Menu background blur removed in 0.3.0-dev.

				y += 10;
				y = addHeader(y, "Keybinds");

				AbstractSliderButton hideThreshold = new RangedIntSlider(0, 0, 10, btnH,
					() -> Math.max(0, cfg.hideWaypointsDistanceThreshold),
					v -> {
						cfg.hideWaypointsDistanceThreshold = Math.max(0, Math.min(100_000, v));
						wWaypointsClient.saveConfig();
					},
					0,
					1000,
					1,
					v -> Component.literal(Integer.toString(Math.max(0, v))),
					0
				);
				y = addSettingRow(
					y,
					btnH,
					rowGap,
					"Hide threshold",
					"Used by the Hide Waypoints keybind: while active, hide items farther than this (0 = hide all).",
					hideThreshold
				);

				y += 10;
				y = addHeader(y, "Advanced");

				y = addToggleRow(y, btnH, rowGap,
					"Target ignores foliage",
					"When ON, sneak targeting ignores short/tall grass, flowers, etc.",
					() -> cfg.targetIgnoresFoliage == null || cfg.targetIgnoresFoliage,
					v -> {
						cfg.targetIgnoresFoliage = v;
						wWaypointsClient.saveConfig();
					},
					true
				);
			}
			case WAYPOINTS_LABEL_STYLIST -> buildWaypointLabelStylistPage(startY, btnH, rowGap);
			case DEFAULTS -> buildDefaultsLandingPage(startY, btnH, rowGap);
			case DEFAULTS_SINGLE -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.SINGLE);
			case DEFAULTS_CLUMP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.CLUMP);
			case DEFAULTS_GROUP -> buildDefaultsTypePage(startY, btnH, rowGap, DefaultsKind.GROUP);
			case QUICK_SETTINGS -> buildQuickControlsPage(startY, btnH, rowGap);
			case TEMPLATES -> buildTemplatesEmbeddedPage(startY, btnH, rowGap);
			case TEMPLATES_TAGS -> buildTagsOverhaulPage(startY, btnH, rowGap);
			case HOPLITE -> buildHoplitePage(startY, btnH, rowGap);
			case HOPLITE_EXTRAS -> buildHopliteExtrasPage(startY, btnH, rowGap);
			case IMPORT -> buildImportPage(startY, btnH, rowGap);
		}
	}

	private static boolean canResetPage(Page page) {
		if (page == null) {
			return false;
		}
		return switch (page) {
			case DEFAULTS, TEMPLATES, TEMPLATES_TAGS, IMPORT -> false;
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
				cfg.deathWaypoints = defaults.deathWaypoints;
				cfg.deathWaypointAppearance = defaults.deathWaypointAppearance;
				cfg.deathWaypointDeleteOnArrivalDefault = defaults.deathWaypointDeleteOnArrivalDefault;
				cfg.targetIgnoresFoliage = defaults.targetIgnoresFoliage;
				cfg.waypointRenderMode = defaults.waypointRenderMode;
				cfg.ignoreFov = defaults.ignoreFov;
				cfg.ignoreFovBaselineDeg = defaults.ignoreFovBaselineDeg;
				cfg.ignoreMinecraftGuiScale = defaults.ignoreMinecraftGuiScale;
				cfg.waypointMenuGuiScale = defaults.waypointMenuGuiScale;
				cfg.menuBackgroundDarknessPercent = defaults.menuBackgroundDarknessPercent;
				cfg.hideWaypointsDistanceThreshold = defaults.hideWaypointsDistanceThreshold;
			}
			case WAYPOINTS_LABEL_STYLIST -> {
				cfg.showDistance = defaults.showDistance;
				cfg.labelOpacityPercent = defaults.labelOpacityPercent;
				cfg.labelBgPad = defaults.labelBgPad;
				cfg.labelContentScale = defaults.labelContentScale;
				cfg.distanceContentScale = defaults.distanceContentScale;
				cfg.iconScale = defaults.iconScale;
				cfg.colorLabels = defaults.colorLabels;
				cfg.labelTextShadow = defaults.labelTextShadow;
				cfg.labelTextShadowOpacityPercent = defaults.labelTextShadowOpacityPercent;
				cfg.labelTextShadowDarkenMul = defaults.labelTextShadowDarkenMul;
				cfg.waypointScaleExponent = defaults.waypointScaleExponent;
				cfg.labelStylistPreviewColorRgb = defaults.labelStylistPreviewColorRgb;
				restoreStylistPreviewColorFromConfig(cfg);
				WaypointOverlayLabelRenderer.clearSpriteCache();
			}
			case DEFAULTS_SINGLE -> {
				cfg.singleWaypointDefaults = defaults.singleWaypointDefaults;
				cfg.labelEyeOffset = defaults.labelEyeOffset;
				cfg.labelFadeOutRange = defaults.labelFadeOutRange;
				cfg.labelFadeStartBlocks = defaults.labelFadeStartBlocks;
				cfg.labelFadeEndBlocks = defaults.labelFadeEndBlocks;
			}
			case DEFAULTS_CLUMP -> {
				cfg.clumpDefaults = defaults.clumpDefaults;
				cfg.clumpEditDefault = defaults.clumpEditDefault;
				cfg.labelEyeOffset = defaults.labelEyeOffset;
				cfg.labelFadeOutRange = defaults.labelFadeOutRange;
				cfg.labelFadeStartBlocks = defaults.labelFadeStartBlocks;
				cfg.labelFadeEndBlocks = defaults.labelFadeEndBlocks;
			}
			case DEFAULTS_GROUP -> {
				cfg.groupDefaults = defaults.groupDefaults;
				cfg.groupCollapseEnabledByDefault = defaults.groupCollapseEnabledByDefault;
				cfg.groupCollapseDistance = defaults.groupCollapseDistance;
			}
			case QUICK_SETTINGS -> cfg.perWaypointEditor = defaults.perWaypointEditor;
			case HOPLITE -> {
				cfg.hopliteAutoSupplyDropWaypoints = defaults.hopliteAutoSupplyDropWaypoints;
				cfg.hopliteAutoPickCreatesWaypoint = defaults.hopliteAutoPickCreatesWaypoint;
				cfg.hopliteSupplyDropAppearance = defaults.hopliteSupplyDropAppearance;
				cfg.hopliteAutoPickAppearance = defaults.hopliteAutoPickAppearance;
			}
			case HOPLITE_EXTRAS -> {
				cfg.toggleSneakImprovements = defaults.toggleSneakImprovements;
				cfg.sneakKeybindOverrides = defaults.sneakKeybindOverrides;
				cfg.crawlToggleSneakIndicator = defaults.crawlToggleSneakIndicator;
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
		addRowText(y, "Select a Defaults page in the sidebar", "Defaults affect newly created items.", panelLeft + 14, panelWidth - 28, btnH);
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
			case CLUMP -> "Clumps";
			case GROUP -> "Groups";
		};
		y = addHeader(y, title);

		if (kind == DefaultsKind.GROUP) {
			if (d.displayMode != com.wwaypoints.client.Waypoint.DisplayMode.LABEL_ONLY) {
				d.displayMode = com.wwaypoints.client.Waypoint.DisplayMode.LABEL_ONLY;
				wWaypointsClient.saveConfig();
			}

			y = addHeader(y, "Label");

			com.wwaypoints.client.Waypoint.LabelType stylistLabelType =
				(cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != com.wwaypoints.client.Waypoint.LabelType.NONE)
					? cfg.defaultLabelType
					: com.wwaypoints.client.Waypoint.LabelType.INITIAL;
			boolean stylistShowDistance = cfg == null || cfg.showDistance;
			float stylistTotalScale = (cfg != null) ? cfg.iconScale : 1.0f;

			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"Override label stylist",
				"When OFF, uses Label stylist for Label type, Total scale, and Show distance.",
				() -> d.overrideLabelStylist,
				v -> {
					d.overrideLabelStylist = v;
					if (v) {
						if (d.labelType == null || d.labelType == com.wwaypoints.client.Waypoint.LabelType.NONE) {
							d.labelType = stylistLabelType;
						}
						d.showDistance = stylistShowDistance;
						if (d.iconScale == null) {
							d.iconScale = stylistTotalScale;
						}
					}
					wWaypointsClient.saveConfig();
					init();
				},
				true
			);

			if (d.overrideLabelStylist) {
				com.wwaypoints.client.Waypoint.LabelType ltValue =
					(d.labelType != null && d.labelType != com.wwaypoints.client.Waypoint.LabelType.NONE)
						? d.labelType
						: com.wwaypoints.client.Waypoint.LabelType.TEXT;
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
				y = addSettingRow(y, btnH, rowGap, "Label type", null, labelType);

				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Show distance",
					"Show distance under group labels.",
					() -> d.showDistance,
					v -> {
						d.showDistance = v;
						wWaypointsClient.saveConfig();
					},
					true
				);

				AbstractSliderButton totalScale = new RangedFloatSlider(0, 0, 10, btnH,
					() -> d.iconScale != null ? d.iconScale : stylistTotalScale,
					v -> {
						d.iconScale = v;
						wWaypointsClient.saveConfig();
					},
					0.5f,
					4.0f,
					0.1f,
					v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)),
					stylistTotalScale
				);
				y = addSettingRow(y, btnH, rowGap, "Total scale", null, totalScale);
			}

			WwConfig.DefaultColorRule crValue = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.FIXED;
			if (crValue == WwConfig.DefaultColorRule.INHERIT) {
				crValue = WwConfig.DefaultColorRule.FIXED;
			}
			var colorRule = new GlassyDropdown<>(0, 0, 10, btnH,
				List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM),
				crValue,
				v -> switch (v) {
					case FIXED -> "Fixed";
					case RANDOM -> "Random";
					case INHERIT -> "Fixed";
				},
				v -> {
					d.colorRule = (v == WwConfig.DefaultColorRule.INHERIT) ? WwConfig.DefaultColorRule.FIXED : v;
					wWaypointsClient.saveConfig();
					init();
				}
			);
			y = addSettingRow(y, btnH, rowGap, "Color rule", null, colorRule);

			if (crValue == WwConfig.DefaultColorRule.FIXED) {
				int pad = 14;
				int innerX = panelLeft + pad;
				int innerW = Math.max(1, panelWidth - pad * 2);
				int controlW = controlWidthForRows();
				int gap = 12;
				int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
				int controlX = innerX + labelW + gap;
				if (controlX + controlW > panelRight - pad) {
					controlX = panelRight - pad - controlW;
					labelW = Math.max(0, controlX - innerX - gap);
				}
				int labelX = innerX;

				int fixedColorExtra = addRowText(y, "Fixed color", "Pick a fixed color for group labels.", labelX, labelW, btnH);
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
				y += btnH + rowGap + fixedColorExtra;
			}

			y += 10;
			y = addHeader(y, "Properties");
			if (cfg != null) {
				y = addToggleRow(
					y,
					btnH,
					rowGap,
					"Collapse group",
					"When ON, group members collapse into the group label beyond the group collapse distance.",
					() -> cfg.groupCollapseEnabledByDefault,
					v -> {
						cfg.groupCollapseEnabledByDefault = v;
						wWaypointsClient.saveConfig();
					},
					true
				);

				AbstractSliderButton groupCollapseDistanceSlider = new RangedFloatSlider(0, 0, 10, btnH,
					() -> cfg.groupCollapseDistance,
					v -> {
						cfg.groupCollapseDistance = v;
						wWaypointsClient.saveConfig();
					},
					8.0f,
					128.0f,
					1.0f,
					v -> Component.literal(String.format(Locale.ROOT, "%.0f", v)),
					32.0f
				);
				y = addSettingRow(
					y,
					btnH,
					rowGap,
					"Group Collapse Distance",
					"Beyond this distance, group members collapse into the group label (when Collapse group is ON).",
					groupCollapseDistanceSlider
				);
			}
			return;
		}

		com.wwaypoints.client.Waypoint.DisplayMode dmValue = d.displayMode != null ? d.displayMode : com.wwaypoints.client.Waypoint.DisplayMode.BOTH;
		if (dmValue == com.wwaypoints.client.Waypoint.DisplayMode.HIDDEN) {
			dmValue = com.wwaypoints.client.Waypoint.DisplayMode.BOTH;
		}
		boolean labelEnabled = dmValue.includesLabel();
		boolean blockEnabled = dmValue.includesBlock();

		var displayMode = new GlassyDropdown<>(0, 0, 10, btnH,
			List.of(
				com.wwaypoints.client.Waypoint.DisplayMode.BOTH,
				com.wwaypoints.client.Waypoint.DisplayMode.LABEL_ONLY,
				com.wwaypoints.client.Waypoint.DisplayMode.BLOCK_ONLY
			),
			dmValue,
			v -> switch (v) {
				case BOTH -> "Block + Label";
				case LABEL_ONLY -> "Label only";
				case BLOCK_ONLY -> "Block only";
				case HIDDEN -> "Hidden";
			},
			v -> {
				d.displayMode = (v == com.wwaypoints.client.Waypoint.DisplayMode.HIDDEN) ? com.wwaypoints.client.Waypoint.DisplayMode.BOTH : v;
				if (v != null && v.includesLabel() && (d.labelType == null || d.labelType == com.wwaypoints.client.Waypoint.LabelType.NONE)) {
					d.labelType = com.wwaypoints.client.Waypoint.LabelType.INITIAL;
				}
				wWaypointsClient.saveConfig();
				init();
			}
		);

		y += 10;
		y = addHeader(y, "Properties");
		y = addSettingRow(y, btnH, rowGap, "Display mode", "How new items render in-world.", displayMode);

		WwConfig.DefaultColorRule crValue = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
		if (crValue == WwConfig.DefaultColorRule.INHERIT) {
			crValue = WwConfig.DefaultColorRule.FIXED;
		}
		var colorRule = new GlassyDropdown<>(0, 0, 10, btnH,
			List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM),
			crValue,
			v -> switch (v) {
				case FIXED -> "Fixed";
				case RANDOM -> "Random";
				case INHERIT -> "Fixed";
			},
			v -> {
				d.colorRule = (v == WwConfig.DefaultColorRule.INHERIT) ? WwConfig.DefaultColorRule.FIXED : v;
				wWaypointsClient.saveConfig();
				init();
			}
		);
		y = addSettingRow(y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRule);

		if (crValue == WwConfig.DefaultColorRule.FIXED) {
			int pad = 14;
			int innerX = panelLeft + pad;
			int innerW = Math.max(1, panelWidth - pad * 2);
			int controlW = controlWidthForRows();
			int gap = 12;
			int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
			int controlX = innerX + labelW + gap;
			if (controlX + controlW > panelRight - pad) {
				controlX = panelRight - pad - controlW;
				labelW = Math.max(0, controlX - innerX - gap);
			}
			int labelX = innerX;

			int fixedColorExtra = addRowText(y, "Fixed color", "Pick a fixed color for new items.", labelX, labelW, btnH);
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
			y += btnH + rowGap + fixedColorExtra;
		}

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

		y += 10;
		y = addHeader(y, "Label");

		com.wwaypoints.client.Waypoint.LabelType stylistLabelType =
			(cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != com.wwaypoints.client.Waypoint.LabelType.NONE)
				? cfg.defaultLabelType
				: com.wwaypoints.client.Waypoint.LabelType.INITIAL;
		boolean stylistShowDistance = cfg == null || cfg.showDistance;
		float stylistTotalScale = (cfg != null) ? cfg.iconScale : 1.0f;

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Override label stylist",
			labelEnabled
				? "When OFF, uses Label stylist for Label type, Total scale, and Show distance."
				: "Disabled: Display mode does not include labels.",
			() -> d.overrideLabelStylist,
			v -> {
				d.overrideLabelStylist = v;
				if (v) {
					if (d.labelType == null || d.labelType == com.wwaypoints.client.Waypoint.LabelType.NONE) {
						d.labelType = stylistLabelType;
					}
					d.showDistance = stylistShowDistance;
					if (d.iconScale == null) {
						d.iconScale = stylistTotalScale;
					}
				}
				wWaypointsClient.saveConfig();
				init();
			},
			labelEnabled
		);

		if (labelEnabled && d.overrideLabelStylist) {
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

			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"Show distance",
				"Show distance under labels.",
				() -> d.showDistance,
				v -> {
					d.showDistance = v;
					wWaypointsClient.saveConfig();
				},
				true
			);

			AbstractSliderButton totalScale = new RangedFloatSlider(0, 0, 10, btnH,
				() -> d.iconScale != null ? d.iconScale : stylistTotalScale,
				v -> {
					d.iconScale = v;
					wWaypointsClient.saveConfig();
				},
				0.5f,
				4.0f,
				0.1f,
				v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)),
				stylistTotalScale
			);
			y = addSettingRow(y, btnH, rowGap, "Total scale", null, totalScale);

			if ((kind == DefaultsKind.SINGLE || kind == DefaultsKind.CLUMP) && cfg != null) {
				float globalLabelHeight = cfg.labelEyeOffset;
				AbstractSliderButton labelHeight = new RangedFloatSlider(0, 0, 10, btnH,
					() -> d.labelEyeOffset != null ? d.labelEyeOffset : Float.NaN,
					v -> {
						if (Math.abs(v - globalLabelHeight) < 0.01f) {
							d.labelEyeOffset = null;
						} else {
							d.labelEyeOffset = v;
						}
						wWaypointsClient.saveConfig();
					},
					0.0f,
					10.0f,
					0.1f,
					v -> Component.literal(Float.isNaN(v)
						? String.format(Locale.ROOT, "Default (%.1f)", globalLabelHeight)
						: String.format(Locale.ROOT, "%.1f", v)
					),
					globalLabelHeight,
					true
				);
				y = addSettingRow(y, btnH, rowGap, "Label height", "Overrides the global Label height for this type.", labelHeight);

				float rawGlobalFadeStart = cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0f;
				float rawGlobalFadeEnd = cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0f;
				float globalFadeStart = Math.max(rawGlobalFadeStart, rawGlobalFadeEnd);
				float globalFadeEnd = Math.min(rawGlobalFadeStart, rawGlobalFadeEnd);

				GlassyRangeSlider labelFade = new GlassyRangeSlider(0, 0, 10, btnH,
					0.0f,
					10.0f,
					0.1f,
					2.0f,
					() -> d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart,
					() -> d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd,
					(start, end) -> {
						boolean matchesDefault = Math.abs(start - globalFadeStart) < 0.05f && Math.abs(end - globalFadeEnd) < 0.05f;
						if (matchesDefault) {
							d.labelFadeStartBlocks = null;
							d.labelFadeEndBlocks = null;
						} else {
							d.labelFadeStartBlocks = start;
							d.labelFadeEndBlocks = end;
						}
						wWaypointsClient.saveConfig();
					},
					() -> {
						boolean overridden = d.labelFadeStartBlocks != null && d.labelFadeEndBlocks != null;
						float start = d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart;
						float end = d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd;
						return Component.literal(overridden
							? String.format(Locale.ROOT, "Start %.1f  End %.1f", start, end)
							: String.format(Locale.ROOT, "Default (%.1f  -> %.1f)", globalFadeStart, globalFadeEnd)
						);
					},
					() -> globalFadeStart,
					() -> globalFadeEnd
				);
				y = addSettingRow(y, btnH, rowGap, "Label fade range", "Fade labels when close (blocks). Set where fade starts and ends.", labelFade);
			}
		}

		y += 10;
		y = addHeader(y, "Block");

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

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Extra options",
			"Show advanced block defaults (opacity, thickness).",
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
				v -> Component.literal(Float.isNaN(v) ? "Default" : String.format(Locale.ROOT, "%.1f", v)),
				2.0f
			);
			outlineThickness.active = blockEnabled;
			y = addSettingRow(y, btnH, rowGap, "Outline thickness", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineThickness);
		}
	}

	private void buildQuickControlsPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Quick Settings");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int pad = 14;
		int introExtra = addRowText(y, "Choose which overrides appear in the waypoint editor", "Unchecked controls are hidden in the waypoint editor.", panelLeft + pad, panelWidth - pad * 2, btnH);
		y += btnH + rowGap + 6 + introExtra;

		y += 6;

		y = addHeader(y, "Label");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Label Scale",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickLabelScale,
			v -> {
				cfg.perWaypointEditor.quickLabelScale = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Show Distance",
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
			"Label Fade Range",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickLabelFadeRange == null || cfg.perWaypointEditor.quickLabelFadeRange,
			v -> {
				cfg.perWaypointEditor.quickLabelFadeRange = v;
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
			"Render Through Walls",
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
			"Outline Thickness",
			"Quick override in the waypoint editor.",
			() -> cfg.perWaypointEditor.quickOutlineThickness,
			v -> {
				cfg.perWaypointEditor.quickOutlineThickness = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y += 6;
		y = addHeader(y, "Properties");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Group Collapse",
			"Show the Collapse Group quick setting when editing a group.",
			() -> cfg.perWaypointEditor.quickGroupCollapse,
			v -> {
				cfg.perWaypointEditor.quickGroupCollapse = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Group Collapse Distance",
			"Show the Collapse Distance quick setting when editing a group.",
			() -> cfg.perWaypointEditor.quickGroupCollapseDistance,
			v -> {
				cfg.perWaypointEditor.quickGroupCollapseDistance = v;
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
		GlassyButton rename = new GlassyButton(panelLeft, btnY, btnW, btnH, Component.literal("Rename"), this::renameSelectedTemplate);
		addRenderableWidget(rename);

		GlassyButton editGroup = new GlassyButton(panelLeft + (btnW + btnGap), btnY, btnW, btnH, Component.literal("Edit"), this::editSelectedTemplateGroup);
		addRenderableWidget(editGroup);

		GlassyButton delete = new GlassyButton(panelLeft + (btnW + btnGap) * 2, btnY, btnW, btnH, Component.literal("Delete"), this::deleteSelectedTemplate, true, GlassyButton.Style.DANGER);
		addRenderableWidget(delete);

		boolean ok = templatesSelectedIdx >= 0 && templatesSelectedIdx < templates.size();
		rename.active = ok;
		editGroup.active = ok;
		delete.active = ok;
	}

	private void buildTagsOverhaulPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Tags");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		y = addHeader(y, "Functionality");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Only show selected tag",
			"When ON, the Waypoints menu tag filter persists after closing and also filters in-world rendering.",
			() -> cfg.onlyShowSelectedTag,
			v -> {
				cfg.onlyShowSelectedTag = v;
				if (!cfg.onlyShowSelectedTag) {
					cfg.waypointMenuTagFilterId = "__all__";
				}
				wWaypointsClient.saveConfig();
			},
			true
		);

		y += 10;
		y = addHeader(y, "Built-in tags");
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Single",
			"Show the Single tag in the Waypoints filter list.",
			() -> cfg.showBuiltinTagSingle,
			v -> {
				cfg.showBuiltinTagSingle = v;
				wWaypointsClient.saveConfig();
			},
			true
		);
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Clumps",
			"Show the Clumps tag in the Waypoints filter list.",
			() -> cfg.showBuiltinTagClumps,
			v -> {
				cfg.showBuiltinTagClumps = v;
				wWaypointsClient.saveConfig();
			},
			true
		);
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Label Only",
			"Show the Label Only tag in the Waypoints filter list.",
			() -> cfg.showBuiltinTagLabelOnly,
			v -> {
				cfg.showBuiltinTagLabelOnly = v;
				wWaypointsClient.saveConfig();
			},
			true
		);
		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Block Only",
			"Show the Block Only tag in the Waypoints filter list.",
			() -> cfg.showBuiltinTagBlockOnly,
			v -> {
				cfg.showBuiltinTagBlockOnly = v;
				wWaypointsClient.saveConfig();
			},
			true
		);

		y += 10;
		y = addHeader(y, "Feature tags");
		boolean deathEnabled = cfg.deathWaypoints;
		GlassyButton deathPill = new GlassyButton(0, 0, 10, btnH,
			Component.literal(deathEnabled ? "Enabled" : "Disabled"),
			() -> {
			}
		);
		deathPill.active = false;
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"Deaths",
			deathEnabled ? "Tag is available while Death waypoints are enabled." : "Enable Death waypoints in General to use this tag.",
			deathPill
		);

		boolean hopliteEnabled = cfg.hopliteEnabled;
		GlassyButton hoplitePill = new GlassyButton(0, 0, 10, btnH,
			Component.literal(hopliteEnabled ? "Enabled" : "Disabled"),
			() -> {
			}
		);
		hoplitePill.active = false;
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"Hoplite",
			hopliteEnabled ? "Tag is available while Hoplite features are enabled." : "Enable Hoplite features to use this tag.",
			hoplitePill
		);

		y += 10;
		buildTagsManagerListPage(y, btnH, rowGap);
	}

	private void buildTagsManagerPage(int startY, int btnH, int rowGap) {
		final String NONE = "__none__";
		int y = startY;
		y = addHeader(y, "Your tags");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int pad = 14;
		int introExtra = addRowText(y, "Manage custom tags", "Used for waypoints, clumps, and groups.", panelLeft + pad, panelWidth - pad * 2, btnH);
		y += btnH + rowGap + 6 + introExtra;

		EditBox create = new EditBox(this.font, 0, 0, 10, btnH, Component.literal("New tag"));
		create.setHint(Component.literal("New tag..."));
		create.setValue(tagsCreateText != null ? tagsCreateText : "");
		create.setResponder(v -> tagsCreateText = v != null ? v : "");
		y = addSettingRow(y, btnH, rowGap, "New tag", null, create);

		GlassyButton createBtn = new GlassyButton(0, 0, 10, btnH, Component.literal("Create"), () -> {
			String id = com.wwaypoints.client.WwTagRegistry.create(cfg, tagsCreateText);
			if (id != null) {
				tagsManageId = id;
				tagsRenameText = com.wwaypoints.client.WwTagRegistry.nameForId(cfg, id);
				tagsCreateText = "";
				wWaypointsClient.saveConfig();
				init();
			}
		});
		y = addSettingRow(y, btnH, rowGap, "Create", "Creates a new custom tag.", createBtn);
		y += 8;

		List<WwConfig.CustomTag> customTags = new ArrayList<>(com.wwaypoints.client.WwTagRegistry.tags(cfg));
		customTags.removeIf(t -> t == null || t.id == null || t.id.isBlank() || t.name == null || t.name.isBlank());
		// Preserve config order; users can reorder via drag.

		List<String> manageIds = new ArrayList<>();
		manageIds.add(NONE);
		for (WwConfig.CustomTag t : customTags) {
			manageIds.add(t.id);
		}
		if (tagsManageId == null || (!NONE.equals(tagsManageId) && !manageIds.contains(tagsManageId))) {
			tagsManageId = NONE;
		}

		GlassyDropdown<String> manage = new GlassyDropdown<>(0, 0, 10, btnH,
			manageIds,
			tagsManageId,
			id -> id != null && id.equals(NONE) ? "(Select tag…)" : com.wwaypoints.client.WwTagRegistry.nameForId(cfg, id),
			id -> {
				tagsManageId = id != null ? id : NONE;
				tagsRenameText = (!NONE.equals(tagsManageId)) ? com.wwaypoints.client.WwTagRegistry.nameForId(cfg, tagsManageId) : "";
				init();
			}
		);
		y = addSettingRow(y, btnH, rowGap, "Manage", null, manage);

		boolean hasSelection = tagsManageId != null && !NONE.equals(tagsManageId);

		EditBox rename = new EditBox(this.font, 0, 0, 10, btnH, Component.literal("Rename"));
		rename.setHint(Component.literal("New name..."));
		rename.setValue(tagsRenameText != null ? tagsRenameText : "");
		rename.setResponder(v -> tagsRenameText = v != null ? v : "");
		rename.active = hasSelection;
		y = addSettingRow(y, btnH, rowGap, "Rename", hasSelection ? null : "Select a tag first.", rename);

		GlassyButton renameBtn = new GlassyButton(0, 0, 10, btnH, Component.literal("Rename"), () -> {
			if (!hasSelection) {
				return;
			}
			if (com.wwaypoints.client.WwTagRegistry.rename(cfg, tagsManageId, tagsRenameText)) {
				wWaypointsClient.saveConfig();
				init();
			}
		});
		renameBtn.active = hasSelection;
		y = addSettingRow(y, btnH, rowGap, "Apply rename", null, renameBtn);

		GlassyButton deleteBtn = new GlassyButton(0, 0, 10, btnH, Component.literal("Delete tag"), () -> {
			if (!hasSelection || this.minecraft == null) {
				return;
			}
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					com.wwaypoints.client.WwTagRegistry.delete(cfg, tagsManageId);
					boolean changed = false;
					for (com.wwaypoints.client.Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
						if (wp == null) continue;
						if (wp.hasCustomTagId(tagsManageId)) {
							wp.removeCustomTagId(tagsManageId);
							changed = true;
						}
					}
					tagsManageId = NONE;
					tagsRenameText = "";
					wWaypointsClient.saveConfig();
					if (changed) {
						wWaypointsClient.saveWaypoints();
					}
				}
				this.minecraft.setScreen(this);
				init();
			}, Component.literal("Delete tag?"), Component.literal("Removes it from all items (does not delete any waypoints)."));
			this.minecraft.setScreen(confirm);
		});
		deleteBtn.active = hasSelection;
		y = addSettingRow(y, btnH, rowGap, "Delete", "Removes this tag from all items.", deleteBtn);
	}

	private void buildTagsManagerListPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Your tags");

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int pad = 14;
		int introExtra = addRowText(y, "Manage custom tags", "Used for waypoints, clumps, and groups.", panelLeft + pad, panelWidth - pad * 2, btnH);
		y += btnH + rowGap + 6 + introExtra;

		List<WwConfig.CustomTag> customTags = new ArrayList<>(com.wwaypoints.client.WwTagRegistry.tags(cfg));
		customTags.removeIf(t -> t == null || t.id == null || t.id.isBlank() || t.name == null || t.name.isBlank());
		// Preserve config order; users can reorder via drag.
		tagsCustom = customTags;

		if (tagsCustomSelectedId != null && tagsCustom.stream().noneMatch(t -> t != null && tagsCustomSelectedId.equals(t.id))) {
			tagsCustomSelectedId = null;
		}
		if (tagsCustomEditingId != null && tagsCustom.stream().noneMatch(t -> t != null && tagsCustomEditingId.equals(t.id))) {
			tagsCustomEditingId = null;
			tagsCustomEditingNew = false;
		}

		tagsCustomRowH = Math.max(18, btnH + 6);
		int listY = y + 4;
		int listH = Math.max(60, (contentBottom - listY) - (btnH + rowGap + 2));
		tagsCustomVisibleRows = Math.max(1, listH / tagsCustomRowH);

		if (tagsCustomEditingId != null) {
			tagsCustomSelectedId = tagsCustomEditingId;
			int idx = tagsCustomIndexById(tagsCustomEditingId);
			if (idx >= 0) {
				if (idx < tagsCustomScrollRow) {
					tagsCustomScrollRow = idx;
				} else if (idx >= tagsCustomScrollRow + tagsCustomVisibleRows) {
					tagsCustomScrollRow = Math.max(0, idx - tagsCustomVisibleRows + 1);
				}
			}
		}

		int maxRow = Math.max(0, tagsCustom.size() - tagsCustomVisibleRows);
		tagsCustomScrollRow = Mth.clamp(tagsCustomScrollRow, 0, maxRow);

		tagsCustomListX = panelLeft;
		tagsCustomListY = listY;
		tagsCustomListW = panelWidth;
		tagsCustomListH = listH;

		int btnY = tagsCustomListY + tagsCustomListH + rowGap;
		int btnW = Math.min(200, panelWidth);
		GlassyButton create = new GlassyButton(panelLeft, btnY, btnW, btnH, Component.literal("Create New Tag"), this::createNewTagAndEdit);
		addRenderableWidget(create);
		putTip(create, "Creates a new tag and lets you rename it.", "Right-click a tag for more options.");

		if (tagsCustomEditingId != null) {
			int idx = tagsCustomIndexById(tagsCustomEditingId);
			if (idx >= 0) {
				int row = idx - tagsCustomScrollRow;
				int rowY = tagsCustomListY + row * tagsCustomRowH + Math.max(0, (tagsCustomRowH - btnH) / 2);
				if (tagsCustomEditBox == null) {
					tagsCustomEditBox = new EditBox(this.font, 0, 0, 10, btnH, Component.literal("Tag name"));
					tagsCustomEditBox.setMaxLength(48);
				}
				tagsCustomEditBox.setX(tagsCustomListX + 6);
				tagsCustomEditBox.setY(rowY);
				tagsCustomEditBox.setWidth(Math.max(20, tagsCustomListW - 12));
				tagsCustomEditBox.setHeight(btnH);
				tagsCustomEditBox.setValue(com.wwaypoints.client.WwTagRegistry.nameForId(cfg, tagsCustomEditingId));
				tagsCustomEditBox.visible = true;
				tagsCustomEditBox.active = true;
				addRenderableWidget(tagsCustomEditBox);
				setFocused(tagsCustomEditBox);
				tagsCustomEditBox.setFocused(true);
			}
		}
	}

	private boolean isMouseOverTagsCustomList(double mouseX, double mouseY) {
		if (page != Page.TEMPLATES_TAGS || tagsCustomListW <= 0 || tagsCustomListH <= 0) {
			return false;
		}
		int y0 = tagsCustomListY - contentScroll;
		return mouseX >= tagsCustomListX && mouseX <= tagsCustomListX + tagsCustomListW
			&& mouseY >= y0 && mouseY <= y0 + tagsCustomListH;
	}

	private int tagsCustomIndexAt(double mouseX, double mouseY) {
		if (!isMouseOverTagsCustomList(mouseX, mouseY) || tagsCustomRowH <= 0) {
			return -1;
		}
		int y0 = tagsCustomListY - contentScroll;
		int row = (int) ((mouseY - y0) / tagsCustomRowH);
		if (row < 0 || row >= tagsCustomVisibleRows) {
			return -1;
		}
		int idx = tagsCustomScrollRow + row;
		return idx >= 0 && idx < tagsCustom.size() ? idx : -1;
	}

	private int tagsCustomIndexForDrag(double mouseY) {
		if (page != Page.TEMPLATES_TAGS || tagsCustomRowH <= 0 || tagsCustomListW <= 0 || tagsCustomListH <= 0 || tagsCustom.isEmpty()) {
			return -1;
		}
		int y0 = tagsCustomListY - contentScroll;
		int row = (int) ((mouseY - y0) / tagsCustomRowH);
		row = Mth.clamp(row, 0, Math.max(0, tagsCustomVisibleRows - 1));
		int idx = tagsCustomScrollRow + row;
		return Mth.clamp(idx, 0, tagsCustom.size() - 1);
	}

	private int tagsCustomIndexById(String id) {
		if (id == null || id.isBlank()) {
			return -1;
		}
		for (int i = 0; i < tagsCustom.size(); i++) {
			WwConfig.CustomTag t = tagsCustom.get(i);
			if (t != null && id.equals(t.id)) {
				return i;
			}
		}
		return -1;
	}

	private void moveCustomTagToIndex(String tagId, int toIdx) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || tagId == null || tagId.isBlank() || tagsCustom == null || tagsCustom.isEmpty()) {
			return;
		}
		int fromIdx = tagsCustomIndexById(tagId);
		if (fromIdx < 0) {
			return;
		}
		toIdx = Mth.clamp(toIdx, 0, tagsCustom.size() - 1);
		if (fromIdx == toIdx) {
			return;
		}

		WwConfig.CustomTag moved = tagsCustom.get(fromIdx);
		if (moved == null) {
			return;
		}
		List<WwConfig.CustomTag> nextVisible = new ArrayList<>(tagsCustom);
		nextVisible.remove(fromIdx);
		nextVisible.add(toIdx, moved);
		tagsCustom = nextVisible;

		List<WwConfig.CustomTag> reordered = new ArrayList<>();
		for (WwConfig.CustomTag t : tagsCustom) {
			if (t != null) {
				reordered.add(t);
			}
		}
		// Preserve any invalid entries at the end (rare, but safe).
		if (cfg.customTags != null) {
			for (WwConfig.CustomTag t : cfg.customTags) {
				if (t == null || t.id == null || t.id.isBlank() || t.name == null || t.name.isBlank()) {
					reordered.add(t);
				}
			}
		}
		cfg.customTags = reordered;
		wWaypointsClient.saveConfig();
	}

	private void renderTagsCustomList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (tagsCustomListW <= 0 || tagsCustomListH <= 0) {
			return;
		}

		int x = tagsCustomListX;
		int y = tagsCustomListY - contentScroll;
		int w = tagsCustomListW;
		int h = tagsCustomListH;

		guiGraphics.fill(x, y, x + w, y + h, 0x20101010);
		guiGraphics.renderOutline(x, y, w, h, 0x30303030);

		if (tagsCustom.isEmpty()) {
			guiGraphics.drawCenteredString(this.font, Component.literal("You have no tags"), x + w / 2, y + h / 2 - 4, TEXT_SUBTLE);
			return;
		}

		int end = Math.min(tagsCustom.size(), tagsCustomScrollRow + tagsCustomVisibleRows);
		for (int i = tagsCustomScrollRow; i < end; i++) {
			int rowY = y + (i - tagsCustomScrollRow) * tagsCustomRowH;
			boolean hovered = isMouseOverTagsCustomList(mouseX, mouseY) && mouseY >= rowY && mouseY <= rowY + tagsCustomRowH;
			WwConfig.CustomTag t = tagsCustom.get(i);
			if (t == null) continue;

			boolean selected = t.id != null && t.id.equals(tagsCustomSelectedId);
			int bg = selected ? 0x50335468 : hovered ? 0x2A2A2A2A : 0;
			if (bg != 0) {
				guiGraphics.fill(x + 1, rowY, x + w - 1, rowY + tagsCustomRowH, bg);
			}

			String name = t.name != null ? t.name : "";
			int textColor = t.enabled ? 0xFFE6E6E6 : 0xFF7F8A98;
			guiGraphics.drawString(this.font, Component.literal(name), x + 8, rowY + (tagsCustomRowH - 8) / 2, textColor, false);
			if (!t.enabled) {
				String badge = "Disabled";
				int badgeW = this.font.width(badge);
				guiGraphics.drawString(this.font, Component.literal(badge), x + w - 8 - badgeW, rowY + (tagsCustomRowH - 8) / 2, 0xFFDD6B6B, false);
			}
		}

		if (tagsCustom.size() > tagsCustomVisibleRows) {
			int trackX = x + w - 3;
			int trackY0 = y + 1;
			int trackY1 = y + h - 1;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) tagsCustomVisibleRows / (double) tagsCustom.size() * trackH));
			int maxRow = Math.max(1, tagsCustom.size() - tagsCustomVisibleRows);
			int thumbY = trackY0 + (int) Math.round((tagsCustomScrollRow / (double) maxRow) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}
	}

	private void startTagsCustomRename(String tagId) {
		if (tagId == null || tagId.isBlank()) {
			return;
		}
		closeTagsCustomContextMenu();
		tagsCustomEditingId = tagId;
		tagsCustomEditingNew = false;
		init();
	}

	private void cancelTagsCustomEdit() {
		tagsCustomEditingId = null;
		tagsCustomEditingNew = false;
		init();
	}

	private boolean finishTagsCustomEdit(TagsCustomEditFinish finish) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || tagsCustomEditingId == null || tagsCustomEditingId.isBlank() || tagsCustomEditBox == null) {
			return false;
		}
		String next = tagsCustomEditBox.getValue();
		if (next == null || next.isBlank()) {
			// Click-out or Enter on blank reverts.
			cancelTagsCustomEdit();
			return true;
		}
		if (!com.wwaypoints.client.WwTagRegistry.rename(cfg, tagsCustomEditingId, next)) {
			showStatus(Component.literal("Tag name already exists."), ChatFormatting.RED);
			if (finish == TagsCustomEditFinish.CLICK_OUT) {
				cancelTagsCustomEdit();
				return true;
			}
			return false;
		}
		wWaypointsClient.saveConfig();
		tagsCustomEditingId = null;
		tagsCustomEditingNew = false;
		init();
		return true;
	}

	private void createNewTagAndEdit() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		String base = "New tag";
		String name = base;
		int i = 2;
		while (com.wwaypoints.client.WwTagRegistry.existsByName(cfg, name)) {
			name = base + " " + i++;
		}
		String id = com.wwaypoints.client.WwTagRegistry.create(cfg, name);
		if (id == null) {
			return;
		}
		tagsCustomSelectedId = id;
		tagsCustomEditingId = id;
		tagsCustomEditingNew = true;
		wWaypointsClient.saveConfig();
		init();
	}

	private void openTagsCustomContextMenu(String tagId, int x, int y) {
		closeTagsCustomContextMenu();
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || tagId == null || tagId.isBlank()) {
			return;
		}
		WwConfig.CustomTag tag = com.wwaypoints.client.WwTagRegistry.getById(cfg, tagId);
		if (tag == null) {
			return;
		}
		tagsCustomContextMenuOpen = true;
		tagsCustomContextMenuX = x;
		tagsCustomContextMenuY = y;
		tagsCustomContextMenuTagId = tagId;
		tagsCustomContextMenuActions.clear();

		String toggleLabel = tag.enabled ? "Disable" : "Enable";
		tagsCustomContextMenuActions.add(new TagsContextAction(toggleLabel, false, () -> {
			com.wwaypoints.client.WwTagRegistry.setEnabled(cfg, tagId, !tag.enabled);
			wWaypointsClient.saveConfig();
			init();
		}));
		tagsCustomContextMenuActions.add(new TagsContextAction("Rename", false, () -> startTagsCustomRename(tagId)));
		tagsCustomContextMenuActions.add(new TagsContextAction("Delete", true, () -> confirmDeleteCustomTag(tagId)));
	}

	private void closeTagsCustomContextMenu() {
		tagsCustomContextMenuOpen = false;
		tagsCustomContextMenuTagId = null;
		tagsCustomContextMenuActions.clear();
	}

	private boolean isMouseOverTagsCustomContextMenu(double mouseX, double mouseY) {
		if (!tagsCustomContextMenuOpen || tagsCustomContextMenuActions.isEmpty()) {
			return false;
		}
		int menuX = tagsCustomContextMenuLeft();
		int menuY = tagsCustomContextMenuTop();
		int width = tagsCustomContextMenuWidth();
		int height = tagsCustomContextMenuHeight();
		return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
	}

	private boolean handleTagsCustomContextMenuClick(double mouseX, double mouseY) {
		if (!tagsCustomContextMenuOpen || tagsCustomContextMenuActions.isEmpty()) {
			return false;
		}
		if (!isMouseOverTagsCustomContextMenu(mouseX, mouseY)) {
			return false;
		}
		int rowH = 18;
		int pad = 4;
		int idx = (int) ((mouseY - tagsCustomContextMenuTop() - pad) / rowH);
		if (idx < 0 || idx >= tagsCustomContextMenuActions.size()) {
			return true;
		}
		TagsContextAction action = tagsCustomContextMenuActions.get(idx);
		if (action != null && action.action != null) {
			action.action.run();
		}
		closeTagsCustomContextMenu();
		return true;
	}

	private int tagsCustomContextMenuWidth() {
		int width = 0;
		for (TagsContextAction a : tagsCustomContextMenuActions) {
			if (a != null) {
				width = Math.max(width, this.font.width(a.label));
			}
		}
		return Math.max(120, width + 16);
	}

	private int tagsCustomContextMenuHeight() {
		int pad = 4;
		int rowH = 18;
		return pad * 2 + tagsCustomContextMenuActions.size() * rowH;
	}

	private int tagsCustomContextMenuLeft() {
		int width = tagsCustomContextMenuWidth();
		int minX = panelLeft;
		int maxX = panelRight - width;
		return Math.min(Math.max(tagsCustomContextMenuX, minX), Math.max(minX, maxX));
	}

	private int tagsCustomContextMenuTop() {
		int height = tagsCustomContextMenuHeight();
		int minY = contentTop;
		int maxY = contentBottom - height;
		return Math.min(Math.max(tagsCustomContextMenuY, minY), Math.max(minY, maxY));
	}

	private void renderTagsCustomContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (!tagsCustomContextMenuOpen || tagsCustomContextMenuActions.isEmpty()) {
			return;
		}
		int menuX = tagsCustomContextMenuLeft();
		int menuY = tagsCustomContextMenuTop();
		int width = tagsCustomContextMenuWidth();
		int height = tagsCustomContextMenuHeight();
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, GlassyTheme.ACCENT);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, GlassyTheme.ACCENT);

		int pad = 4;
		int rowH = 18;
		int rowY = menuY + pad;
		for (int i = 0; i < tagsCustomContextMenuActions.size(); i++) {
			TagsContextAction action = tagsCustomContextMenuActions.get(i);
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + rowH;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + rowH, 0x2A4C9AFF);
			}
			int color = action != null && action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6;
			String label = action != null ? action.label : "";
			guiGraphics.drawString(this.font, Component.literal(label), menuX + 8, rowY + 5, color, false);
			rowY += rowH;
		}
	}

	private void confirmDeleteCustomTag(String tagId) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || this.minecraft == null || tagId == null || tagId.isBlank()) {
			return;
		}
		Screen prev = this;
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			Minecraft mc = Minecraft.getInstance();
			if (confirmed) {
				com.wwaypoints.client.WwTagRegistry.delete(cfg, tagId);
				boolean changed = false;
				for (com.wwaypoints.client.Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
					if (wp == null) continue;
					if (wp.hasCustomTagId(tagId)) {
						wp.removeCustomTagId(tagId);
						changed = true;
					}
				}
				tagsCustomSelectedId = null;
				if (tagId.equals(tagsCustomEditingId)) {
					tagsCustomEditingId = null;
					tagsCustomEditingNew = false;
				}
				wWaypointsClient.saveConfig();
				if (changed) {
					wWaypointsClient.saveWaypoints();
				}
			}
			if (mc != null) {
				mc.setScreen(prev);
			}
		}, Component.literal("Delete tag?"), Component.literal("This will remove the tag from all items. This cannot be undone.")));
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

	private void openTemplatesContextMenu(int x, int y) {
		closeTemplatesContextMenu();
		if (selectedTemplate() == null) {
			return;
		}
		templatesContextMenuOpen = true;
		templatesContextMenuX = x;
		templatesContextMenuY = y;
		templatesContextMenuActions.clear();
		templatesContextMenuActions.add(new TemplatesContextAction("Rename", false, this::renameSelectedTemplate));
		templatesContextMenuActions.add(new TemplatesContextAction("Edit", false, this::editSelectedTemplateGroup));
		templatesContextMenuActions.add(new TemplatesContextAction("Delete", true, this::deleteSelectedTemplate));
	}

	private void closeTemplatesContextMenu() {
		templatesContextMenuOpen = false;
		templatesContextMenuActions.clear();
	}

	private int templatesContextMenuWidth() {
		int width = 0;
		for (TemplatesContextAction a : templatesContextMenuActions) {
			if (a != null) {
				width = Math.max(width, this.font.width(a.label));
			}
		}
		return Math.max(120, width + 16);
	}

	private int templatesContextMenuHeight() {
		int pad = 4;
		int rowH = 18;
		return pad * 2 + templatesContextMenuActions.size() * rowH;
	}

	private int templatesContextMenuLeft() {
		int width = templatesContextMenuWidth();
		int minX = templatesListX;
		int maxX = templatesListX + templatesListW - width;
		return Math.min(Math.max(templatesContextMenuX, minX), Math.max(minX, maxX));
	}

	private int templatesContextMenuTop() {
		int height = templatesContextMenuHeight();
		int bottom = templatesListY + templatesListH;
		int desiredTop = templatesContextMenuY;
		if (desiredTop + height > bottom) {
			desiredTop = templatesContextMenuY - height;
		}
		int minY = templatesListY;
		int maxY = bottom - height;
		return Math.min(Math.max(desiredTop, minY), Math.max(minY, maxY));
	}

	private int templatesIndexForDrag(double mouseY) {
		if (page != Page.TEMPLATES || templatesRowH <= 0 || templatesListW <= 0 || templatesListH <= 0 || templates.isEmpty()) {
			return -1;
		}
		int row = (int) ((mouseY - templatesListY) / templatesRowH);
		row = Mth.clamp(row, 0, Math.max(0, templatesVisibleRows - 1));
		int idx = templatesScrollRow + row;
		return Mth.clamp(idx, 0, templates.size() - 1);
	}

	private void moveSelectedTemplateToIndex(int toIdx) {
		com.wwaypoints.client.WaypointTemplates.Template t = selectedTemplate();
		if (t == null || t.name == null || t.name.isBlank()) {
			return;
		}
		int fromIdx = templatesSelectedIdx;
		toIdx = Mth.clamp(toIdx, 0, templates.size() - 1);
		if (fromIdx < 0 || fromIdx >= templates.size() || fromIdx == toIdx) {
			return;
		}
		com.wwaypoints.client.WaypointTemplates.moveTemplateToIndex(t.name, toIdx);
		java.util.ArrayList<com.wwaypoints.client.WaypointTemplates.Template> next = new java.util.ArrayList<>(templates);
		com.wwaypoints.client.WaypointTemplates.Template moved = next.remove(fromIdx);
		next.add(toIdx, moved);
		templates = next;
		templatesSelectedIdx = toIdx;
	}

	private void maybeAutoScrollTemplatesForDrag(double mouseY) {
		if (templates.isEmpty() || templatesVisibleRows <= 0) {
			return;
		}
		int maxRow = Math.max(0, templates.size() - templatesVisibleRows);
		int edge = 10;
		if (mouseY <= templatesListY + edge && templatesScrollRow > 0) {
			templatesScrollRow = Math.max(0, templatesScrollRow - 1);
		} else if (mouseY >= (templatesListY + templatesListH - edge) && templatesScrollRow < maxRow) {
			templatesScrollRow = Math.min(maxRow, templatesScrollRow + 1);
		}
	}

	private void maybeAutoScrollTagsCustomForDrag(double mouseY) {
		if (tagsCustom == null || tagsCustom.isEmpty() || tagsCustomVisibleRows <= 0) {
			return;
		}
		int y0 = tagsCustomListY - contentScroll;
		int maxRow = Math.max(0, tagsCustom.size() - tagsCustomVisibleRows);
		int edge = 10;
		if (mouseY <= y0 + edge && tagsCustomScrollRow > 0) {
			tagsCustomScrollRow = Math.max(0, tagsCustomScrollRow - 1);
		} else if (mouseY >= (y0 + tagsCustomListH - edge) && tagsCustomScrollRow < maxRow) {
			tagsCustomScrollRow = Math.min(maxRow, tagsCustomScrollRow + 1);
		}
	}

	private boolean isMouseOverTemplatesContextMenu(double mouseX, double mouseY) {
		if (!templatesContextMenuOpen || templatesContextMenuActions.isEmpty()) {
			return false;
		}
		int menuX = templatesContextMenuLeft();
		int menuY = templatesContextMenuTop();
		int width = templatesContextMenuWidth();
		int height = templatesContextMenuHeight();
		return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
	}

	private boolean handleTemplatesContextMenuClick(double mouseX, double mouseY) {
		if (!templatesContextMenuOpen || templatesContextMenuActions.isEmpty()) {
			return false;
		}
		if (!isMouseOverTemplatesContextMenu(mouseX, mouseY)) {
			return false;
		}
		int rowH = 18;
		int pad = 4;
		int idx = (int) ((mouseY - templatesContextMenuTop() - pad) / rowH);
		if (idx < 0 || idx >= templatesContextMenuActions.size()) {
			return true;
		}
		TemplatesContextAction action = templatesContextMenuActions.get(idx);
		if (action != null && action.action != null) {
			action.action.run();
		}
		closeTemplatesContextMenu();
		return true;
	}

	private void renderTemplatesContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (page != Page.TEMPLATES || !templatesContextMenuOpen || templatesContextMenuActions.isEmpty()) {
			return;
		}
		int menuX = templatesContextMenuLeft();
		int menuY = templatesContextMenuTop();
		int width = templatesContextMenuWidth();
		int height = templatesContextMenuHeight();
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, GlassyTheme.ACCENT);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, GlassyTheme.ACCENT);

		int pad = 4;
		int rowH = 18;
		int rowY = menuY + pad;
		for (int i = 0; i < templatesContextMenuActions.size(); i++) {
			TemplatesContextAction action = templatesContextMenuActions.get(i);
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + rowH;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + rowH, 0x2A4C9AFF);
			}
			int color = action != null && action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6;
			String label = action != null ? action.label : "";
			guiGraphics.drawString(this.font, Component.literal(label), menuX + 8, rowY + 5, color, false);
			rowY += rowH;
		}
	}

	private void renderTemplatesList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (templatesListW <= 0 || templatesListH <= 0) {
			return;
		}

		guiGraphics.fill(templatesListX, templatesListY, templatesListX + templatesListW, templatesListY + templatesListH, GlassyTheme.CONTROL_BG_DISABLED);
		guiGraphics.renderOutline(templatesListX, templatesListY, templatesListW, templatesListH, GlassyTheme.PANEL_BORDER);

		if (templates.isEmpty()) {
			guiGraphics.drawCenteredString(this.font, Component.literal("No templates yet"), templatesListX + templatesListW / 2, templatesListY + templatesListH / 2 - 4, TEXT_SUBTLE);
			return;
		}

		int end = Math.min(templates.size(), templatesScrollRow + templatesVisibleRows);
		for (int i = templatesScrollRow; i < end; i++) {
			int rowY = templatesListY + (i - templatesScrollRow) * templatesRowH;
			boolean hovered = isMouseOverTemplatesList(mouseX, mouseY) && mouseY >= rowY && mouseY <= rowY + templatesRowH;
			boolean selected = i == templatesSelectedIdx;
			int bg = selected ? GlassyTheme.ROW_SELECTED_BG : hovered ? GlassyTheme.ROW_HOVER_BG : 0;
			if (bg != 0) {
				guiGraphics.fill(templatesListX + 1, rowY, templatesListX + templatesListW - 1, rowY + templatesRowH, bg);
			}
			if (selected) {
				guiGraphics.fill(templatesListX + 1, rowY, templatesListX + 3, rowY + templatesRowH, GlassyTheme.ROW_SELECTED_STRIP);
			}

			com.wwaypoints.client.WaypointTemplates.Template t = templates.get(i);
			if (t == null) continue;
			String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
			int iconX = templatesListX + 4;
			int iconY = rowY + Math.max(2, (templatesRowH - 16) / 2);
			com.wwaypoints.client.WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);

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
			guiGraphics.drawString(this.font, Component.literal(drawName), textX, textY, GlassyTheme.TEXT, false);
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

		y = addToggleRow(
			y,
			btnH,
			rowGap,
			"Enable Hoplite features",
			"Master switch for Hoplite-related waypoints and tagging.",
			() -> cfg.hopliteEnabled,
			v -> {
				cfg.hopliteEnabled = v;
				wWaypointsClient.saveConfig();
				init();
			},
			true
		);

		if (!cfg.hopliteEnabled) {
			return;
		}

		y = addHeader(y, "Auto supply drop");
		if (cfg.hopliteAutoSupplyDropWaypoints) {
			y = addToggleRowWithButton(
				y,
				btnH,
				rowGap,
				"Create waypoints",
				"Automatically creates supply drop waypoints.",
				() -> cfg.hopliteAutoSupplyDropWaypoints,
				v -> {
					cfg.hopliteAutoSupplyDropWaypoints = v;
					wWaypointsClient.saveConfig();
					init();
				},
				true,
				"Configure",
				() -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.SUPPLY_DROP));
					}
				}
			);
		} else {
			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"Create waypoints",
				"Automatically creates supply drop waypoints.",
				() -> cfg.hopliteAutoSupplyDropWaypoints,
				v -> {
					cfg.hopliteAutoSupplyDropWaypoints = v;
					wWaypointsClient.saveConfig();
					init();
				},
				true
			);
		}
		y += 10;

		y = addHeader(y, "Auto pick");
		if (cfg.hopliteAutoPickCreatesWaypoint) {
			y = addToggleRowWithButton(
				y,
				btnH,
				rowGap,
				"Create waypoints",
				"Creates a waypoint when you auto-pick an item.",
				() -> cfg.hopliteAutoPickCreatesWaypoint,
				v -> {
					cfg.hopliteAutoPickCreatesWaypoint = v;
					wWaypointsClient.saveConfig();
					init();
				},
				true,
				"Configure",
				() -> {
					if (this.minecraft != null) {
						this.minecraft.setScreen(new HopliteAppearanceScreen(this, HopliteAppearanceScreen.Kind.AUTO_PICK));
					}
				}
			);
		} else {
			y = addToggleRow(
				y,
				btnH,
				rowGap,
				"Create waypoints",
				"Creates a waypoint when you auto-pick an item.",
				() -> cfg.hopliteAutoPickCreatesWaypoint,
				v -> {
					cfg.hopliteAutoPickCreatesWaypoint = v;
					wWaypointsClient.saveConfig();
					init();
				},
				true
			);
		}
	}

	private void buildHopliteExtrasPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Extras");
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		y = addToggleRowWithButton(
			y,
			btnH,
			rowGap,
			"Toggle Sneak Improvements",
			"Improvements to toggle sneak.",
			() -> cfg.toggleSneakImprovements,
			v -> {
				cfg.toggleSneakImprovements = v;
				wWaypointsClient.saveConfig();
				init();
			},
			true,
			"Configure",
			() -> {
				if (this.minecraft != null) {
					this.minecraft.setScreen(new ToggleSneakConfigScreen(this));
				}
			}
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

	private void buildImportPage(int startY, int btnH, int rowGap) {
		int y = startY;
		y = addHeader(y, "Waypoints");
		GlassyButton wwaypointsIo = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new WwImportExportScreen(this));
			}
		});
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"wWaypoints",
			"Import/export your wWaypoints data to .wwaypoint files or clipboard.",
			wwaypointsIo
		);
		putTip(wwaypointsIo, "Exports current world or all worlds.", "Imports from clipboard or file.");

		GlassyButton otherWorld = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new WwImportFromWorldScreen(this));
			}
		});
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"From Another World",
			"Import waypoints from a different world/server into the current one.",
			otherWorld
		);

		GlassyButton xaeroImport = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new com.wwaypoints.importers.xaero.XaeroImportScreen(this));
			}
		});
		y = addSettingRow(y, btnH, rowGap, "Xaero's Minimap", "Imports Xaero minimap waypoints (xaero/minimap or mods/XaeroWaypoints).", xaeroImport);
		putTip(xaeroImport, "Read-only: does not modify Xaero files.");

		y += 10;
		y = addHeader(y, "Settings");

		GlassyButton exportSettings = new GlassyButton(0, 0, 10, btnH, Component.literal("Save"), this::exportConfigToFile);
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"Export settings",
			"Saves all settings/defaults/pinned icons to a .wsettings file.",
			exportSettings
		);

		GlassyButton importSettings = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), this::importConfigFromFile);
		y = addSettingRow(
			y,
			btnH,
			rowGap,
			"Import settings",
			"Loads settings/defaults/pinned icons from a .wsettings file.",
			importSettings
		);
	}

	private void buildWaypointLabelStylistPage(int startY, int rowH, int rowGap) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		restoreStylistPreviewColorFromConfig(cfg);

		int padOuter = 10;
		int gap = 12;
		int rightPad = 10;

		stylistLeftX = panelLeft + padOuter;
		stylistLeftY = startY;
		stylistLeftH = Math.max(1, contentBottom - startY);
		int availableW = Math.max(1, (panelRight - rightPad) - stylistLeftX);
		int rightMinW = 200;
		int rightMaxW = 300;
		int leftMinW = 460;
		int rightW = Mth.clamp((int) Math.round(availableW * 0.25), rightMinW, rightMaxW);
		int leftW = availableW - gap - rightW;
		if (leftW < leftMinW) {
			rightW = Math.max(rightMinW, availableW - gap - leftMinW);
			leftW = Math.max(1, availableW - gap - rightW);
		}
		stylistLeftW = Math.max(1, leftW);

		stylistRightX = stylistLeftX + stylistLeftW + gap;
		stylistRightY = stylistLeftY;
		stylistRightH = stylistLeftH;
		stylistRightW = Math.max(1, (panelRight - rightPad) - stylistRightX);

		stylistLeftScroll = 0.0;
		stylistLeftScrollWidgets.clear();
		stylistLeftScrollBaseYByWidget.clear();
		stylistLeftScrollDesiredVisible.clear();
		stylistLeftScrollDesiredActive.clear();
		stylistLeftScrollTop = stylistLeftY + 24;
		stylistLeftScrollBottom = stylistLeftY + stylistLeftH - 6;
		stylistLeftScrollContentBottom = stylistLeftScrollTop;

		int pad = 12;
		int innerX = stylistLeftX + pad;
		int innerW = Math.max(1, stylistLeftW - pad * 2);
		int gapRow = 10;
		int controlW = Math.min(260, Math.max(200, (int) Math.round(innerW * 0.42)));
		int labelW = Math.min(280, Math.max(180, innerW - controlW - gapRow));
		int controlX = innerX + labelW + gapRow;
		if (controlX + controlW > stylistLeftX + stylistLeftW - pad) {
			controlX = stylistLeftX + stylistLeftW - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gapRow);
		}
		int labelX = innerX;

		int y = stylistLeftY + 34;

		y = addStylistSectionHeader(y, "Scaling", labelX, innerW);

		AbstractSliderButton totalScale = new RangedFloatSlider(0, 0, 10, rowH,
			() -> cfg.iconScale,
			v -> {
				cfg.iconScale = v;
				saveAfterStylistChange();
			},
			0.5f,
			4.0f,
			0.1f,
			v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)),
			1.0f,
			true
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Total scale", "Global multiplier applied on top of label/distance size.", totalScale);
		putTip(totalScale, "Global multiplier applied on top of label size, distance size, and distance scaling.", "Default: 1.0");

		AbstractSliderButton exponent = new WaypointScaleExponentSlider(0, 0, 10, rowH,
			() -> cfg.waypointScaleExponent,
			v -> {
				cfg.waypointScaleExponent = v;
				saveAfterStylistChange();
			}
			,
			0.10
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Scale curve", "Controls how quickly size falls off with distance.", exponent);
		putTip(exponent, "Controls how quickly waypoint size falls off with distance.", "Lower = stays larger farther away.");

		AbstractSliderButton labelSize = new RangedFloatSlider(0, 0, 10, rowH,
			() -> cfg.labelContentScale,
			v -> {
				cfg.labelContentScale = v;
				saveAfterStylistChange();
			},
			0.50f,
			1.75f,
			0.05f,
			v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)),
			1.0f
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Label size", "Scales the main label content (text/icon).", labelSize);
		putTip(labelSize, "Scales the main label content (text/icon) inside the label box.");

		y = addStylistToggleRow(y, rowH, rowGap, labelX, labelW, controlX, controlW,
			"Show Distance",
			"Shows a separate small distance box under labels (e.g. \"[5m]\", \"[1.0K]\").",
			() -> cfg.showDistance,
			v -> {
				cfg.showDistance = v;
				saveAfterStylistChange();
				double prevScroll = stylistLeftScroll;
				init();
				stylistLeftScroll = prevScroll;
				updateStylistLeftScrollPositions();
			},
			true
		);

		if (cfg.showDistance) {
			AbstractSliderButton distanceSize = new RangedFloatSlider(0, 0, 10, rowH,
				() -> cfg.distanceContentScale,
				v -> {
					cfg.distanceContentScale = v;
					saveAfterStylistChange();
				},
				0.50f,
				2.25f,
				0.05f,
				v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)),
				0.80f
			);
			y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Distance size", "Scales the distance text inside the distance box.", distanceSize);
			putTip(distanceSize, "Scales the distance text inside the distance box.");
		}

		y += 10;
		y = addStylistSectionHeader(y, "Styling", labelX, innerW);

		Waypoint.LabelType defaultLt = (cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE)
			? cfg.defaultLabelType
			: Waypoint.LabelType.INITIAL;
		GlassyDropdown<Waypoint.LabelType> defaultLabelType = new GlassyDropdown<>(0, 0, 10, rowH,
			List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL),
			defaultLt,
			v -> switch (v) {
				case TEXT -> "Text";
				case ICON -> "Icon";
				case INITIAL -> "Initial";
				case NONE -> "Initial";
			},
			v -> {
				cfg.defaultLabelType = v != null ? v : Waypoint.LabelType.INITIAL;
				saveAfterStylistChange();
				// Rebuild to show the label-type-specific options below.
				double prevScroll = stylistLeftScroll;
				init();
				stylistLeftScroll = prevScroll;
				updateStylistLeftScrollPositions();
			}
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Label type", "Default label type for newly created waypoints.", defaultLabelType);
		putTip(defaultLabelType, "Default label type for newly created waypoints.");

		if (defaultLt == Waypoint.LabelType.INITIAL) {
			y = addStylistToggleRow(y, rowH, rowGap, labelX, labelW, controlX, controlW,
				"Always capitalize",
				"Always capitalize the displayed initial.",
				() -> cfg.initialAlwaysCapitalize,
				v -> {
					cfg.initialAlwaysCapitalize = v;
					saveAfterStylistChange();
				},
				true
			);
			y = addStylistToggleRow(y, rowH, rowGap, labelX, labelW, controlX, controlW,
				"Square background",
				"When ON, Initial labels use a square background box.",
				() -> cfg.initialSquareBackground,
				v -> {
					cfg.initialSquareBackground = v;
					saveAfterStylistChange();
				},
				true
			);
		} else if (defaultLt == Waypoint.LabelType.ICON) {
			GlassyIconButton fallbackIcon = new GlassyIconButton(0, 0, 10, rowH, () -> {
				if (this.minecraft == null) return;
				WwConfig c0 = wWaypointsClient.getConfig();
				String current = (c0 != null && c0.labelIconFallbackId != null && !c0.labelIconFallbackId.isBlank()) ? c0.labelIconFallbackId : "minecraft:grass_block";
				this.minecraft.setScreen(new IconPickerScreen(this, id -> {
					WwConfig c = wWaypointsClient.getConfig();
					if (c == null) return;
					c.labelIconFallbackId = id;
					saveAfterStylistChange();
				}, false, current));
			}, () -> {
				WwConfig c = wWaypointsClient.getConfig();
				return (c != null && c.labelIconFallbackId != null && !c.labelIconFallbackId.isBlank()) ? c.labelIconFallbackId : "minecraft:grass_block";
			}, () -> {
				WwConfig c = wWaypointsClient.getConfig();
				String id = (c != null && c.labelIconFallbackId != null && !c.labelIconFallbackId.isBlank()) ? c.labelIconFallbackId : "minecraft:grass_block";
				return Component.literal(WaypointIcons.displayName(id));
			});
			y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Fallback icon", null, fallbackIcon);
		} else if (defaultLt == Waypoint.LabelType.TEXT) {
			// Important: setValue() before the final width is applied can cause the edit box to scroll its text
			// all the way off-screen (making it look empty until it receives focus). Create it at the final size.
			EditBox defaultName = new EditBox(this.font, 0, y, controlW, rowH, Component.literal("Default name"));
			defaultName.setHint(Component.literal("Name"));
			defaultName.setResponder(v -> {
				WwConfig c = wWaypointsClient.getConfig();
				if (c == null) return;
				c.labelTextDefaultName = sanitizeDefaultNameInput(v);
				saveAfterStylistChange();
			});
			y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Default name", null, defaultName);
			defaultName.setValue(sanitizeDefaultNameInput(cfg.labelTextDefaultName));
		}

		AbstractSliderButton bgOpacity = new PercentSlider(0, 0, 10, rowH,
			() -> cfg.labelOpacityPercent,
			v -> {
				cfg.labelOpacityPercent = v;
				saveAfterStylistChange();
			},
			v -> Component.literal(v + "%"),
			50
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Background opacity", null, bgOpacity);
		putTip(bgOpacity, "Default is 50%. Applies to both the label and distance backgrounds.");

		AbstractSliderButton bgPad = new RangedFloatSlider(0, 0, 10, rowH,
			() -> cfg.labelBgPad,
			v -> {
				cfg.labelBgPad = v;
				saveAfterStylistChange();
			},
			0.0f,
			12.0f,
			0.25f,
			v -> Component.literal(String.format(Locale.ROOT, "%.1fpx", v)),
			1.0f
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Background padding", "Inner padding inside the label and distance boxes.", bgPad);
		putTip(bgPad, "Inner padding inside the label and distance boxes.", "Lower = tighter boxes.");

		y = addStylistToggleRow(y, rowH, rowGap, labelX, labelW, controlX, controlW,
			"Text shadow",
			"Drop shadow for readability.",
			() -> cfg.labelTextShadow == null || cfg.labelTextShadow,
			v -> {
				cfg.labelTextShadow = v;
				saveAfterStylistChange();
				double prevScroll = stylistLeftScroll;
				init();
				stylistLeftScroll = prevScroll;
				updateStylistLeftScrollPositions();
			},
			true
		);

		if (cfg.labelTextShadow == null || cfg.labelTextShadow) {
			AbstractSliderButton shadowOpacity = new PercentSlider(0, 0, 10, rowH,
				() -> cfg.labelTextShadowOpacityPercent,
				v -> {
					cfg.labelTextShadowOpacityPercent = v;
					saveAfterStylistChange();
				},
				v -> Component.literal(v + "%"),
				70
			);
			y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Shadow opacity", "Shadow alpha as a % of main text alpha.", shadowOpacity);
			putTip(shadowOpacity, "Shadow alpha as a percentage of main text alpha.");
		}

		y = addStylistToggleRow(y, rowH, rowGap, labelX, labelW, controlX, controlW,
			"Color labels",
			"When ON, label boxes tint using the waypoint color.",
			() -> cfg.colorLabels,
			v -> {
				cfg.colorLabels = v;
				updateStylistColorLabelsDependentUi();
				saveAfterStylistChange();
			},
			true
		);

		y += 10;

		int pickerSize = Math.min(130, Math.max(90, innerW - 72));
		int pickerGap = 6;
		int hueW = 12;
		int pickerW = pickerSize + pickerGap + hueW;
		int pickerX = stylistLeftX + Math.max(0, (stylistLeftW - pickerW) / 2);
		stylistHsvSquareSize = pickerSize;
		stylistHsvSquareX = pickerX;
		stylistHsvHueW = hueW;
		stylistHsvHueX = pickerX + pickerSize + pickerGap;
		stylistHsvSquareBaseY = y + 14;
		stylistHsvHueBaseY = y + 14;
		stylistHsvSquareY = stylistHsvSquareBaseY;
		stylistHsvHueY = stylistHsvHueBaseY;
		y = stylistHsvSquareBaseY + pickerSize + 10;

		y += 10;
		y = addStylistSectionHeader(y, "Properties", labelX, innerW);

		AbstractSliderButton labelHeight = new RangedFloatSlider(0, 0, 10, rowH,
			() -> cfg.labelEyeOffset,
			v -> {
				cfg.labelEyeOffset = v;
				saveAfterStylistChange();
			},
			0.0f,
			10.0f,
			0.1f,
			v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)),
			2.6f,
			true
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Label height", "How high above the waypoint label appears (blocks).", labelHeight);

		GlassyRangeSlider labelFade = new GlassyRangeSlider(0, 0, 10, rowH,
			0.0f,
			10.0f,
			0.1f,
			2.0f,
			() -> cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0f,
			() -> cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0f,
			(start, end) -> {
				cfg.labelFadeStartBlocks = start;
				cfg.labelFadeEndBlocks = end;
				saveAfterStylistChange();
			},
			() -> Component.literal(String.format(Locale.ROOT, "Start %.1f  End %.1f",
				cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0f,
				cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0f
			)),
			() -> 2.0f,
			() -> 1.0f
		);
		y = addStylistSettingRow(y, rowH, rowGap, labelX, labelW, controlX, controlW, "Label fade range", "Fade labels when close (blocks). Set where fade starts and ends.", labelFade);

		stylistLeftScrollContentBottom = Math.max(stylistLeftScrollContentBottom, y);
		stylistLeftScrollContentBottom = Math.max(stylistLeftScrollContentBottom, stylistHsvSquareBaseY + stylistHsvSquareSize + 10);
		updateStylistLeftScrollPositions();
	}

	private int addStylistSectionHeader(int y, String text, int x, int w) {
		if (text == null) text = "";
		stylistRowTexts.add(new RowText(y, text, null, x, Math.max(0, w), ACCENT, TEXT_SUBTLE));
		return y + 16;
	}

	private void updateStylistColorLabelsDependentUi() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) return;

		boolean enabled = cfg.colorLabels;
		if (!enabled) {
			stylistHsvDragSv = false;
			stylistHsvDragHue = false;
		}
		updateStylistLeftScrollPositions();
	}

	private int addStylistSettingRow(int y, int rowH, int rowGap, int labelX, int labelW, int controlX, int controlW, String label, String description, AbstractWidget control) {
		if (control != null) {
			control.setX(controlX);
			control.setY(y);
			control.setWidth(controlW);
			control.setHeight(rowH);
			addRenderableWidget(control);
			registerStylistLeftScrollWidget(control);
		}
		int extra = addStylistRowText(y, label, description, labelX, labelW, rowH);
		return y + rowH + rowGap + extra;
	}

	private int addStylistToggleRow(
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
		int toggleX = controlX;
		GlassyToggle toggle = new GlassyToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);
		registerStylistLeftScrollWidget(toggle);
		int extra = addStylistRowText(y, label, description, labelX, labelW, rowH);
		return y + rowH + rowGap + extra;
	}

	private void registerStylistLeftScrollWidget(AbstractWidget widget) {
		if (widget == null) return;
		stylistLeftScrollWidgets.add(widget);
		stylistLeftScrollBaseYByWidget.put(widget, widget.getY());
		stylistLeftScrollDesiredVisible.put(widget, widget.visible);
		stylistLeftScrollDesiredActive.put(widget, widget.active);
		stylistLeftScrollContentBottom = Math.max(stylistLeftScrollContentBottom, widget.getY() + widget.getHeight());
	}

	private void updateStylistLeftScrollPositions() {
		int viewportH = stylistLeftScrollBottom - stylistLeftScrollTop;
		int contentH = Math.max(0, stylistLeftScrollContentBottom - stylistLeftScrollTop);
		double maxScroll = Math.max(0.0, contentH - viewportH);
		stylistLeftScroll = Mth.clamp(stylistLeftScroll, 0.0, maxScroll);

		for (AbstractWidget widget : stylistLeftScrollWidgets) {
			Integer baseY = stylistLeftScrollBaseYByWidget.get(widget);
			if (baseY == null) continue;
			int yy = (int) Math.round(baseY - stylistLeftScroll);
			widget.setY(yy);
			boolean inViewport = yy + widget.getHeight() >= stylistLeftScrollTop && yy <= stylistLeftScrollBottom;
			boolean desiredVisible = stylistLeftScrollDesiredVisible.getOrDefault(widget, widget.visible);
			boolean desiredActive = stylistLeftScrollDesiredActive.getOrDefault(widget, widget.active);
			widget.visible = desiredVisible && inViewport;
			widget.active = desiredActive && inViewport;
		}

		stylistHsvSquareY = (int) Math.round(stylistHsvSquareBaseY - stylistLeftScroll);
		stylistHsvHueY = (int) Math.round(stylistHsvHueBaseY - stylistLeftScroll);
	}

	private boolean isMouseOverStylistLeftPanel(double mouseX, double mouseY) {
		int x0 = stylistLeftX - 6;
		int y0 = stylistLeftY - 6;
		int x1 = stylistLeftX + stylistLeftW + 6;
		int y1 = stylistLeftY + stylistLeftH;
		return mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1;
	}

	private void renderWaypointLabelStylistPanels(GuiGraphics g, int mouseX, int mouseY) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) return;

		int leftX0 = stylistLeftX - 6;
		int leftY0 = stylistLeftY - 6;
		int leftX1 = stylistLeftX + stylistLeftW + 6;
		int leftY1 = stylistLeftY + stylistLeftH;
		g.fill(leftX0, leftY0, leftX1, leftY1, 0x20000000);
		g.renderOutline(leftX0, leftY0, leftX1 - leftX0, leftY1 - leftY0, GlassyTheme.PANEL_BORDER);
		g.fill(leftX0, leftY0, leftX1, leftY0 + 18, GlassyTheme.PANEL_HEADER_BG);
		g.drawString(this.font, Component.literal("Defaults"), stylistLeftX + 6, stylistLeftY + 4, TEXT_MUTED, false);

		int rightX0 = stylistRightX - 6;
		int rightY0 = stylistRightY - 6;
		int rightX1 = stylistRightX + stylistRightW + 6;
		int rightY1 = stylistRightY + stylistRightH;
		g.fill(rightX0, rightY0, rightX1, rightY1, 0x20000000);
		g.renderOutline(rightX0, rightY0, rightX1 - rightX0, rightY1 - rightY0, GlassyTheme.PANEL_BORDER);
		g.fill(rightX0, rightY0, rightX1, rightY0 + 18, GlassyTheme.PANEL_HEADER_BG);
		g.drawString(this.font, Component.literal("Live Preview"), stylistRightX + 6, stylistRightY + 4, TEXT_MUTED, false);

		renderStylistPreview(g, cfg);
		renderStylistHsvPicker(g, cfg, mouseX, mouseY);
	}

	private void renderStylistPreview(GuiGraphics g, WwConfig cfg) {
		if (cfg == null || stylistRightW <= 40 || stylistRightH <= 40) {
			return;
		}

		int cx = stylistRightX + stylistRightW / 2;
		int startY = stylistRightY + 40;
		int rowGap = 12;
		int rowH = 30;

		int previewRgb = ColorUtil.hsvToRgb(stylistPreviewHueDeg, stylistPreviewS, stylistPreviewV) & 0xFFFFFF;
		stylistPreviewWaypoint.setColor(previewRgb);

		Waypoint.LabelType labelType = (cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE) ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
		stylistPreviewWaypoint.setLabelType(labelType);
		stylistPreviewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		if (labelType == Waypoint.LabelType.INITIAL) {
			// Use a lowercase sample so the "Always capitalize" option is visible in the preview.
			stylistPreviewWaypoint.setName("w");
		} else if (labelType == Waypoint.LabelType.ICON) {
			String fallback = (cfg.labelIconFallbackId == null || cfg.labelIconFallbackId.isBlank()) ? "minecraft:grass_block" : cfg.labelIconFallbackId;
			stylistPreviewWaypoint.setIconId(fallback);
		} else if (labelType == Waypoint.LabelType.TEXT) {
			String sample = (cfg.labelTextDefaultName != null && !cfg.labelTextDefaultName.isBlank()) ? cfg.labelTextDefaultName : "Sample Waypoint";
			stylistPreviewWaypoint.setName(sample);
		}

		g.drawCenteredString(this.font, Component.literal("Preview (in-game HUD renderer)"), cx, stylistRightY + 22, TEXT_SUBTLE);

		int y = startY;
		for (int i = 0; i < STYLIST_PREVIEW_DISTANCES.length; i++) {
			int dist = STYLIST_PREVIEW_DISTANCES[i];
			int labelY = y + rowH / 2;
			g.drawString(this.font, Component.literal(formatDistanceForUi(dist)), stylistRightX, labelY - this.font.lineHeight / 2, TEXT_SUBTLE, false);
			WaypointOverlayLabelRenderer.renderPreview(g, cfg, stylistPreviewWaypoint, cx, labelY, dist, cfg.iconScale, cfg.showDistance);
			y += rowH + rowGap;
			if (i == 0) {
				y += 18;
			}
			if (y > stylistRightY + stylistRightH - 10) {
				break;
			}
		}
	}

	private void renderStylistHsvPicker(GuiGraphics g, WwConfig cfg, int mouseX, int mouseY) {
		if (stylistHsvSquareSize <= 0) {
			return;
		}
		int x = stylistHsvSquareX;
		int y = stylistHsvSquareY;
		int size = stylistHsvSquareSize;
		int hueX = stylistHsvHueX;
		int hueY = stylistHsvHueY;
		int hueW = Math.max(10, stylistHsvHueW);

		boolean enabled = cfg != null && cfg.colorLabels;
		g.drawString(this.font, Component.literal("Preview color"), stylistLeftX + 6, y - 14, enabled ? TEXT_SUBTLE : TEXT_MUTED, false);

		int hueRgb = ColorUtil.hsvToRgb(stylistPreviewHueDeg, 1.0f, 1.0f) & 0xFFFFFF;
		g.fill(x, y, x + size, y + size, 0xFF000000 | hueRgb);

		int strips = Math.min(64, size);
		int stripW = Math.max(1, size / strips);
		for (int i = 0; i < strips; i++) {
			int x0 = x + i * stripW;
			int x1 = (i == strips - 1) ? (x + size) : Math.min(x + size, x0 + stripW);
			float t = strips <= 1 ? 1.0f : (float) i / (float) (strips - 1);
			int a = Mth.clamp(Math.round(255.0f * (1.0f - t)), 0, 255);
			g.fill(x0, y, x1, y + size, (a << 24) | 0xFFFFFF);
		}
		g.fillGradient(x, y, x + size, y + size, 0x00000000, 0xFF000000);
		g.renderOutline(x, y, size, size, 0x80FFFFFF);

		int[] hueStops = new int[] { 0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000 };
		int segH = Math.max(1, size / 6);
		for (int i = 0; i < 6; i++) {
			int y0 = hueY + i * segH;
			int y1 = (i == 5) ? (hueY + size) : Math.min(hueY + size, y0 + segH);
			g.fillGradient(hueX, y0, hueX + hueW, y1, hueStops[i], hueStops[i + 1]);
		}
		g.renderOutline(hueX, hueY, hueW, size, 0x80FFFFFF);

		int selX = x + Math.round(Mth.clamp(stylistPreviewS, 0.0f, 1.0f) * (size - 1));
		int selY = y + Math.round(Mth.clamp(1.0f - stylistPreviewV, 0.0f, 1.0f) * (size - 1));
		g.fill(selX - 3, selY - 3, selX + 4, selY + 4, 0xFFFFFFFF);
		g.fill(selX - 2, selY - 2, selX + 3, selY + 3, 0xFF000000);

		int hueSelY = hueY + Math.round(Mth.clamp(stylistPreviewHueDeg / 360.0f, 0.0f, 1.0f) * (size - 1));
		g.fill(hueX - 2, hueSelY - 2, hueX + hueW + 2, hueSelY + 3, 0xFFFFFFFF);
		g.fill(hueX - 1, hueSelY - 1, hueX + hueW + 1, hueSelY + 2, 0xFF000000);

		boolean hoverSv = mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
		boolean hoverHue = mouseX >= hueX && mouseX < hueX + hueW && mouseY >= hueY && mouseY < hueY + size;
		if (!enabled) {
			int shade = 0xA0000000;
			g.fill(x, y, x + size, y + size, shade);
			g.fill(hueX, hueY, hueX + hueW, hueY + size, shade);
		}
		if (hoverSv || hoverHue) {
			floatingTooltip = List.of(Component.literal(
				enabled ? (hoverHue ? "Drag to change Hue" : "Drag to change Saturation/Value") : "Enable Color labels to edit preview color"
			));
		}
	}

	private boolean stylistHitSv(double mouseX, double mouseY) {
		int x = stylistHsvSquareX;
		int y = stylistHsvSquareY;
		int s = stylistHsvSquareSize;
		return mouseX >= x && mouseX < x + s && mouseY >= y && mouseY < y + s;
	}

	private boolean stylistHitHue(double mouseX, double mouseY) {
		int x = stylistHsvHueX;
		int y = stylistHsvHueY;
		int s = stylistHsvSquareSize;
		int w = Math.max(10, stylistHsvHueW);
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + s;
	}

	private void stylistUpdateSv(double mouseX, double mouseY) {
		int x = stylistHsvSquareX;
		int y = stylistHsvSquareY;
		int s = stylistHsvSquareSize;
		double u = (mouseX - x) / Math.max(1.0, s - 1.0);
		double v = (mouseY - y) / Math.max(1.0, s - 1.0);
		stylistPreviewS = (float) Mth.clamp(u, 0.0, 1.0);
		stylistPreviewV = (float) Mth.clamp(1.0 - v, 0.0, 1.0);
		stylistOnPreviewColorChanged();
	}

	private void stylistUpdateHue(double mouseY) {
		int y = stylistHsvHueY;
		int s = stylistHsvSquareSize;
		double t = (mouseY - y) / Math.max(1.0, s - 1.0);
		stylistPreviewHueDeg = (float) (Mth.clamp(t, 0.0, 1.0) * 360.0);
		stylistOnPreviewColorChanged();
	}

	private void saveAfterStylistChange() {
		wWaypointsClient.saveConfig();
		WaypointOverlayLabelRenderer.clearSpriteCache();
	}

	private void restoreStylistPreviewColorFromConfig(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		int rgb = cfg.labelStylistPreviewColorRgb;
		if (rgb < 0) {
			return;
		}
		float[] hsv = ColorUtil.rgbToHsv(rgb & 0xFFFFFF);
		if (hsv == null || hsv.length < 3) {
			return;
		}
		stylistPreviewHueDeg = hsv[0];
		stylistPreviewS = hsv[1];
		stylistPreviewV = hsv[2];
	}

	private void stylistOnPreviewColorChanged() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		int rgb = ColorUtil.hsvToRgb(stylistPreviewHueDeg, stylistPreviewS, stylistPreviewV) & 0xFFFFFF;
		if (cfg.labelStylistPreviewColorRgb == rgb) {
			return;
		}
		cfg.labelStylistPreviewColorRgb = rgb;
		stylistPreviewColorDirty = true;
		stylistLastPreviewColorChangeAtMs = System.currentTimeMillis();
	}

	private void stylistMaybeSavePreviewColor(boolean force) {
		if (!stylistPreviewColorDirty) {
			return;
		}
		long now = System.currentTimeMillis();
		if (!force && now - stylistLastPreviewColorChangeAtMs < 250L) {
			return;
		}
		stylistPreviewColorDirty = false;
		wWaypointsClient.saveConfig();
	}

	private void resetStylistDefaults(WwConfig cfg) {
		WwConfig defaults = new WwConfig();
		cfg.defaultLabelType = defaults.defaultLabelType;
		cfg.initialAlwaysCapitalize = defaults.initialAlwaysCapitalize;
		cfg.initialSquareBackground = defaults.initialSquareBackground;
		cfg.labelIconFallbackId = defaults.labelIconFallbackId;
		cfg.labelTextDefaultName = defaults.labelTextDefaultName;
		cfg.showDistance = defaults.showDistance;
		cfg.labelOpacityPercent = defaults.labelOpacityPercent;
		cfg.labelBgPad = defaults.labelBgPad;
		cfg.labelContentScale = defaults.labelContentScale;
		cfg.distanceContentScale = defaults.distanceContentScale;
		cfg.iconScale = defaults.iconScale;
		cfg.colorLabels = defaults.colorLabels;
		cfg.labelTextShadow = defaults.labelTextShadow;
		cfg.labelTextShadowOpacityPercent = defaults.labelTextShadowOpacityPercent;
		cfg.labelTextShadowDarkenMul = defaults.labelTextShadowDarkenMul;
		cfg.waypointScaleExponent = defaults.waypointScaleExponent;
		cfg.labelStylistPreviewColorRgb = defaults.labelStylistPreviewColorRgb;
		restoreStylistPreviewColorFromConfig(cfg);
		saveAfterStylistChange();
	}

	private static String formatDistanceForUi(int blocks) {
		int m = Math.max(0, blocks);
		if (m < 1000) return m + "m";
		if (m < 10_000) {
			int tenths = (m + 50) / 100;
			int whole = tenths / 10;
			int frac = tenths % 10;
			if (whole >= 10) return "10K";
			return whole + "." + frac + "K";
		}
		if (m < 1_000_000) return ((m + 500) / 1000) + "K";
		int tenths = (m + 50_000) / 100_000;
		int whole = tenths / 10;
		int frac = tenths % 10;
		if (whole >= 10) return whole + "M";
		return whole + "." + frac + "M";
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
			if (page == Page.WAYPOINTS_LABEL_STYLIST && stylistLeftScrollBaseYByWidget.containsKey(w)) {
				continue;
			}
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
		int innerW = Math.max(1, panelWidth - 28);
		return Math.min(260, Math.max(160, (int) Math.round(innerW * 0.34)));
	}

	private int addSettingRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
		int pad = 14;
		int innerX = panelLeft + pad;
		int innerW = Math.max(1, panelWidth - pad * 2);
		int controlW = controlWidthForRows();
		int gap = 12;
		int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
		int controlX = innerX + labelW + gap;
		if (controlX + controlW > panelRight - pad) {
			controlX = panelRight - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		int labelX = innerX;

		if (control != null) {
			control.setX(controlX);
			control.setY(y);
			control.setWidth(controlW);
			control.setHeight(rowH);
			addRenderableWidget(control);
		}
		int extra = addRowText(y, label, description, labelX, labelW, rowH);
		return y + rowH + rowGap + extra;
	}

	private int addToggleRow(int y, int rowH, int rowGap, String label, String description, java.util.function.BooleanSupplier getter, java.util.function.Consumer<Boolean> setter, boolean enabled) {
		int pad = 14;
		int innerX = panelLeft + pad;
		int innerW = Math.max(1, panelWidth - pad * 2);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int controlW = Math.max(toggleW, controlWidthForRows());
		int gap = 12;
		int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
		int controlX = innerX + labelW + gap;
		if (controlX + controlW > panelRight - pad) {
			controlX = panelRight - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		int toggleX = controlX;
		int labelX = innerX;

		GlassyToggle toggle = new GlassyToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);
		int extra = addRowText(y, label, description, labelX, labelW, rowH);
		return y + rowH + rowGap + extra;
	}

	private int addToggleRowWithButton(
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		java.util.function.BooleanSupplier getter,
		java.util.function.Consumer<Boolean> setter,
		boolean enabled,
		String buttonLabel,
		Runnable buttonAction
	) {
		int pad = 14;
		int innerX = panelLeft + pad;
		int innerW = Math.max(1, panelWidth - pad * 2);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int preferredButtonW = 74;
		int controlW = Math.max(controlWidthForRows(), toggleW + 8 + preferredButtonW);
		int gap = 12;
		int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
		int controlX = innerX + labelW + gap;
		if (controlX + controlW > panelRight - pad) {
			controlX = panelRight - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		int toggleX = controlX;
		int buttonX = toggleX + toggleW + 8;
		int buttonW = Math.max(54, Math.min(96, (controlX + controlW) - buttonX));
		int labelX = innerX;

		GlassyToggle toggle = new GlassyToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);

		GlassyButton btn = new GlassyButton(buttonX, y, buttonW, rowH, Component.literal(buttonLabel != null ? buttonLabel : "Edit"), buttonAction != null ? buttonAction : () -> {
		});
		btn.active = enabled && getter.getAsBoolean();
		addRenderableWidget(btn);

		int extra = addRowText(y, label, description, labelX, labelW, rowH);
		return y + rowH + rowGap + extra;
	}

	private int addToggleRowColored(
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		java.util.function.BooleanSupplier getter,
		java.util.function.Consumer<Boolean> setter,
		boolean enabled,
		int labelColor,
		int descColor
	) {
		int pad = 14;
		int innerX = panelLeft + pad;
		int innerW = Math.max(1, panelWidth - pad * 2);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int controlW = Math.max(toggleW, controlWidthForRows());
		int gap = 12;
		int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
		int controlX = innerX + labelW + gap;
		if (controlX + controlW > panelRight - pad) {
			controlX = panelRight - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		int toggleX = controlX;
		int labelX = innerX;

		GlassyToggle toggle = new GlassyToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		addRenderableWidget(toggle);
		int extra = addRowText(y, label, description, labelX, labelW, labelColor, descColor, rowH);
		return y + rowH + rowGap + extra;
	}

	private int addRowText(int y, String label, String description, int x, int w, int rowH) {
		return addRowText(y, label, description, x, w, GlassyTheme.TEXT, GlassyTheme.TEXT_SUBTLE, rowH);
	}

	private int addRowText(int y, String label, String description, int x, int w, int labelColor, int descColor, int rowH) {
		if (label == null) label = "";
		if (description != null && description.isBlank()) description = null;
		rowTexts.add(new RowText(y, label, description, x, Math.max(0, w), labelColor, descColor));
		return computeRowTextExtraHeight(description, Math.max(0, w), rowH);
	}

	private void addRowText(int y, String label, String description, int x, int w) {
		addRowText(y, label, description, x, w, 20);
	}

	private void addRowText(int y, String label, String description, int x, int w, int labelColor, int descColor) {
		addRowText(y, label, description, x, w, labelColor, descColor, 20);
	}

	private int addStylistRowText(int y, String label, String description, int x, int w, int rowH) {
		if (label == null) label = "";
		if (description != null && description.isBlank()) description = null;
		stylistRowTexts.add(new RowText(y, label, description, x, Math.max(0, w), GlassyTheme.TEXT, GlassyTheme.TEXT_SUBTLE));
		return computeRowTextExtraHeight(description, Math.max(0, w), rowH);
	}

	private void addStylistRowText(int y, String label, String description, int x, int w) {
		addStylistRowText(y, label, description, x, w, 20);
	}

	private int computeRowTextExtraHeight(String description, int w, int rowH) {
		if (description == null || description.isBlank() || this.font == null) {
			return 0;
		}
		int base = Math.max(1, rowH);
		int width = Math.max(1, w);
		List<FormattedCharSequence> lines = this.font.split(Component.literal(description), width);
		int n = Math.max(1, lines.size());
		int lineH = this.font.lineHeight;
		int lineGap = 1;
		int padTop = 2;
		int descStartOff = padTop + lineH + 1;
		int needed = descStartOff + n * lineH + Math.max(0, n - 1) * lineGap + 2;
		return Math.max(0, needed - base);
	}

	private void renderRowTextsWrapped(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null) {
			return;
		}
		final String ellipsis = "...";
		final int lineH = this.font.lineHeight;
		final int lineGap = 1;
		final int padTop = 2;
		final int descStartOff = padTop + lineH + 1;

		for (RowText row : rowTexts) {
			int yy = row.y - contentScroll;
			int h = 14;
			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, row.w));
				int n = Math.max(1, lines.size());
				h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) * lineGap + 2);
			}
			if (yy + h < contentTop || yy > contentBottom) {
				continue;
			}

			int x = row.x;
			int w = row.w;

			String label = row.label != null ? row.label : "";
			if (w > 0 && this.font.width(label) > w && w > this.font.width(ellipsis)) {
				label = this.font.plainSubstrByWidth(label, w - this.font.width(ellipsis)) + ellipsis;
			}
			guiGraphics.drawString(this.font, Component.literal(label), x, yy + padTop, row.labelColor, false);

			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, w));
				int ty = yy + descStartOff;
				int dy = lineH + lineGap;
				for (int i = 0; i < lines.size(); i++) {
					guiGraphics.drawString(this.font, lines.get(i), x, ty + i * dy, row.descColor, false);
				}
			}
		}
	}

	private void renderStylistRowTextsWrapped(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null || stylistRowTexts.isEmpty()) {
			return;
		}
		final String ellipsis = "...";
		final int lineH = this.font.lineHeight;
		final int lineGap = 1;
		final int padTop = 2;
		final int descStartOff = padTop + lineH + 1;

		for (RowText row : stylistRowTexts) {
			int yy = (int) Math.round(row.y - stylistLeftScroll);
			int h = 14;
			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, row.w));
				int n = Math.max(1, lines.size());
				h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) * lineGap + 2);
			}
			if (yy + h < stylistLeftScrollTop || yy > stylistLeftScrollBottom) {
				continue;
			}

			int x = row.x;
			int w = row.w;

			String label = row.label != null ? row.label : "";
			if (w > 0 && this.font.width(label) > w && w > this.font.width(ellipsis)) {
				label = this.font.plainSubstrByWidth(label, w - this.font.width(ellipsis)) + ellipsis;
			}
			guiGraphics.drawString(this.font, Component.literal(label), x, yy + padTop, row.labelColor, false);

			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, w));
				int ty = yy + descStartOff;
				int dy = lineH + lineGap;
				for (int i = 0; i < lines.size(); i++) {
					guiGraphics.drawString(this.font, lines.get(i), x, ty + i * dy, row.descColor, false);
				}
			}
		}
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
			guiGraphics.drawString(this.font, Component.literal(label), x, yy + 2, row.labelColor, false);

			if (row.description != null && !row.description.isBlank()) {
				String desc = row.description;
				if (w > 0 && this.font.width(desc) > w && w > this.font.width("…")) {
					desc = this.font.plainSubstrByWidth(desc, w - this.font.width("…")) + "…";
				}
				guiGraphics.drawString(this.font, Component.literal(desc), x, yy + 12, row.descColor, false);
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

	private void exportConfigToFile() {
		if (this.minecraft == null) {
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		String json = com.wwaypoints.client.WwConfigStorage.toJson(cfg);
		showStatus(Component.literal("Opening save dialog..."), ChatFormatting.GRAY);

		Minecraft mc = this.minecraft;
		new Thread(() -> {
			syncLastNativeDialogDirFromConfig();
			Path chosen = openSettingsFileDialog("Export wWaypoints settings", FileDialog.SAVE, suggestedSettingsFileName());
			mc.execute(() -> {
				if (chosen == null) {
					showStatus(Component.literal("Save canceled."), ChatFormatting.GRAY);
					return;
				}
				Path out = ensureExtension(chosen, ".wsettings");
				persistLastImportExportDir(out);
				try {
					Path parent = out.toAbsolutePath().getParent();
					if (parent != null) {
						Files.createDirectories(parent);
					}
					Files.writeString(out, json != null ? json : "");
					showStatus(Component.literal("Saved: " + out.getFileName()), ChatFormatting.GREEN);
				} catch (Exception e) {
					showStatus(Component.literal("Save failed."), ChatFormatting.RED);
				}
			});
		}, "wwaypoints-settings-export-dialog").start();
	}

	private void importConfigFromFile() {
		if (this.minecraft == null) {
			return;
		}
		showStatus(Component.literal("Opening open dialog..."), ChatFormatting.GRAY);
		Minecraft mc = this.minecraft;
		new Thread(() -> {
			syncLastNativeDialogDirFromConfig();
			Path chosen = openSettingsFileDialog("Import wWaypoints settings", FileDialog.LOAD, null);
			if (chosen == null) {
				mc.execute(() -> showStatus(Component.literal("Open canceled."), ChatFormatting.GRAY));
				return;
			}
			String text;
			try {
				text = Files.readString(chosen);
			} catch (Exception e) {
				mc.execute(() -> showStatus(Component.literal("Failed to read file."), ChatFormatting.RED));
				return;
			}
			WwConfig importedTemp;
			try {
				importedTemp = com.wwaypoints.client.WwConfigStorage.fromJson(text);
			} catch (Exception e) {
				importedTemp = null;
			}
			final WwConfig imported = importedTemp;
			mc.execute(() -> {
				persistLastImportExportDir(chosen);
				if (imported == null) {
					showStatus(Component.literal("Invalid .wsettings file."), ChatFormatting.RED);
					return;
				}
				wWaypointsClient.applyConfig(imported);
				showStatus(Component.literal("Imported settings."), ChatFormatting.GREEN);
				init();
			});
		}, "wwaypoints-settings-import-dialog").start();
	}

	private static String suggestedSettingsFileName() {
		String base = "wwaypoints";
		try {
			Minecraft mc = Minecraft.getInstance();
			String user = null;
			try {
				if (mc != null && mc.getUser() != null) {
					user = mc.getUser().getName();
				}
			} catch (Throwable ignored) {
			}
			if (user != null && !user.isBlank()) {
				String safe = user.replaceAll("[^a-zA-Z0-9_.-]", "_");
				if (!safe.isBlank()) {
					base = safe;
				}
			}
		} catch (Exception ignored) {
		}
		return base + ".wsettings";
	}

	private static Path ensureExtension(Path path, String ext) {
		if (path == null) {
			return null;
		}
		if (ext == null || ext.isBlank()) {
			return path;
		}
		String name = path.getFileName() != null ? path.getFileName().toString() : "";
		String lower = name.toLowerCase(Locale.ROOT);
		String want = ext.toLowerCase(Locale.ROOT);
		if (lower.endsWith(want)) {
			return path;
		}
		return path.resolveSibling(name + ext);
	}

	private static Path openSettingsFileDialog(String title, int mode, String defaultFile) {
		FileDialogPick tiny = openTinySettingsFileDialog(title, mode, defaultFile);
		if (tiny.isPicked()) return tiny.path();
		if (tiny.isCanceled()) return null;

		FileDialogPick awt = openAwtSettingsFileDialog(title, mode, defaultFile);
		if (awt.isPicked()) return awt.path();
		if (awt.isCanceled()) return null;

		return openSwingSettingsFileDialog(title, mode, defaultFile);
	}

	private enum FileDialogPickKind {
		PICKED,
		CANCELED,
		FAILED
	}

	private record FileDialogPick(FileDialogPickKind kind, Path path) {
		private static FileDialogPick picked(Path path) {
			return new FileDialogPick(FileDialogPickKind.PICKED, path);
		}

		private static FileDialogPick canceled() {
			return new FileDialogPick(FileDialogPickKind.CANCELED, null);
		}

		private static FileDialogPick failed() {
			return new FileDialogPick(FileDialogPickKind.FAILED, null);
		}

		private boolean isPicked() {
			return kind == FileDialogPickKind.PICKED && path != null;
		}

		private boolean isCanceled() {
			return kind == FileDialogPickKind.CANCELED;
		}
	}

	private static FileDialogPick openTinySettingsFileDialog(String title, int mode, String defaultFile) {
		try {
			String initialDir = null;
			Path initial = lastNativeDialogDir;
			if (initial == null) {
				try {
					initial = com.wwaypoints.client.WwPaths.baseDir();
				} catch (Exception ignored) {
				}
			}
			if (initial != null) {
				initialDir = initial.toAbsolutePath().toString();
			}

			String[] patterns = new String[] {"*.wsettings"};
			String filterDesc = "wWaypoints settings (*.wsettings)";
			String chosen;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);
				for (String p : patterns) {
					if (p == null || p.isBlank()) continue;
					filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(p)));
				}
				filterPatterns.flip();

				if (mode == FileDialog.SAVE) {
					String suggested = defaultFile != null && !defaultFile.isBlank() ? defaultFile : "wwaypoints-settings.wsettings";
					if (!suggested.toLowerCase(Locale.ROOT).endsWith(".wsettings")) {
						suggested = suggested + ".wsettings";
					}
					String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
					chosen = TinyFileDialogs.tinyfd_saveFileDialog(title, defaultPath, filterPatterns, filterDesc);
				} else {
					String defaultPath = initialDir;
					chosen = TinyFileDialogs.tinyfd_openFileDialog(title, defaultPath, filterPatterns, filterDesc, false);
				}
			}
			if (chosen == null || chosen.isBlank()) return FileDialogPick.canceled();
			Path picked = Path.of(chosen);
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) {
				lastNativeDialogDir = parent;
			}
			return FileDialogPick.picked(picked);
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
	}

	private static FileDialogPick openAwtSettingsFileDialog(String title, int mode, String defaultFile) {
		AtomicReference<Path> chosen = new AtomicReference<>(null);
		AtomicBoolean canceled = new AtomicBoolean(false);
		try {
			if (java.awt.GraphicsEnvironment.isHeadless()) {
				return FileDialogPick.failed();
			}
			EventQueue.invokeAndWait(() -> {
				Frame owner = new Frame();
				owner.setUndecorated(true);
				owner.setAlwaysOnTop(true);
				try {
					owner.setVisible(true);
					owner.toFront();
					owner.requestFocus();
				} catch (Exception ignored) {
				}
				FileDialog dialog = new FileDialog(owner, title, mode);
				try {
					dialog.setAlwaysOnTop(true);
					dialog.setModal(true);
					Path initialDir = lastNativeDialogDir;
					if (initialDir != null) {
						dialog.setDirectory(initialDir.toAbsolutePath().toString());
					}
					if (defaultFile != null && !defaultFile.isBlank()) {
						dialog.setFile(defaultFile);
					}
					dialog.setFilenameFilter((dir, name) -> {
						if (mode == FileDialog.SAVE) {
							return true;
						}
						if (name == null) return false;
						return name.toLowerCase(Locale.ROOT).endsWith(".wsettings");
					});
					try {
						dialog.setLocationRelativeTo(owner);
					} catch (Exception ignored) {
					}
					dialog.setVisible(true);
					String file = dialog.getFile();
					String dir = dialog.getDirectory();
					if (file == null || dir == null) {
						canceled.set(true);
						return;
					}
					Path picked = Path.of(dir).resolve(file);
					chosen.set(picked);
					Path parent = picked.toAbsolutePath().getParent();
					if (parent != null) {
						lastNativeDialogDir = parent;
					}
				} finally {
					dialog.dispose();
					try {
						owner.dispose();
					} catch (Exception ignored) {
					}
				}
			});
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
		Path picked = chosen.get();
		if (picked != null) return FileDialogPick.picked(picked);
		if (canceled.get()) return FileDialogPick.canceled();
		return FileDialogPick.failed();
	}

	private static Path openSwingSettingsFileDialog(String title, int mode, String defaultFile) {
		try {
			if (java.awt.GraphicsEnvironment.isHeadless()) {
				return null;
			}
			JFileChooser chooser = new JFileChooser();
			Path initialDir = lastNativeDialogDir;
			if (initialDir != null) {
				chooser.setCurrentDirectory(initialDir.toFile());
			}
			chooser.setDialogTitle(title);
			chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints settings (*.wsettings)", "wsettings"));
			if (mode == FileDialog.SAVE && defaultFile != null && !defaultFile.isBlank()) {
				chooser.setSelectedFile(Path.of(defaultFile).toFile());
			}
			int result = mode == FileDialog.SAVE ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
			if (result != JFileChooser.APPROVE_OPTION) {
				return null;
			}
			Path picked = chooser.getSelectedFile() != null ? chooser.getSelectedFile().toPath() : null;
			if (picked == null) {
				return null;
			}
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) {
				lastNativeDialogDir = parent;
			}
			return picked;
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static void syncLastNativeDialogDirFromConfig() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || cfg.importExportLastFolder == null || cfg.importExportLastFolder.isBlank()) {
			return;
		}
		try {
			Path dir = Path.of(cfg.importExportLastFolder);
			lastNativeDialogDir = dir;
		} catch (Exception ignored) {
		}
	}

	private static void persistLastImportExportDir(Path pickedFile) {
		if (pickedFile == null) {
			return;
		}
		Path dir = pickedFile.toAbsolutePath().getParent();
		if (dir == null) {
			return;
		}
		lastNativeDialogDir = dir;
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		cfg.importExportLastFolder = dir.toString();
		wWaypointsClient.saveConfig();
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
		if (floatingTooltip != null && !floatingTooltip.isEmpty()) {
			guiGraphics.setComponentTooltipForNextFrame(this.font, floatingTooltip, tooltipMouseX, tooltipMouseY);
			return;
		}
		for (Map.Entry<AbstractWidget, List<Component>> entry : tooltips.entrySet()) {
			AbstractWidget widget = entry.getKey();
			if (widget == null || !widget.visible || !widget.isMouseOver(hoverMouseX, hoverMouseY)) {
				continue;
			}
			List<Component> lines = entry.getValue();
			if (lines != null && isSliderWidget(widget)) {
				lines = withSliderHint(lines);
			}
			guiGraphics.setComponentTooltipForNextFrame(this.font, lines, tooltipMouseX, tooltipMouseY);
			return;
		}
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget widget) || !widget.visible) {
				continue;
			}
			if (!widget.isMouseOver(hoverMouseX, hoverMouseY)) {
				continue;
			}
			if (isSliderWidget(widget)) {
				guiGraphics.setTooltipForNextFrame(SLIDER_RIGHT_CLICK_HINT, tooltipMouseX, tooltipMouseY);
				return;
			}
		}
	}

	private static boolean isSliderWidget(AbstractWidget widget) {
		return widget instanceof AbstractSliderButton || widget instanceof GlassyRangeSlider;
	}

	private static List<Component> withSliderHint(List<Component> existing) {
		if (existing == null || existing.isEmpty()) {
			return List.of(SLIDER_RIGHT_CLICK_HINT);
		}
		for (Component c : existing) {
			if (c == null) continue;
			if (SLIDER_RIGHT_CLICK_HINT.getString().equals(c.getString())) {
				return existing;
			}
		}
		ArrayList<Component> out = new ArrayList<>(existing.size() + 1);
		out.addAll(existing);
		out.add(SLIDER_RIGHT_CLICK_HINT);
		return out;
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
		private double animValue;

		private DefaultPercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.label = label;
			int v = getter != null ? getter.getAsInt() : -1;
			this.value = v < 0 ? 0.5 : Mth.clamp(v / 100.0, 0.0, 1.0);
			this.animValue = this.value;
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
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			// No default snap here; this slider represents "Default" as a special state.
			return super.mouseDragged(event, dragX, dragY);
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, Double.NaN, this.getMessage(), this.active, this.isHovered);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				int got = getter != null ? getter.getAsInt() : -1;
				String initial = got < 0 ? "" : Integer.toString(clampPercent(got));
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Percent"),
					initial,
					"",
					true,
					NumericInputScreen.intFilter(),
					s -> {
						if (s == null || s.isBlank()) {
							return null;
						}
						try {
							int v = Integer.parseInt(s);
							if (v < 0 || v > 100) {
								return "Value outside allowed range (0-100).";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					},
					s -> {
						if (s == null || s.isBlank()) {
							if (setter != null) {
								setter.accept(-1);
							}
							this.value = 0.5;
							this.animValue = this.value;
							updateMessage();
							return null;
						}
						try {
							int v = Integer.parseInt(s);
							v = clampPercent(v);
							if (setter != null) {
								setter.accept(v);
							}
							this.value = v / 100.0;
							this.animValue = this.value;
							updateMessage();
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}
	}

	private void renderStylistRowTexts(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null || stylistRowTexts.isEmpty()) {
			return;
		}
		for (RowText row : stylistRowTexts) {
			int yy = (int) Math.round(row.y - stylistLeftScroll);
			if (yy + 14 < stylistLeftScrollTop || yy > stylistLeftScrollBottom) {
				continue;
			}
			int x = row.x;
			int w = row.w;

			String label = row.label != null ? row.label : "";
			if (w > 0 && this.font.width(label) > w && w > this.font.width("ƒ?İ")) {
				label = this.font.plainSubstrByWidth(label, w - this.font.width("ƒ?İ")) + "ƒ?İ";
			}
			guiGraphics.drawString(this.font, Component.literal(label), x, yy + 2, row.labelColor, false);

			if (row.description != null && !row.description.isBlank()) {
				String desc = row.description;
				if (w > 0 && this.font.width(desc) > w && w > this.font.width("ƒ?İ")) {
					desc = this.font.plainSubstrByWidth(desc, w - this.font.width("ƒ?İ")) + "ƒ?İ";
				}
				guiGraphics.drawString(this.font, Component.literal(desc), x, yy + 12, row.descColor, false);
			}
		}
	}

	private static final class PercentSlider extends AbstractSliderButton {
		private final IntConsumer setter;
		private final IntFunction<Component> label;
		private double animValue;
		private final double defaultValue01;

		private PercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label, int defaultPercent) {
			super(x, y, width, height, label.apply(clampPercent(getter.getAsInt())), clampPercent(getter.getAsInt()) / 100.0);
			this.setter = setter;
			this.label = label;
			this.animValue = this.value;
			this.defaultValue01 = clampPercent(defaultPercent) / 100.0;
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
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				int initialPct = clampPercent((int) Math.round(this.value * 100.0));
				int defaultPct = Double.isFinite(defaultValue01) ? clampPercent((int) Math.round(defaultValue01 * 100.0)) : initialPct;
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Percent"),
					Integer.toString(initialPct),
					Integer.toString(defaultPct),
					false,
					NumericInputScreen.intFilter(),
					s -> {
						try {
							int v = Integer.parseInt(s);
							if (v < 0 || v > 100) {
								return "Value outside allowed range (0-100).";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					},
					s -> {
						try {
							int v = Integer.parseInt(s);
							v = clampPercent(v);
							this.value = v / 100.0;
							applyValue();
							updateMessage();
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null && this.active && this.visible && event.button() == 0 && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
		}
	}

	private static final class RangedIntSlider extends AbstractSliderButton {
		private final IntSupplier getter;
		private final IntConsumer setter;
		private final int min;
		private final int max;
		private final int step;
		private final IntFunction<Component> label;
		private double animValue;
		private final double defaultValue01;
		private final int defaultValue;

		private RangedIntSlider(
			int x,
			int y,
			int width,
			int height,
			IntSupplier getter,
			IntConsumer setter,
			int min,
			int max,
			int step,
			IntFunction<Component> label,
			int defaultValue
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step;
			this.label = label;
			this.defaultValue = defaultValue;
			this.defaultValue01 = (clamp(defaultValue, min, max) - min) / Math.max(1.0, (max - min));

			int got = getter != null ? getter.getAsInt() : min;
			int knob = clamp(got, min, max);
			this.value = (knob - min) / Math.max(1.0, (max - min));
			this.animValue = this.value;
			updateMessage();
		}

		void refreshFromConfig() {
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			int got = getter != null ? getter.getAsInt() : min;
			int knob = clamp(got, min, max);
			this.value = (knob - min) / Math.max(1.0, (max - min));
			if (label != null) {
				this.setMessage(label.apply(got));
			} else {
				this.setMessage(Component.literal(Integer.toString(got)));
			}
		}

		@Override
		protected void applyValue() {
			int raw = (int) Math.round(min + (max - min) * this.value);
			int stepped = step <= 1 ? raw : (int) Math.round(raw / (double) step) * step;
			int clamped = clamp(stepped, min, max);
			this.value = (clamped - min) / Math.max(1.0, (max - min));
			if (setter != null) {
				setter.accept(clamped);
			}
			updateMessage();
		}

		private static int clamp(int v, int min, int max) {
			return Math.max(min, Math.min(max, v));
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				int initial = getter != null ? getter.getAsInt() : 0;
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					Integer.toString(Math.max(0, initial)),
					Integer.toString(defaultValue),
					NumericInputScreen.intFilter(),
					s -> {
						try {
							int v = Integer.parseInt(s);
							v = Math.max(0, Math.min(100_000, v));
							if (setter != null) {
								setter.accept(v);
							}
							updateMessage();
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null && this.active && this.visible && event.button() == 0 && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
		}
	}

	private static final class WaypointScaleExponentSlider extends AbstractSliderButton {
		private static final double UI_MIN = 0.01;
		private static final double UI_MAX = 0.60;
		private static final double LN_MIN = Math.log(UI_MIN);
		private static final double LN_RANGE = Math.log(UI_MAX) - LN_MIN;

		private final java.util.function.DoubleSupplier getter;
		private final java.util.function.DoubleConsumer setter;
		private double animValue;
		private final double defaultValue01;
		private final double defaultExponent;

		private WaypointScaleExponentSlider(
			int x,
			int y,
			int width,
			int height,
			java.util.function.DoubleSupplier getter,
			java.util.function.DoubleConsumer setter,
			double defaultExponent
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.defaultExponent = defaultExponent;
			refreshFromConfig();
			this.animValue = this.value;
			this.defaultValue01 = exponentToSlider(defaultExponent);
		}

		void refreshFromConfig() {
			double exp = getter != null ? getter.getAsDouble() : UI_MIN;
			if (exp <= 0.0) {
				exp = UI_MIN;
			}
			this.value = exponentToSlider(exp);
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			double exp = sliderToExponent(this.value);
			this.setMessage(Component.literal(formatExponentForUi(exp)));
		}

		@Override
		protected void applyValue() {
			double exp = sliderToExponent(this.value);
			if (setter != null) {
				setter.accept(exp);
			}
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				double got = getter != null ? getter.getAsDouble() : UI_MIN;
				if (!Double.isFinite(got) || got <= 0.0) {
					got = UI_MIN;
				}
				String initial = formatExponentForUi(got);
				String def = formatExponentForUi(defaultExponent);
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					initial,
					def,
					false,
					NumericInputScreen.floatFilter(),
					s -> {
						try {
							double v = Double.parseDouble(s);
							if (!Double.isFinite(v) || v <= 0.0) {
								return "Enter a positive number.";
							}
							if (v < UI_MIN || v > UI_MAX) {
								return "Value outside allowed range.";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					},
					s -> {
						try {
							double v = Double.parseDouble(s);
							if (!Double.isFinite(v) || v <= 0.0) {
								return "Enter a positive number.";
							}
							double clamped = Mth.clamp(v, UI_MIN, UI_MAX);
							if (setter != null) {
								setter.accept(clamped);
							}
							refreshFromConfig();
							this.animValue = this.value;
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null && this.active && this.visible && event.button() == 0 && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
		}

		private static double sliderToExponent(double p01) {
			double p = Mth.clamp(p01, 0.0, 1.0);
			return Math.exp(LN_MIN + p * LN_RANGE);
		}

		private static double exponentToSlider(double exponent) {
			double exp = Mth.clamp(exponent, UI_MIN, UI_MAX);
			return Mth.clamp((Math.log(exp) - LN_MIN) / LN_RANGE, 0.0, 1.0);
		}

		private static String formatExponentForUi(double exponent) {
			if (!Double.isFinite(exponent)) {
				return "?";
			}
			String raw = String.format(Locale.ROOT, "%.2f", exponent);
			int i = raw.length();
			while (i > 0 && raw.charAt(i - 1) == '0') i--;
			if (i > 0 && raw.charAt(i - 1) == '.') i--;
			return raw.substring(0, Math.max(1, i));
		}
	}

	private static final class RangedFloatSlider extends AbstractSliderButton {
		private final java.util.function.Supplier<Float> getter;
		private final java.util.function.Consumer<Float> setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.Function<Float, Component> label;
		private final boolean allowTypedOutsideRange;
		private double animValue;
		private final double defaultValue01;
		private boolean defaultState;
		private final float defaultValue;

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
			java.util.function.Function<Float, Component> label,
			float defaultValue
		) {
			this(x, y, width, height, getter, setter, min, max, step, label, defaultValue, false);
		}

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
			java.util.function.Function<Float, Component> label,
			float defaultValue,
			boolean allowTypedOutsideRange
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step;
			this.label = label;
			this.allowTypedOutsideRange = allowTypedOutsideRange;
			this.defaultValue = defaultValue;
			this.defaultValue01 = Float.isFinite(defaultValue) ? ((clamp(defaultValue, min, max) - min) / Math.max(0.0001f, (max - min))) : Double.NaN;

			updateMessage();
			this.animValue = this.value;
		}

		@Override
		protected void updateMessage() {
			float got = getter != null ? getter.get() : Float.NaN;
			this.defaultState = !Float.isFinite(got);
			if (defaultState) {
				if (Double.isFinite(defaultValue01)) {
					this.value = defaultValue01;
				}
				this.setMessage(label.apply(Float.NaN));
				return;
			}

			float knob = clamp(got, min, max);
			if (!Float.isFinite(knob)) {
				knob = (min + max) / 2.0f;
			}
			float denom = Math.max(0.0001f, (max - min));
			this.value = (knob - min) / denom;
			this.setMessage(label.apply(got));
		}

		@Override
		protected void applyValue() {
			defaultState = false;
			float raw = (float) (min + (max - min) * this.value);
			float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
			float clamped = clamp(stepped, min, max);
			float denom = Math.max(0.0001f, (max - min));
			this.value = (clamped - min) / denom;
			setter.accept(clamped);
			updateMessage();
		}

		private static float clamp(float v, float min, float max) {
			return Math.max(min, Math.min(max, v));
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderGlassySlider(guiGraphics, mouseX, mouseY, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				float got = getter != null ? getter.get() : Float.NaN;
				String initial = Float.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
				String def = Float.isFinite(defaultValue) ? String.format(Locale.ROOT, "%.3f", defaultValue) : "";
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					initial,
					def,
					false,
					NumericInputScreen.floatFilter(),
					allowTypedOutsideRange ? null : (s -> {
						try {
							float v = Float.parseFloat(s);
							if (!Float.isFinite(v)) {
								return "Invalid number.";
							}
							if (v < min || v > max) {
								return "Value outside allowed range.";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}),
					s -> {
						try {
							float v = Float.parseFloat(s);
							if (!Float.isFinite(v)) {
								return "Invalid number.";
							}
							float next;
							if (allowTypedOutsideRange) {
								next = v;
							} else {
								float raw = v;
								float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
								next = clamp(stepped, min, max);
							}
							if (setter != null) {
								setter.accept(next);
							}
							updateMessage();
							this.animValue = this.value;
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null && this.active && this.visible && event.button() == 0 && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				updateMessage();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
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
		double defaultValue01,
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
		int border;
		if (!active) {
			border = 0x20FFFFFF;
		} else {
			border = hovered ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER;
		}
		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, border);

		int pad = 6;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = y + h - 7;
		int trackBg = active ? 0x30FFFFFF : 0x14FFFFFF;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);

		int knobW = 6;
		int knobH = 7;
		int knobHalf = knobW / 2;
		double clampedValue = Mth.clamp(value, 0.0, 1.0);
		int centerMin = trackX0 + knobHalf;
		int centerMax = trackX1 - knobHalf;
		int centerX = (int) Math.round(Mth.lerp(clampedValue, centerMin, Math.max(centerMin, centerMax)));

		if (Double.isFinite(defaultValue01)) {
			int notchX = (int) Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
			guiGraphics.fill(notchX, trackY - 4, notchX + 1, trackY + trackH + 4, active ? 0x80FFFFFF : 0x40FFFFFF);
		}

		int knobX = centerX - knobHalf;
		int knobY = trackY - 2;
		int fillX = knobX + knobW / 2;
		if (fillX > trackX0) {
			int fill = active ? GlassyTheme.ACCENT_DIM : 0x204C9AFF;
			guiGraphics.fill(trackX0, trackY, Math.min(fillX, trackX1), trackY + trackH, fill);
		}

		int knob;
		if (!active) {
			knob = 0x40FFFFFF;
		} else if (hovered) {
			knob = 0xFF69B0FF;
		} else {
			knob = GlassyTheme.ACCENT;
		}
		guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
		guiGraphics.renderOutline(knobX, knobY, knobW, knobH, active ? 0x80FFFFFF : 0x30FFFFFF);

		if (message != null) {
			int color = active ? GlassyTheme.TEXT : 0xFF6C7A8B;
			var font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, y + 4, color);
		}
	}
}
