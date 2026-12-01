package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.HideWaypointCycle;
import com.wwaypoints.client.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

final class HideWaypointCycleEditor extends com.wwaypoints.client.compat.CompatAbstractWidget implements DefaultSetting {
	private static final int BLOCK_H = 22;
	private static final int BUTTON_W = 24;
	private static final int GAP = 8;
	private static final int INDICATOR_W = 18;
	private static final int EDGE_PAD = 6;
	private static final int MENU_W = 74;
	private static final int MENU_H = 20;
	private static final long DENIED_SHAKE_MS = 280L;

	private final ModConfig config;
	private int[] cycle;
	private int[] blockX = new int[0];
	private int[] blockW = new int[0];
	private int blocksY;
	private int addX;
	private int addY;
	private boolean deleteMenuOpen;
	private int deleteMenuIndex = -1;
	private int deleteMenuX;
	private int deleteMenuY;
	private int editingIndex = -1;
	private String editingText = "";
	private int editingCaret;
	private int editingAnchor;
	private boolean editingSelectionAll;
	private boolean editingMouseSelecting;
	private int draggingIndex = -1;
	private boolean dragMoved;
	private double dragStartX;
	private double dragCurrentX;
	private int dragTargetIndex = -1;
	private int deniedShakeIndex = -1;
	private long deniedShakeAtMs;

	HideWaypointCycleEditor(int x, int y, int width, int height, ModConfig config) {
		super(x, y, width, Math.max(54, height), Component.literal("Hide waypoint cycle options"));
		this.config = config;
		this.cycle = currentCycle();
	}

	@Override
	public void setWidth(int width) {
		super.setWidth(width);
		refreshLayout();
	}

	//? if >=1.20.2
	@Override
	public void setHeight(int height) {
		CompatWidget.setHeight(this, Math.max(54, height));
		refreshLayout();
	}

	@Override
	public void setY(int y) {
		super.setY(y);
		refreshLayout();
	}

