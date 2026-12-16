package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public final class UiDropdown<T> extends com.wwaypoints.client.compat.CompatAbstractWidget implements DefaultSetting {
	private static OpenMenu<?> openMenu;
	private static OpenMenu<?> renderedMenu;
	private static float menuVisualProgress;
	private static long menuAnimLastMillis = -1L;
	private static final float MENU_OPEN_MS = 150.0f;
	private static final float MENU_CLOSE_MS = 110.0f;
	private static boolean renderingHeader;

	public enum Style {
		DEFAULT,
		EMBEDDED_ROW
	}

    private DefaultSetting defaultSetting;
    UiDropdown<T> withDefaultSetting(DefaultSetting setting) {
        defaultSetting = setting;
        return this;
    }
    private T defaultValue;
    private boolean hasDefault;
    public UiDropdown<T> withDefault(T defaultValue) {
        this.defaultValue = defaultValue;
        this.hasDefault = true;
        return this;
    }
    public boolean hasDefault() { return defaultSetting != null || hasDefault; }
    public boolean differsFromDefault() { return defaultSetting != null ? defaultSetting.differsFromDefault() : hasDefault && !Objects.equals(value, defaultValue); }
    public void revertToDefault() {
        if (defaultSetting != null) { defaultSetting.revertToDefault(); return; }
        setValue(defaultValue);
        if (onChanged != null) onChanged.accept(defaultValue);
    }

	private List<T> values;
	private final Function<T, String> labeler;
	private final Function<T, ItemStack> iconer;
	private Function<T, Identifier> textureIconer;
	private java.util.function.ToIntFunction<T> textureIconSizer = ignored -> 16;
	private final java.util.function.Consumer<T> onChanged;
	private final Style style;
	private T value;
	private int keyboardIndex = -1;
	private Runnable headerDoubleClickHandler;
	private boolean showHeaderIcon = true;
	private String headerLabelOverride;
	private Function<T, String> describer;
    @FunctionalInterface public interface OptionPreview<T> {
        void render(GuiGraphics graphics, T value, int x, int y, int width, int height, float alpha);
    }
    private OptionPreview<T> optionPreview;
    private int previewWidth, previewRowHeight;
    private int maxVisibleRows = 10;
    public UiDropdown<T> withPreviews(OptionPreview<T> renderer, int width, int rowHeight) {
        optionPreview = renderer;
        previewWidth = Math.max(16, width);
        previewRowHeight = Math.max(16, rowHeight);
        return this;
    }
    UiDropdown<T> withMaxVisibleRows(int rows) {
        maxVisibleRows = Math.max(1, rows);
        return this;
    }

    private Identifier actionIcon;
    private Component actionLabel;
    private boolean actionIconOnly;
    private int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;

    public UiDropdown<T> withActionHeader(Identifier icon, String label, boolean iconOnly) {
        actionIcon = icon;
        actionLabel = Component.literal(label);
        actionIconOnly = iconOnly;
        return this;
    }

    public void setVerticalClip(int top, int bottom) { clipTop = top; clipBottom = bottom; }

    @Override public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseY >= clipTop && mouseY < clipBottom && super.isMouseOver(mouseX, mouseY);
    }

	/** Adds explanatory menu rows while keeping the closed control compact. */
	public UiDropdown<T> withDescriptions(Function<T, String> describer) {
		this.describer = describer;
		return this;
	}

	/** Optional: invoked when the user double-clicks the dropdown's header (instead of opening the menu). */
	public UiDropdown<T> onHeaderDoubleClick(Runnable handler) {
		this.headerDoubleClickHandler = handler;
		return this;
	}

	public UiDropdown<T> showHeaderIcon(boolean show) {
		this.showHeaderIcon = show;
		return this;
	}

	private record OpenMenu<T>(
		UiDropdown<T> owner,
		int x,
		int y,
		int w,
		int rowH,
		int visibleRows,
		int scrollRow
	) {
		OpenMenu<T> withScroll(int row) {
			return new OpenMenu<>(owner, x, y, w, rowH, visibleRows, row);
		}
	}

	public UiDropdown(int x, int y, int w, int h, List<T> values, T initialValue, Function<T, String> labeler, java.util.function.Consumer<T> onChanged) {
		this(x, y, w, h, values, initialValue, labeler, null, onChanged, Style.DEFAULT);
	}

	public UiDropdown(
		int x,
		int y,
		int w,
		int h,
		List<T> values,
		T initialValue,
		Function<T, String> labeler,
		java.util.function.Consumer<T> onChanged,
		Style style
	) {
		this(x, y, w, h, values, initialValue, labeler, null, onChanged, style);
	}

	public UiDropdown(
		int x,
		int y,
		int w,
		int h,
		List<T> values,
		T initialValue,
		Function<T, String> labeler,
		Function<T, ItemStack> iconer,
		java.util.function.Consumer<T> onChanged
	) {
		this(x, y, w, h, values, initialValue, labeler, iconer, onChanged, Style.DEFAULT);
	}

	public UiDropdown(
		int x,
		int y,
		int w,
		int h,
		List<T> values,
		T initialValue,
		Function<T, String> labeler,
		Function<T, ItemStack> iconer,
		java.util.function.Consumer<T> onChanged,
		Style style
	) {
		super(x, y, w, h, Component.empty());
		this.values = values != null ? values : List.of();
		this.value = initialValue;
		this.labeler = labeler != null ? labeler : (v -> v != null ? v.toString() : "");
		this.iconer = iconer;
		this.onChanged = onChanged;
		this.style = style != null ? style : Style.DEFAULT;
	}

	public T getValue() {
		return value;
	}

	public void setValue(T value) {
		this.value = value;
	}

	public void setHeaderLabelOverride(String label) {
		this.headerLabelOverride = label != null && !label.isBlank() ? label : null;
	}

	public void setValues(List<T> values) {
		List<T> next = values != null ? values : List.of();
		if (Objects.equals(this.values, next)) {
			return;
		}
		this.values = next;
		if (openMenu != null && openMenu.owner == this) {
			closeAnyMenu();
		}
	}

	public static boolean isRenderingHeader() {
		return renderingHeader;
	}

	private String labelFor(T v) {
		String s = labeler.apply(v);
		return s != null ? s : "";
	}

	/** Uses an existing GUI texture for option and header icons when item icons are not appropriate. */
	public UiDropdown<T> withTextureIcons(Function<T, Identifier> iconer) {
		this.textureIconer = iconer;
		return this;
	}

	/** Uses the supplied native texture size so pixel icons are not cropped or distorted. */
	public UiDropdown<T> withTextureIcons(Function<T, Identifier> iconer,
		java.util.function.ToIntFunction<T> textureIconSizer) {
		this.textureIconer = iconer;
		this.textureIconSizer = textureIconSizer != null ? textureIconSizer : ignored -> 16;
		return this;
	}

	private String descriptionFor(T v) {
		String description = describer != null ? describer.apply(v) : null;
		return description != null ? description : "";
	}

	private ItemStack iconFor(T v) {
		if (iconer == null) {
			return null;
		}
		try {
			ItemStack stack = iconer.apply(v);
			return (stack == null || stack.isEmpty()) ? null : stack;
		} catch (Exception ignored) {
			return null;
		}
	}

	private Identifier textureIconFor(T v) {
		if (textureIconer == null) return null;
		try {
			return textureIconer.apply(v);
		} catch (Exception ignored) {
			return null;
		}
	}

	private int textureIconSizeFor(T v) {
		try {
			return Math.max(1, textureIconSizer.applyAsInt(v));
		} catch (Exception ignored) {
			return 16;
		}
	}

	private boolean hasIcon(T v) {
		return iconFor(v) != null || textureIconFor(v) != null;
	}

	private boolean isMenuOpen() {
		return openMenu != null && openMenu.owner == this;
	}

	private void openMenu() {
		if (!active || !visible || values.isEmpty()) {
			return;
		}
		keyboardIndex = -1;
		int rowH = Math.max(Math.max(14, getHeight()), previewRowHeight);
		if (describer != null) {
			var font = Minecraft.getInstance().font;
			for (T option : values) {
				int iconPadding = hasIcon(option) ? 16 : 0;
				int lines = font.split(Component.literal(descriptionFor(option)), Math.max(1, getWidth() - 16 - iconPadding)).size();
				rowH = Math.max(rowH, 12 + font.lineHeight + lines * (font.lineHeight + 2));
			}
		}
		int requested = Math.min(maxVisibleRows, values.size());
		Minecraft mc = Minecraft.getInstance();
		var screen = mc == null ? null : ScreenPopupHost.activeContent(com.wwaypoints.client.compat.ClientScreenCompat.screen(mc));
		int bottom = getY() + getHeight();
		int screenHeight = screen != null ? screen.height : mc != null ? mc.getWindow().getGuiScaledHeight()
			: bottom + rowH * requested + 10;
		var placement = UiDropdownPlacement.fit(getY(), bottom, screenHeight, rowH, requested);
		int scroll = Math.max(0, values.indexOf(value) - placement.rows() + 1);
		setOpenMenu(new OpenMenu<>(this, getX(), placement.top(), getWidth(), placement.rowHeight(), placement.rows(), scroll), true);
	}

	private void closeMenu() {
		if (isMenuOpen()) {
			closeOpenMenuWithAnimationSetting();
		}
	}

    /** A closing menu still covers controls until its last visible frame. */
    public static boolean capturesPointer() {
        if (openMenu == null && renderedMenu == null) return false;
        tickMenuAnimation();
        return openMenu != null || renderedMenu != null && menuVisualProgress > 0.001f;
    }

	public static boolean isAnyMenuOpen() {
		return openMenu != null;
	}

	private static double scrollbarGrab = -1;

	public static void closeAnyMenu() {
		scrollbarGrab = -1;
		openMenu = null;
		renderedMenu = null;
		menuVisualProgress = 0.0f;
		menuAnimLastMillis = -1L;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		if (!active || !visible) return false;
		if (event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (doubleClick && headerDoubleClickHandler != null) {
				if (isMenuOpen()) {
					closeMenu();
				}
				headerDoubleClickHandler.run();
				return true;
			}
			if (isMenuOpen()) {
				closeMenu();
			} else {
				openMenu();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event == null || !isFocused() || !active || !visible || values.isEmpty()) return super.keyPressed(event);
		int key = event.key();
		if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && isMenuOpen()) {
			closeMenu();
			return true;
		}
		if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
			if (actionLabel != null && !isMenuOpen()) openMenu();
			int direction = key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN ? 1 : -1;
			int index = isMenuOpen() && keyboardIndex >= 0 ? keyboardIndex : values.indexOf(value);
			index = index < 0 ? (direction > 0 ? 0 : values.size() - 1) : Mth.clamp(index + direction, 0, values.size() - 1);
			if (isMenuOpen()) focusMenuOption(index); else choose(values.get(index));
			return true;
		}
		if (UiKeyActivation.isActivation(event)) {
			if (isMenuOpen()) {
				T chosen = values.get(Mth.clamp(keyboardIndex >= 0 ? keyboardIndex : values.indexOf(value), 0, values.size() - 1));
				closeMenu();
				choose(chosen);
			} else {
				openMenu();
				focusMenuOption(Math.max(0, values.indexOf(value)));
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void setFocused(boolean focused) {
		super.setFocused(focused);
		if (!focused) { closeMenu(); keyboardIndex = -1; }
	}

	private void focusMenuOption(int index) {
		keyboardIndex = index;
		if (!isMenuOpen()) return;
		int visibleRows = menuVisibleRows(openMenu);
		int scroll = Mth.clamp(openMenu.scrollRow, Math.max(0, index - visibleRows + 1), index);
		setOpenMenu(openMenu.withScroll(scroll), false);
	}

	private void choose(T chosen) {
		if (!Objects.equals(chosen, value) || headerLabelOverride != null || actionLabel != null) {
			value = chosen;
			if (onChanged != null) onChanged.accept(chosen);
		}
	}

    public static boolean handleGlobalClick(net.minecraft.client.input.MouseButtonEvent event) {
        return handleGlobalClick(event, false);
    }

    public static boolean handleGlobalClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event == null) return false;
        if (openMenu == null) return capturesPointer();
		tickMenuAnimation();
		// When any dropdown menu is open, capture mouse input so clicks don't leak to UI behind it.
		if (event.button() != 0) {
			closeOpenMenuWithAnimationSetting();
			return true;
		}

		@SuppressWarnings("unchecked")
		OpenMenu<Object> menu = (OpenMenu<Object>) openMenu;
		UiDropdown<Object> owner = menu.owner;
		if (owner == null) {
			closeAnyMenu();
			return false;
		}

        // Never forward an owner-header click through the screen to controls behind it.
        if (!owner.active || !owner.visible) { closeAnyMenu(); return true; }
        if (owner.isMouseOver(event.x(), event.y())) {
            owner.mouseClicked(event, doubleClick);
            return true;
        }
		double mx = event.x();
		double my = event.y();

		int menuX = menuLeft(menu);
		int menuY = renderedMenuTop(menu);
		int menuW = menuWidth(menu);
		int menuH = menuHeight(menu);

		boolean overField = owner.isMouseOver(mx, my);
		boolean overMenu = mx >= menuX && mx <= (menuX + menuW) && my >= menuY && my <= (menuY + menuH);
		if (!overField && !overMenu) {
			closeOpenMenuWithAnimationSetting();
			return true;
		}
		if (!overMenu) {
			return true;
		}

		scrollbarGrab = scrollTrack(menu, menuY).grab(mx, my, menu.scrollRow);
		if (scrollbarGrab >= 0) {
			scrollToPointer(my);
			return true;
		}
		int rowIndex = UiListViewport.rowIndexAt(my, menuY + 3, menu.rowH, menuVisibleRows(menu));
		if (rowIndex < 0) {
			return true;
		}
		int idx = menu.scrollRow + rowIndex;
		if (idx < 0 || idx >= owner.values.size()) {
			return true;
		}
		owner.choose(owner.values.get(idx));
		closeOpenMenuWithAnimationSetting();
		return true;
	}

	public static boolean handleGlobalDrag(net.minecraft.client.input.MouseButtonEvent event) {
		return handleGlobalDrag(event, event == null ? 0.0 : event.y());
	}

	public static boolean handleGlobalDrag(net.minecraft.client.input.MouseButtonEvent event, double menuY) {
		if (!capturesPointer()) return false;
		if (event != null && event.button() == 0 && openMenu != null && scrollbarGrab >= 0) {
			scrollToPointer(menuY);
		}
		return true;
	}

	public static boolean handleGlobalRelease(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) scrollbarGrab = -1;
		return capturesPointer();
	}

	private static UiScrollTrack scrollTrack(OpenMenu<?> menu, int top) {
		return new UiScrollTrack(menuLeft(menu) + menuWidth(menu) - 4, top + 2, 2, menuHeight(menu) - 4,
			menuVisibleRows(menu), menu.owner.values.size(), 18);
	}

	private static void scrollToPointer(double mouseY) {
		OpenMenu<?> menu = openMenu;
		int next = (int)Math.round(scrollTrack(menu, renderedMenuTop(menu)).scrollAt(mouseY, scrollbarGrab));
		if (next != menu.scrollRow) {
			setOpenMenu(menu.withScroll(next), false);
		}
	}

	public static boolean handleGlobalScroll(double mouseX, double mouseY, double deltaY) {
		if (openMenu == null) {
			return capturesPointer();
		}
		tickMenuAnimation();

		@SuppressWarnings("unchecked")
		OpenMenu<Object> menu = (OpenMenu<Object>) openMenu;
		UiDropdown<Object> owner = menu.owner;
		if (owner == null) {
			closeAnyMenu();
			return true;
		}

		int menuX = menuLeft(menu);
		int menuY = renderedMenuTop(menu);
		int menuW = menuWidth(menu);
		int menuH = menuHeight(menu);
		boolean overMenu = mouseX >= menuX && mouseX <= (menuX + menuW) && mouseY >= menuY && mouseY <= (menuY + menuH);
		if (!overMenu) {
			closeOpenMenuWithAnimationSetting();
			return true;
		}

		int visible = menuVisibleRows(menu);
		int next = UiListViewport.scrollRowByWheel(menu.scrollRow, deltaY, owner.values.size(), visible);
		setOpenMenu(menu.withScroll(next), false);
		return true;
	}

	public static void renderGlobalMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		// A hosted popup renders its visual parent first. The dropdown state is global,
		// so drawing it during that pass duplicates the popup at the parent's scale.
		if (ScreenPopupHost.isRenderingVisualParent()) return;
		tickMenuAnimation();
		if (openMenu == null && renderedMenu == null) {
			return;
		}

		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		@SuppressWarnings("unchecked")
		OpenMenu<Object> menu = (OpenMenu<Object>) (openMenu != null ? openMenu : renderedMenu);
		UiDropdown<Object> owner = menu.owner;
		if (owner == null) {
			openMenu = null;
			renderedMenu = null;
			menuVisualProgress = 0.0f;
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
			return;
		}

		int x = menuLeft(menu);
		int y = menuTop(menu);
		int w = menuWidth(menu);
		int h = menuHeight(menu);
		float reveal = easedMenuProgress();
		if (reveal <= 0.001f) {
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
			return;
		}
		int slideY = currentMenuSlideY(menu);
		double hoverMouseY = mouseY - slideY;
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(0.0f, slideY);
		guiGraphics.fill(x, y, x + w, y + h, multiplyAlpha(0xFF101010, 0.76f + 0.24f * reveal));
		guiGraphics.fill(x + 1, y + 1, x + w - 1, y + 2, multiplyAlpha(0x30FFFFFF, 0.45f + 0.35f * reveal));
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, multiplyAlpha(UiTheme.PANEL_BORDER_STRONG, 0.65f + 0.35f * reveal));

		Minecraft mc = Minecraft.getInstance();
		int textYPad = UiRenderUtil.centeredTextY(0, menu.rowH, mc.font.lineHeight);
		int visible = menuVisibleRows(menu);
		int rowY = y + 3;
		for (int i = 0; i < visible; i++) {
			int idx = menu.scrollRow + i;
			if (idx < 0 || idx >= owner.values.size()) {
				break;
			}
			Object v = owner.values.get(idx);
			boolean hovered = idx == owner.keyboardIndex || (owner.keyboardIndex < 0
				&& mouseX >= x && mouseX <= x + w && hoverMouseY >= rowY && hoverMouseY <= rowY + menu.rowH);
			boolean selected = Objects.equals(v, owner.value);
			if (selected) {
				guiGraphics.fill(x + 1, rowY, x + w - 1, rowY + menu.rowH, multiplyAlpha(UiTheme.ROW_SELECTED_BG, 0.60f + 0.40f * reveal));
				guiGraphics.fill(x + 1, rowY, x + 3, rowY + menu.rowH, multiplyAlpha(UiTheme.ROW_SELECTED_STRIP, 0.80f + 0.20f * reveal));
			} else if (hovered) {
				guiGraphics.fill(x + 1, rowY, x + w - 1, rowY + menu.rowH, multiplyAlpha(UiTheme.ROW_HOVER_BG, 0.55f + 0.45f * reveal));
			}
			ItemStack icon = owner.optionPreview == null ? owner.iconFor(v) : null;
			Identifier textureIcon = owner.optionPreview == null ? owner.textureIconFor(v) : null;
			int textX = x + 8;
			if (icon != null) {
				try {
					guiGraphics.renderItem(icon, x + 4, rowY + (menu.rowH - 16) / 2);
				} catch (Exception ignored) {
				}
				textX = x + 24;
			} else if (textureIcon != null) {
				int iconSize = owner.textureIconDrawSizeFor(v);
				renderTextureIcon(guiGraphics, textureIcon, x + 5, rowY + (menu.rowH - iconSize) / 2, iconSize,
					iconSize,
					multiplyAlpha(0xFFFFFFFF, 0.55f + 0.45f * reveal));
				textX = x + 24;
			}
            if (owner.optionPreview != null && menu.rowH > 6) {
                int previewX = x + w - owner.previewWidth - 8;
                guiGraphics.enableScissor(previewX, rowY + 2, previewX + owner.previewWidth, rowY + menu.rowH - 2);
                owner.optionPreview.render(guiGraphics, v, previewX, rowY + 3, owner.previewWidth,
                    menu.rowH - 6, 0.55f + 0.45f * reveal);
                guiGraphics.disableScissor();
            }
			String text = owner.labelFor(v);
			Component title = Component.literal(text);
			int titleY = rowY + textYPad;
			if (owner.describer != null) {
				title = title.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
				titleY = rowY + 5;
				var lines = mc.font.split(Component.literal(owner.descriptionFor(v)), Math.max(1, w - (textX - x) - 8));
				int descriptionY = titleY + mc.font.lineHeight + 4;
				for (var line : lines) {
					if (descriptionY + mc.font.lineHeight > rowY + menu.rowH) break;
					guiGraphics.drawString(mc.font, line, textX, descriptionY, multiplyAlpha(UiTheme.TEXT_MUTED, 0.55f + 0.45f * reveal), false);
					descriptionY += mc.font.lineHeight + 2;
				}
			}
			guiGraphics.drawString(mc.font, title, textX, titleY, multiplyAlpha(UiTheme.TEXT, 0.55f + 0.45f * reveal), false);
			rowY += menu.rowH;
		}

		scrollTrack(menu, y).render(guiGraphics, menu.scrollRow,
			multiplyAlpha(0x3FFFFFFF, 0.40f + 0.25f * reveal), multiplyAlpha(0xB0FFFFFF, 0.60f + 0.40f * reveal));
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private static int menuVisibleRows(OpenMenu<?> menu) {
		return menu.visibleRows;
	}

	private static int menuWidth(OpenMenu<?> menu) {
		UiDropdown<?> owner = menu.owner;
		if (owner == null) return menu.w;
		@SuppressWarnings("unchecked")
		UiDropdown<Object> typed = (UiDropdown<Object>) owner;
		Minecraft mc = Minecraft.getInstance();
		int w = menu.w;
		for (Object v : owner.values) {
			Component label = Component.literal(typed.labelFor(v));
			if (typed.describer != null) label = label.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
			int extra = typed.optionPreview != null ? typed.previewWidth + 16 : typed.hasIcon(v) ? 20 : 0;
			w = Math.max(w, mc.font.width(label) + 16 + extra);
		}
		return Math.max(menu.w, w);
	}

	private static int menuHeight(OpenMenu<?> menu) {
		return UiDropdownPlacement.CHROME + menuVisibleRows(menu) * menu.rowH;
	}

	private static int menuLeft(OpenMenu<?> menu) {
		int menuW = menuWidth(menu);
		Minecraft mc = Minecraft.getInstance();
		var content = ScreenPopupHost.activeContent(com.wwaypoints.client.compat.ClientScreenCompat.screen(mc));
		int screenW = content != null ? content.width : mc.getWindow().getGuiScaledWidth();
		int maxLeft = Math.max(0, screenW - menuW - 2);
		return Mth.clamp(menu.x, 2, maxLeft);
	}

	private static int menuTop(OpenMenu<?> menu) {
		return menu.y;
	}

	private static int renderedMenuTop(OpenMenu<?> menu) {
		return menuTop(menu) + currentMenuSlideY(menu);
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();
		float openVisual = visualOpenAmount(this);
		boolean highlighted = isHovered || isFocused();
        if (actionLabel != null) {
            guiGraphics.fill(x, y, x + w, y + h, highlighted && active ? UiTheme.CONTROL_BG_HOVER : UiTheme.CONTROL_BG);
            int border = isFocused() && active ? UiTheme.ACCENT : highlighted && active
                ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER;
            com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, border);
            UiActionContent.render(guiGraphics, x, y, w, h, actionLabel, actionIcon, actionIconOnly,
                active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
            return;
        }

		if (style == Style.EMBEDDED_ROW) {
			UiStyle.drawRowBackground(guiGraphics, x, y, w, h, highlighted, openVisual > 0.0f, active);
			guiGraphics.fill(x, y, x + w, y + h, active ? 0x26000000 : 0x18000000);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, active ? (isFocused() ? UiTheme.CONTROL_BORDER_HOVER : 0x35FFFFFF) : 0x20FFFFFF);

			Minecraft mc = Minecraft.getInstance();
			ItemStack icon = showHeaderIcon ? iconFor(value) : null;
			Identifier textureIcon = showHeaderIcon ? textureIconFor(value) : null;
			int iconPad = icon != null || textureIcon != null ? 18 : 0;
			if (icon != null) {
				try {
					guiGraphics.renderItem(icon, x + 10, y + (h - 16) / 2);
				} catch (Exception ignored) {
				}
			} else if (textureIcon != null) {
				int iconSize = textureIconDrawSizeFor(value);
				renderTextureIcon(guiGraphics, textureIcon, x + 11, y + (h - iconSize) / 2, iconSize,
					iconSize,
					active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
			}
			renderingHeader = true;
			String label = headerLabelOverride != null ? headerLabelOverride : labelFor(value);
			renderingHeader = false;
			int labelX = x + 10 + iconPad;
			int segW = 26;
			int segX = x + w - segW;
			int hardRight = segX - 6;
			int maxW = Math.max(0, hardRight - labelX - 8);
			if (mc.font.width(label) > maxW && maxW > mc.font.width("...")) {
				label = mc.font.plainSubstrByWidth(label, maxW - mc.font.width("...")) + "...";
			}
			guiGraphics.fill(segX, y, x + w, y + h, lerpArgb(0x18000000, 0x244C9AFF, openVisual * 0.55f));
			guiGraphics.fill(segX + 1, y + 1, x + w - 1, y + 2, lerpArgb(0x18FFFFFF, 0x32FFFFFF, openVisual * 0.40f));
			drawDropdownCaret(guiGraphics, segX, y, segW, h, active, openVisual);
			int textY = UiRenderUtil.centeredTextY(y, h, mc.font.lineHeight);
			guiGraphics.drawString(mc.font, Component.literal(label), labelX, textY, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
			return;
		}

		int bg;
		if (!active) {
			bg = UiTheme.CONTROL_BG_DISABLED;
		} else if (highlighted) {
			bg = UiTheme.CONTROL_BG_HOVER;
		} else {
			bg = UiTheme.CONTROL_BG;
		}
		int border = highlighted && active ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER;
		bg = lerpArgb(bg, UiTheme.CONTROL_BG_STRONG, openVisual * 0.28f);
		border = lerpArgb(border, UiTheme.ACCENT_DIM, openVisual * 0.65f);
		guiGraphics.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, border);

		Minecraft mc = Minecraft.getInstance();
		ItemStack icon = showHeaderIcon ? iconFor(value) : null;
		Identifier textureIcon = showHeaderIcon ? textureIconFor(value) : null;
		int iconPad = icon != null || textureIcon != null ? 18 : 0;
		if (icon != null) {
			try {
				guiGraphics.renderItem(icon, x + 4, y + (h - 16) / 2);
			} catch (Exception ignored) {
			}
		} else if (textureIcon != null) {
			int iconSize = textureIconDrawSizeFor(value);
			renderTextureIcon(guiGraphics, textureIcon, x + 5, y + (h - iconSize) / 2, iconSize,
				iconSize,
				active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE);
		}

		renderingHeader = true;
		String label = headerLabelOverride != null ? headerLabelOverride : labelFor(value);
		renderingHeader = false;
		int textW = mc.font.width(label);
		int maxW = Math.max(0, w - 18 - 6 - iconPad);
		if (textW > maxW && maxW > mc.font.width("…")) {
			label = mc.font.plainSubstrByWidth(label, maxW - mc.font.width("…")) + "…";
		}
		int textY = UiRenderUtil.centeredTextY(y, h, mc.font.lineHeight);
		guiGraphics.drawString(mc.font, Component.literal(label), x + 6 + iconPad, textY, active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);

		drawDropdownCaret(guiGraphics, x + w - 13, y, 10, h, active, openVisual);
	}

	private static void renderTextureIcon(GuiGraphics graphics, Identifier texture, int x, int y,
		int size, int textureSize, int tint) {
		WaypointListRenderUtil.blitTintedScaledIcon(graphics, texture, x, y, size, size, textureSize, tint);
	}

	private int textureIconDrawSizeFor(T option) {
		return Math.min(16, textureIconSizeFor(option));
	}

	private static void setOpenMenu(OpenMenu<?> menu, boolean restarting) {
		openMenu = menu;
		if (menu != null) {
			renderedMenu = menu;
		}
		if (restarting) {
			scrollbarGrab = -1;
			menuVisualProgress = UiAnimations.enabled() ? 0.0f : 1.0f;
		}
		menuAnimLastMillis = System.currentTimeMillis();
	}

	private static void closeOpenMenuWithAnimationSetting() {
		if (UiAnimations.enabled()) {
			animateCloseMenu();
		} else {
			closeAnyMenu();
		}
	}

	private static void animateCloseMenu() {
		scrollbarGrab = -1;
		if (renderedMenu == null) {
			renderedMenu = openMenu;
		}
		openMenu = null;
		menuAnimLastMillis = System.currentTimeMillis();
	}

	private static void tickMenuAnimation() {
		long now = System.currentTimeMillis();
		if (menuAnimLastMillis < 0L) {
			menuAnimLastMillis = now;
		}
		float deltaMs = Math.max(0L, now - menuAnimLastMillis);
		menuAnimLastMillis = now;
		float target = openMenu != null ? 1.0f : 0.0f;
		if (!UiAnimations.enabled()) {
			menuVisualProgress = target;
			if (openMenu != null) {
				renderedMenu = openMenu;
			} else {
				renderedMenu = null;
			}
			return;
		}
		float duration = target > menuVisualProgress ? MENU_OPEN_MS : MENU_CLOSE_MS;
		if (duration <= 0.0f) {
			menuVisualProgress = target;
		} else if (target > menuVisualProgress) {
			menuVisualProgress = Math.min(target, menuVisualProgress + (deltaMs / duration));
		} else if (target < menuVisualProgress) {
			menuVisualProgress = Math.max(target, menuVisualProgress - (deltaMs / duration));
		}
		if (openMenu != null) {
			renderedMenu = openMenu;
		} else if (menuVisualProgress <= 0.001f) {
			renderedMenu = null;
			menuVisualProgress = 0.0f;
		}
	}

	private static float visualOpenAmount(UiDropdown<?> dropdown) {
		if (openMenu != null && openMenu.owner == dropdown) {
			return easedMenuProgress();
		}
		if (renderedMenu != null && renderedMenu.owner == dropdown) {
			return easedMenuProgress();
		}
		return 0.0f;
	}

	private static float easedMenuProgress() {
		float t = Mth.clamp(menuVisualProgress, 0.0f, 1.0f);
		float inv = 1.0f - t;
		return 1.0f - inv * inv * inv;
	}

	private static int currentMenuSlideY(OpenMenu<?> menu) {
		int travel = Math.min(menu.y - 2, menu.y < menu.owner.getY() ? 4 : 2);
		return -Math.round((1.0f - easedMenuProgress()) * Math.max(0, travel));
	}

	private static int multiplyAlpha(int color, float alphaScale) {
		alphaScale = Mth.clamp(alphaScale, 0.0f, 1.0f);
		int alpha = (color >>> 24) & 0xFF;
		int scaledAlpha = Mth.clamp(Math.round(alpha * alphaScale), 0, 255);
		return (scaledAlpha << 24) | (color & 0x00FFFFFF);
	}

	private static int lerpArgb(int from, int to, float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		int fromA = (from >>> 24) & 0xFF;
		int fromR = (from >>> 16) & 0xFF;
		int fromG = (from >>> 8) & 0xFF;
		int fromB = from & 0xFF;
		int toA = (to >>> 24) & 0xFF;
		int toR = (to >>> 16) & 0xFF;
		int toG = (to >>> 8) & 0xFF;
		int toB = to & 0xFF;
		int outA = fromA + Math.round((toA - fromA) * t);
		int outR = fromR + Math.round((toR - fromR) * t);
		int outG = fromG + Math.round((toG - fromG) * t);
		int outB = fromB + Math.round((toB - fromB) * t);
		return (outA << 24) | (outR << 16) | (outG << 8) | outB;
	}

	private static void drawDropdownCaret(GuiGraphics guiGraphics, int x, int y, int w, int h, boolean active, float openAmount) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		openAmount = Mth.clamp(openAmount, 0.0f, 1.0f);
		int caret = active
			? lerpArgb(0xCCFFFFFF, UiTheme.ACCENT, openAmount * 0.30f)
			: 0x55FFFFFF;
		int cx = x + w / 2;
		int cy = y + h / 2 + Math.round(openAmount * 0.6f);
		drawCaretRow(guiGraphics, cx, cy - 1, 6, caret);
		drawCaretRow(guiGraphics, cx, cy, 4, caret);
		drawCaretRow(guiGraphics, cx, cy + 1, 2, caret);
	}

	private static void drawCaretRow(GuiGraphics guiGraphics, int centerX, int y, int width, int color) {
		int rowWidth = Math.max(2, width);
		int left = centerX - rowWidth / 2;
		guiGraphics.fill(left, y, left + rowWidth, y + 1, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		T narrated = isMenuOpen() && keyboardIndex >= 0 ? values.get(keyboardIndex) : value;
		Component selectedLabel = Component.literal(labelFor(narrated));
		narrationElementOutput.add(NarratedElementType.TITLE,
			actionLabel == null ? selectedLabel : actionLabel.copy().append(": ").append(selectedLabel));
		if (describer != null) narrationElementOutput.add(NarratedElementType.HINT, Component.literal(descriptionFor(narrated)));
	}

	/** Native front ends: the options, labels and selection path the classic menu uses. */
	public List<T> nativeOptions() { return values; }
	public String nativeOptionLabel(T option) { return labelFor(option); }
	public String nativeHeaderLabel() { return headerLabelOverride != null ? headerLabelOverride : labelFor(value); }
	public void nativeChoose(T option) { closeMenu(); choose(option); }
	public boolean nativeHeaderDoubleClick() {
		if (!active || headerDoubleClickHandler == null) return false;
		headerDoubleClickHandler.run();
		return true;
	}
}