	@Override
	public void setX(int x) {
		super.setX(x);
		refreshLayout();
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		if (!active) {
			cancelInteraction();
		}
		this.cycle = currentCycle();
		refreshLayout();
		Font font = Minecraft.getInstance().font;
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		g.fill(x, y, x + w, y + h, 0x1A000000);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, 0x24FFFFFF);
		renderBlocks(g, font, mouseX, mouseY);
		renderHelp(g, font);
		if (deleteMenuOpen) {
			renderDeleteMenu(g, font, mouseX, mouseY);
		}
	}

	private void renderBlocks(GuiGraphics g, Font font, int mouseX, int mouseY) {
		boolean dragging = draggingIndex > 0 && dragMoved;
		if (dragging) {
			int[] order = previewOrder();
			for (int slot = 0; slot < order.length; slot++) {
				if (slot > 0) {
					renderArrowBetween(g, font, blockX[slot - 1], blockW[slot - 1], blockX[slot]);
				}
				int index = order[slot];
				if (index == draggingIndex) {
					renderDropSlot(g, slot);
				} else {
					renderBlock(g, font, index, blockX[slot] + deniedShakeOffset(index), blocksY, blockW[index], mouseX, mouseY, false);
				}
			}
			int drawX = (int)Math.round(dragCurrentX - blockW[draggingIndex] / 2.0);
			renderBlock(g, font, draggingIndex, drawX, blocksY, blockW[draggingIndex], mouseX, mouseY, true);
		} else {
			for (int i = 0; i < cycle.length; i++) {
				if (i > 0) {
					renderArrowBetween(g, font, blockX[i - 1], blockW[i - 1], blockX[i]);
				}
				renderBlock(g, font, i, blockX[i] + deniedShakeOffset(i), blocksY, blockW[i], mouseX, mouseY, false);
			}
		}

		boolean addEnabled = active && cycle.length < HideWaypointCycle.MAX_BLOCKS_IN_CYCLE;
		boolean addHovered = addEnabled && mouseX >= addX && mouseX <= addX + BUTTON_W && mouseY >= addY && mouseY <= addY + BLOCK_H;
		int addBg = addEnabled ? (addHovered ? UiTheme.controlBgStrongHover() : UiTheme.controlBgStrong()) : UiTheme.controlBgDisabled();
		g.fill(addX, addY, addX + BUTTON_W, addY + BLOCK_H, addBg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, addX, addY, BUTTON_W, BLOCK_H, addHovered ? UiTheme.controlBorderStrongHover() : UiTheme.controlBorderStrong());
		g.drawCenteredString(font, Component.literal("+"), addX + BUTTON_W / 2, addY + 7, addEnabled ? 0xFFFFFFFF : UiTheme.textSubtle());
	}

	private void renderBlock(GuiGraphics g, Font font, int index, int x, int y, int w, int mouseX, int mouseY, boolean floating) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + BLOCK_H;
		int bg = !active ? UiTheme.controlBgDisabled() : floating ? 0xAA3A4A58 : (hovered ? UiTheme.controlBgStrongHover() : UiTheme.controlBgStrong());
		int border = !active ? UiTheme.controlBorder() : hovered || floating ? UiTheme.controlBorderStrongHover() : UiTheme.controlBorderStrong();
		g.fill(x, y, x + w, y + BLOCK_H, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, BLOCK_H, border);
		if (active) g.hLine(x + 1, x + w - 2, y + 1, 0x20FFFFFF);

		if (editingIndex == index) {
			renderInlineEditBox(g, font, x, y, w);
		} else {
			renderBlockLabel(g, font, cycle[index], x, y, w);
		}
	}

	private void renderBlockLabel(GuiGraphics g, Font font, int value, int x, int y, int w) {
		int textY = y + 7;
		int textColor = active ? 0xFFFFFFFF : UiTheme.textSubtle();
		int valueColor = active ? UiTheme.accent() : UiTheme.textSubtle();
		if (value > 0) {
			String prefix = "Show Within ";
			String number = Integer.toString(value);
			String suffix = "m";
			int totalW = font.width(prefix) + font.width(number) + font.width(suffix);
			int textX = x + Math.max(4, (w - totalW) / 2);
			if (totalW <= w - 8) {
				g.drawString(font, Component.literal(prefix), textX, textY, textColor, false);
				textX += font.width(prefix);
				g.drawString(font, Component.literal(number), textX, textY, valueColor, false);
				textX += font.width(number);
				g.drawString(font, Component.literal(suffix), textX, textY, valueColor, false);
				return;
			}
			drawCenteredClipped(g, font, "Within " + number + suffix, x + 5, textY, w - 10, textColor);
			return;
		}
		drawCenteredClipped(g, font, HideWaypointCycle.label(value), x + 5, textY, w - 10, textColor);
	}

	private void drawCenteredClipped(GuiGraphics g, Font font, String raw, int x, int y, int w, int color) {
		String text = raw != null ? raw : "";
		String ellipsis = "...";
		if (font.width(text) > w && w > font.width(ellipsis)) {
			text = font.plainSubstrByWidth(text, w - font.width(ellipsis)) + ellipsis;
		}
		int tx = x + Math.max(0, (w - font.width(text)) / 2);
		g.drawString(font, Component.literal(text), tx, y, color, false);
	}

	private void renderInlineEditBox(GuiGraphics g, Font font, int blockLeft, int blockTop, int blockWidth) {
		String raw = editingText != null ? editingText : "";
		String suffix = "m";
		int[] rect = inlineEditRect(font, blockLeft, blockTop, blockWidth);
		int bx = rect[0];
		int by = rect[1];
		int bw = rect[2];
		int bh = rect[3];
		g.fill(bx, by, bx + bw, by + bh, 0xB0101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, bx, by, bw, bh, 0xCC69B0FF);
		int textX = bx + Math.max(3, (bw - font.width(raw + suffix)) / 2);
		int textY = by + Math.max(0, (bh - font.lineHeight) / 2);
		int selStart = selectionStart();
		int selEnd = selectionEnd();
		if (selEnd > selStart && !raw.isEmpty()) {
			int sx0 = textX + font.width(raw.substring(0, selStart));
			int sx1 = textX + font.width(raw.substring(0, selEnd));
			g.fill(sx0 - 1, textY - 1, sx1 + 1, textY + font.lineHeight, 0x904C8FD8);
		}
		g.drawString(font, Component.literal(raw), textX, textY, UiTheme.accent(), false);
		g.drawString(font, Component.literal(suffix), textX + font.width(raw), textY, UiTheme.accent(), false);
		if (selectionCollapsed() && (System.currentTimeMillis() / 450L) % 2L == 0L) {
			int caret = Mth.clamp(editingCaret, 0, editingText.length());
			int caretX = textX + font.width(editingText.substring(0, caret));
			g.fill(caretX, textY - 1, caretX + 1, textY + font.lineHeight, 0xFFFFFFFF);
		}
	}

	private void renderHelp(GuiGraphics g, Font font) {
		int textX = getX() + 6;
		int y = blocksY + BLOCK_H + 8;
		g.drawString(font, Component.literal("Drag to reorder. Double-click to edit. Right-click to delete."), textX, y, active ? UiTheme.textSubtle() : 0xFF687486, false);
	}

	private void renderDeleteMenu(GuiGraphics g, Font font, int mouseX, int mouseY) {
		boolean hovered = mouseX >= deleteMenuX && mouseX <= deleteMenuX + MENU_W && mouseY >= deleteMenuY && mouseY <= deleteMenuY + MENU_H;
		g.fill(deleteMenuX, deleteMenuY, deleteMenuX + MENU_W, deleteMenuY + MENU_H, 0xE0101010);
		if (hovered) {
			g.fill(deleteMenuX + 1, deleteMenuY + 1, deleteMenuX + MENU_W - 1, deleteMenuY + MENU_H - 1, 0x33FF6666);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, deleteMenuX, deleteMenuY, MENU_W, MENU_H, 0x80FF7777);
		g.drawString(font, Component.literal("Delete"), deleteMenuX + 8, deleteMenuY + 6, 0xFFFFA0A0, false);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null || !active || !visible) {
			return false;
		}
		double mx = event.x();
		double my = event.y();
		if (editingIndex >= 0) {
			if (event.button() == 0 && inlineEditContains(mx, my)) {
				int pos = inlineEditCaretForX(mx);
				editingCaret = pos;
				editingAnchor = doubleClick ? 0 : pos;
				editingSelectionAll = doubleClick;
				editingMouseSelecting = !doubleClick;
				return true;
			}
			if (event.button() == 0) {
				commitEdit();
				return true;
			}
			cancelEdit();
			return true;
		}
		if (deleteMenuOpen) {
			if (event.button() == 0 && mx >= deleteMenuX && mx <= deleteMenuX + MENU_W && my >= deleteMenuY && my <= deleteMenuY + MENU_H) {
				if (canDeleteBlock(deleteMenuIndex)) {
					applyCycle(HideWaypointCycle.deleteAt(cycle, deleteMenuIndex, config.hideWaypointsDistanceThreshold));
				} else {
					beginDeniedShake(deleteMenuIndex);
				}
				deleteMenuOpen = false;
				return true;
			}
			deleteMenuOpen = false;
			return true;
		}
		if (event.button() == 0 && mx >= addX && mx <= addX + BUTTON_W && my >= addY && my <= addY + BLOCK_H) {
			if (cycle.length < HideWaypointCycle.MAX_BLOCKS_IN_CYCLE) {
				applyCycle(HideWaypointCycle.addNextThreshold(cycle, config.hideWaypointsDistanceThreshold));
			}
			return true;
		}
		int block = blockAt(mx, my);
		if (block < 0) {
			return super.mouseClicked(event, doubleClick);
		}
		if (event.button() == 1) {
			if (block > 0) {
				openDeleteMenu(block);
			}
			return true;
		}
		if (event.button() == 0) {
			if (doubleClick && cycle[block] != HideWaypointCycle.SHOW_ALL) {
				beginEdit(block);
				return true;
			}
			if (block > 0) {
				draggingIndex = block;
				dragStartX = mx;
				dragCurrentX = mx;
				dragMoved = false;
				setFocused(true);
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (!active || !visible) return false;
		if (editingIndex >= 0) {
			if (event != null && event.button() == 0 && editingMouseSelecting) {
				editingCaret = inlineEditCaretForX(event.x());
				editingSelectionAll = false;
			}
			return true;
		}
		if (event != null && event.button() == 0 && draggingIndex > 0) {
			dragCurrentX = event.x();
			if (Math.abs(dragCurrentX - dragStartX) > 3.0) {
				dragMoved = true;
			}
			dragTargetIndex = insertionIndexFor(event.x());
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (!active || !visible) return false;
		if (editingIndex >= 0) {
			if (event != null && event.button() == 0) {
				editingMouseSelecting = false;
				if (editingCaret == editingAnchor) {
					editingSelectionAll = false;
				}
				return true;
			}
		}
		if (event != null && event.button() == 0 && draggingIndex > 0) {
			if (dragMoved) {
				int target = dragTargetIndex > 0 ? dragTargetIndex : insertionIndexFor(event.x());
				applyCycle(HideWaypointCycle.move(cycle, draggingIndex, target, config.hideWaypointsDistanceThreshold));
			}
			draggingIndex = -1;
			dragMoved = false;
			dragTargetIndex = -1;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (!active || !visible) return false;
		if (editingIndex >= 0 && event != null) {
			int key = event.key();
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
				commitEdit();
				return true;
			}
			if (key == GLFW.GLFW_KEY_ESCAPE) {
				cancelEdit();
				return true;
			}
			if (UiInputUtil.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
				editingAnchor = 0;
				editingSelectionAll = true;
				editingCaret = editingText.length();
				return true;
			}
			if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
				if (hasSelection() && !UiInputUtil.isShiftDown()) {
					int start = selectionStart();
					int end = selectionEnd();
					editingCaret = key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_END ? end : start;
					editingAnchor = editingCaret;
					editingSelectionAll = false;
					return true;
				}
				int oldCaret = editingCaret;
				editingSelectionAll = false;
				editingCaret = UiSliderUtil.inlineEditMoveCaret(editingText, editingCaret, key);
				if (UiInputUtil.isShiftDown()) {
					if (editingAnchor < 0) {
						editingAnchor = oldCaret;
					}
				} else {
					editingAnchor = editingCaret;
				}
				return true;
			}
			if (key == GLFW.GLFW_KEY_BACKSPACE) {
				deleteEditCharBeforeCaret();
				return true;
			}
			if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
				stepEditValue(key == GLFW.GLFW_KEY_UP ? 1 : -1);
				return true;
			}
			if (key == GLFW.GLFW_KEY_DELETE) {
				deleteEditCharAtCaret();
				return true;
			}
			String text = UiSliderUtil.inlineNumberKeyText(key, false, false);
			if (text != null) {
				insertEditText(text);
				return true;
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void setFocused(boolean focused) {
		if (!active) {
			cancelInteraction();
			return;
		}
		if (!focused && editingIndex >= 0) {
			commitEdit();
			return;
		}
		super.setFocused(focused);
	}

	private void beginEdit(int index) {
		editingIndex = index;
		editingText = Integer.toString(Math.max(0, cycle[index]));
		editingCaret = editingText.length();
		editingAnchor = 0;
		editingSelectionAll = true;
		editingMouseSelecting = false;
		draggingIndex = -1;
		dragMoved = false;
		dragTargetIndex = -1;
		deleteMenuOpen = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) != null) {
			com.wwaypoints.client.compat.ClientScreenCompat.screen(mc).setFocused(this);
		}
		super.setFocused(true);
	}

	private void commitEdit() {
		if (editingIndex < 0) {
			return;
		}
		try {
			int value = editingText.isBlank() ? 0 : Integer.parseInt(editingText.trim());
			value = Math.max(0, Math.min(HideWaypointCycle.MAX_BLOCKS, value));
			applyCycle(HideWaypointCycle.replaceAt(cycle, editingIndex, value, config.hideWaypointsDistanceThreshold));
		} catch (NumberFormatException ignored) {
		}
		editingIndex = -1;
		editingAnchor = 0;
		editingSelectionAll = false;
		editingMouseSelecting = false;
		super.setFocused(false);
	}

	private void cancelEdit() {
		editingIndex = -1;
		editingAnchor = 0;
		editingSelectionAll = false;
		editingMouseSelecting = false;
		super.setFocused(false);
	}

	private void cancelInteraction() {
		cancelEdit();
		deleteMenuOpen = false;
		draggingIndex = -1;
		dragMoved = false;
		dragTargetIndex = -1;
		deniedShakeIndex = -1;
		deniedShakeAtMs = 0L;
	}

	private boolean canDeleteBlock(int index) {
		return index > 0 && cycle != null && cycle.length > 2;
	}

	private void beginDeniedShake(int index) {
		deniedShakeIndex = index;
		deniedShakeAtMs = System.currentTimeMillis();
	}

	private int deniedShakeOffset(int index) {
		if (index != deniedShakeIndex || deniedShakeAtMs <= 0L) {
			return 0;
		}
		long elapsed = System.currentTimeMillis() - deniedShakeAtMs;
		if (elapsed >= DENIED_SHAKE_MS) {
			deniedShakeIndex = -1;
			deniedShakeAtMs = 0L;
			return 0;
		}
		double t = elapsed / (double)DENIED_SHAKE_MS;
		double amp = Math.max(0.0, 4.0 * (1.0 - t));
		return (int)Math.round(Math.sin(t * Math.PI * 6.0) * amp);
	}

	private void insertEditText(String text) {
		deleteSelectionIfAny();
		if (editingCaret < editingText.length()) {
			editingText = editingText.substring(0, editingCaret) + text + editingText.substring(editingCaret);
		} else {
			editingText += text;
		}
		editingCaret += text.length();
		editingAnchor = editingCaret;
	}

	private void stepEditValue(int delta) {
		try {
			int current = editingText.isBlank() ? 0 : Integer.parseInt(editingText.trim());
			current = Mth.clamp(current + delta, 0, HideWaypointCycle.MAX_BLOCKS);
			editingText = Integer.toString(current);
			editingCaret = editingText.length();
			editingSelectionAll = true;
		} catch (NumberFormatException ignored) {
		}
	}

	private void deleteEditCharBeforeCaret() {
		if (deleteSelectionIfAny()) {
			return;
		} else if (editingCaret > 0 && !editingText.isEmpty()) {
			editingText = editingText.substring(0, editingCaret - 1) + editingText.substring(editingCaret);
			editingCaret--;
			editingAnchor = editingCaret;
		}
	}

	private void deleteEditCharAtCaret() {
		if (deleteSelectionIfAny()) {
			return;
		} else if (editingCaret < editingText.length()) {
			editingText = editingText.substring(0, editingCaret) + editingText.substring(editingCaret + 1);
			editingAnchor = editingCaret;
		}
	}

	private boolean deleteSelectionIfAny() {
		if (!hasSelection()) {
			return false;
		}
		int start = selectionStart();
		int end = selectionEnd();
		editingText = editingText.substring(0, start) + editingText.substring(end);
		editingCaret = start;
		editingAnchor = start;
		editingSelectionAll = false;
		return true;
	}

	private boolean hasSelection() {
		return selectionEnd() > selectionStart();
	}

	private boolean selectionCollapsed() {
		return !hasSelection();
	}

	private int selectionStart() {
		int len = editingText != null ? editingText.length() : 0;
		if (editingSelectionAll) {
			return 0;
		}
		return Mth.clamp(Math.min(editingCaret, editingAnchor), 0, len);
	}

	private int selectionEnd() {
		int len = editingText != null ? editingText.length() : 0;
		if (editingSelectionAll) {
			return len;
		}
		return Mth.clamp(Math.max(editingCaret, editingAnchor), 0, len);
	}

	private boolean inlineEditContains(double mx, double my) {
		int[] rect = currentInlineEditRect();
		return mx >= rect[0] && mx <= rect[0] + rect[2] && my >= rect[1] && my <= rect[1] + rect[3];
	}

	private int inlineEditCaretForX(double mx) {
		Font font = Minecraft.getInstance().font;
		int[] rect = currentInlineEditRect();
		String raw = editingText != null ? editingText : "";
		int textX = rect[0] + Math.max(3, (rect[2] - font.width(raw + "m")) / 2);
		int best = 0;
		for (int i = 0; i <= raw.length(); i++) {
			int midpoint = textX + font.width(raw.substring(0, i));
			if (mx >= midpoint) {
				best = i;
			}
		}
		return Mth.clamp(best, 0, raw.length());
	}

	private int[] currentInlineEditRect() {
		Font font = Minecraft.getInstance().font;
		int index = Math.max(0, Math.min(editingIndex, blockX.length - 1));
		return inlineEditRect(font, blockX[index], blocksY, blockW[index]);
	}

	private int[] inlineEditRect(Font font, int blockLeft, int blockTop, int blockWidth) {
		String raw = editingText != null ? editingText : "";
		int bw = Mth.clamp(font.width(raw + "m") + 14, 44, Math.max(44, blockWidth - 12));
		int bh = 16;
		int bx = blockLeft + Math.max(0, (blockWidth - bw) / 2);
		int by = blockTop + Math.max(2, (BLOCK_H - bh) / 2);
		return new int[]{bx, by, bw, bh};
	}

	private void openDeleteMenu(int index) {
		deleteMenuOpen = true;
		deleteMenuIndex = index;
		deleteMenuX = Mth.clamp(blockX[index], getX() + 2, getX() + getWidth() - MENU_W - 2);
		deleteMenuY = Math.min(blocksY + BLOCK_H + 2, getY() + getHeight() - MENU_H - 2);
	}

	private int blockAt(double mx, double my) {
		if (my < blocksY || my > blocksY + BLOCK_H) {
			return -1;
		}
		for (int i = 0; i < blockX.length; i++) {
			if (mx >= blockX[i] && mx <= blockX[i] + blockW[i]) {
				return i;
			}
		}
		return -1;
	}

	private int insertionIndexFor(double mx) {
		int target = cycle.length - 1;
		for (int i = 1; i < cycle.length; i++) {
			int center = blockX[i] + blockW[i] / 2;
			if (mx < center) {
				target = i;
				break;
			}
		}
		return Math.max(1, Math.min(cycle.length - 1, target));
	}

    public boolean differsFromDefault() {
        return !java.util.Arrays.equals(currentCycle(), SettingsDefaults.CONFIG.hideWaypointCycleThresholds);
    }

    public void revertToDefault() {
        deleteMenuOpen = false;
        editingIndex = -1;
        draggingIndex = -1;
        applyCycle(SettingsDefaults.CONFIG.hideWaypointCycleThresholds.clone());
    }

	private int[] currentCycle() {
		if (config == null) {
			return new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL};
		}
		int[] normalized = HideWaypointCycle.normalize(config.hideWaypointCycleThresholds, config.hideWaypointsDistanceThreshold);
		if (config.hideWaypointCycleThresholds != normalized) {
			config.hideWaypointCycleThresholds = normalized;
		}
		return normalized;
	}

	private void applyCycle(int[] next) {
		if (config == null) {
			return;
		}
		config.hideWaypointCycleThresholds = HideWaypointCycle.normalize(next, config.hideWaypointsDistanceThreshold);
		config.hideWaypointsDistanceThreshold = HideWaypointCycle.highestWithin(config.hideWaypointCycleThresholds);
		cycle = config.hideWaypointCycleThresholds;
		refreshLayout();
		WaypointsClient.saveConfig();
	}

	private void refreshLayout() {
		int count = cycle != null ? cycle.length : 0;
		blockX = new int[count];
		blockW = new int[count];
		blocksY = getY() + 8;
		addY = blocksY;
		addX = getX() + getWidth() - BUTTON_W - EDGE_PAD;
		int repeatX = addX - INDICATOR_W - GAP;
		int startX = getX() + EDGE_PAD;
		int available = Math.max(80, repeatX - startX - GAP - Math.max(0, count - 1) * (INDICATOR_W + GAP));
		int bw = Mth.clamp(available / Math.max(1, count), 58, 118);
		for (int i = 0; i < count; i++) {
			blockX[i] = startX + i * (bw + INDICATOR_W + GAP);
			blockW[i] = bw;
		}
	}

	private int[] previewOrder() {
		int[] fallback = new int[cycle.length];
		for (int i = 0; i < fallback.length; i++) {
			fallback[i] = i;
		}
		if (!(draggingIndex > 0 && dragMoved && dragTargetIndex > 0)) {
			return fallback;
		}
		java.util.ArrayList<Integer> order = new java.util.ArrayList<>();
		for (int i = 0; i < cycle.length; i++) {
			if (i != draggingIndex) {
				order.add(i);
			}
		}
		int insert = Math.max(1, Math.min(order.size(), dragTargetIndex));
		order.add(insert, draggingIndex);
		int[] result = new int[order.size()];
		for (int i = 0; i < order.size(); i++) {
			result[i] = order.get(i);
		}
		return result;
	}

	private void renderDropSlot(GuiGraphics g, int slot) {
		if (slot <= 0 || slot >= blockX.length) {
			return;
		}
		int slotX = blockX[slot];
		int slotW = blockW[Math.min(draggingIndex, blockW.length - 1)];
		g.fill(slotX, blocksY, slotX + slotW, blocksY + BLOCK_H, 0x184C9AFF);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, slotX, blocksY, slotW, BLOCK_H, 0x704C9AFF);
	}

	private void renderArrowBetween(GuiGraphics g, Font font, int leftX, int leftW, int rightX) {
		String arrow = "\u2192";
		int arrowW = font.width(arrow);
		int arrowX = leftX + leftW + Math.max(0, (rightX - (leftX + leftW) - arrowW) / 2);
		g.drawString(font, Component.literal(arrow), arrowX, blocksY + 7, active ? 0xFFE8EDF3 : UiTheme.textSubtle(), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.literal("Hide waypoint cycle"));
	}
}
