package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class UiButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	public enum Style {
		DEFAULT,
		PRIMARY,
		MEMBERSHIP,
		DANGER
	}

	private final Runnable onPress;
	private final boolean strong;
	private final Style style;
	private Identifier leadingIcon;
	private boolean pressedVisual;
	private boolean sharingAction;

	public UiButton(int x, int y, int w, int h, Component message, Runnable onPress) {
		this(x, y, w, h, message, onPress, false);
	}

	public UiButton(int x, int y, int w, int h, Component message, Runnable onPress, boolean strong) {
		this(x, y, w, h, message, onPress, strong, Style.DEFAULT);
	}

	public UiButton(int x, int y, int w, int h, Component message, Runnable onPress, boolean strong, Style style) {
		super(x, y, w, h, message != null ? message : Component.empty());
		this.onPress = onPress;
		this.strong = strong;
		this.style = style != null ? style : Style.DEFAULT;
	}

	public UiButton withLeadingIcon(Identifier icon) {
		this.leadingIcon = icon;
		return this;
	}

	/** Sharing actions must also reject input between a cutoff and the next frame. */
	public UiButton withSharingGate() { sharingAction = true; return this; }
	UiButton withSharingGate(boolean guarded) { sharingAction = guarded; return this; }

	boolean sharingBlocked() {
		return sharingAction && com.wwaypoints.client.sharing.SharingAvailability.outdated();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (sharingBlocked()) { active = false; return false; }
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onPress != null) {
				onPress.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (sharingBlocked()) { active = false; return false; }
		if (UiKeyActivation.canActivate(this, event)) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.keyPressed(event);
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
		if (sharingBlocked()) active = false;
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		int bg;
		int border;
		if (!active) {
			bg = disabledBg();
			border = disabledBorder();
		} else if (pressedVisual && isHovered) {
			bg = styleBgPressed();
			border = styleBorderHover();
		} else if (isHovered || isFocused()) {
			bg = styleBgHover();
			border = styleBorderHover();
		} else {
			bg = styleBg();
			border = styleBorder();
		}

		UiRenderUtil.renderControl(guiGraphics, x, y, w, h, bg, border);
		// Subtle highlight to avoid the "thin outlined box" look.
		if (!UiTheme.followsOneClient()) guiGraphics.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
		if (pressedVisual && isHovered) {
			guiGraphics.hLine(x + 1, x + w - 2, y + 1, 0x24000000);
			guiGraphics.vLine(x + 1, y + 1, y + h - 2, 0x24000000);
		}

		Component msg = getMessage();
		if (msg == null) {
			return;
		}

		var font = net.minecraft.client.Minecraft.getInstance().font;
		int iconSize = leadingIcon != null ? 16 : 0;
		int iconGap = leadingIcon != null ? 4 : 0;
		int maxW = Math.max(0, w - 12 - iconSize - iconGap);
		String rawLabel = msg.getString();
		boolean onOffToggle = "ON".equals(rawLabel) || "OFF".equals(rawLabel);
		int textY = y + Math.max(0, (h - font.lineHeight) / 2) + (onOffToggle ? 4 : 2);
		int normalText = style == Style.DEFAULT ? UiTheme.themedColor(0xFFFFFFFF, UiTheme.text()) : 0xFFFFFFFF;
		int baseColor = active ? normalText : disabledText();
		if (font.width(msg) <= maxW && leadingIcon == null) {
			if (UiTheme.followsOneClient()) {
				guiGraphics.drawString(font, msg, x + w / 2 - font.width(msg) / 2, textY, baseColor, false);
			} else {
				guiGraphics.drawCenteredString(font, msg, x + w / 2, textY, baseColor);
			}
			return;
		}

		String s = msg.getString();
		String ellipsis = "…";
		if (font.width(s) > maxW && maxW > font.width(ellipsis)) {
			s = font.plainSubstrByWidth(s, maxW - font.width(ellipsis)) + ellipsis;
		}
		int totalWidth = iconSize + iconGap + font.width(s);
		int contentX = x + Math.max(5, (w - totalWidth) / 2);
		if (leadingIcon != null) {
			com.wwaypoints.client.compat.GuiCompat.blit(
				guiGraphics, leadingIcon, contentX, y + (h - iconSize) / 2,
				0.0F, 0.0F, iconSize, iconSize, 16, 16, baseColor
			);
			contentX += iconSize + iconGap;
		}
		guiGraphics.drawString(font, Component.literal(s), contentX, textY, baseColor, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		narrationElementOutput.add(NarratedElementType.TITLE, getMessage());
	}

	private int styleBg() {
		return switch (style) {
			case MEMBERSHIP -> 0xFFAD483D;
			case PRIMARY -> strong ? 0x7A2F4A72 : 0x60304058;
			case DANGER -> strong ? 0x7A3A2020 : 0x60382020;
			default -> strong ? UiTheme.controlBgStrong() : UiTheme.controlBg();
		};
	}

	private int styleBgHover() {
		return switch (style) {
			case MEMBERSHIP -> 0xFFC45B4B;
			case PRIMARY -> strong ? 0x8C3A5A86 : 0x703A4A72;
			case DANGER -> strong ? 0x8C4A2424 : 0x70402020;
			default -> strong ? UiTheme.controlBgStrongHover() : UiTheme.controlBgHover();
		};
	}

	private int styleBgPressed() {
		return switch (style) {
			case MEMBERSHIP -> 0xFF963D34;
			case PRIMARY -> strong ? 0x9A41648F : 0x80406078;
			case DANGER -> strong ? 0x9A5A2A2A : 0x804A2424;
			default -> strong ? UiTheme.controlBgStrongPressed() : UiTheme.themedColor(0x60202020, UiTheme.controlBgStrongPressed());
		};
	}

	private int styleBorder() {
		return switch (style) {
			case MEMBERSHIP -> 0xFFED9378;
			case PRIMARY -> 0x4069B0FF;
			case DANGER -> 0x40FF6B6B;
			default -> strong ? 0x45FFFFFF : UiTheme.controlBorder();
		};
	}

	private int styleBorderHover() {
		return switch (style) {
			case MEMBERSHIP -> 0xFFFFB49A;
			case PRIMARY -> 0x8069B0FF;
			case DANGER -> 0x80FF6B6B;
			default -> strong ? 0x70FFFFFF : UiTheme.controlBorderHover();
		};
	}

	private int disabledBg() {
		return style == Style.DANGER ? 0x40382D2D : UiTheme.controlBgDisabled();
	}

	private int disabledBorder() {
		return switch (style) {
			case DANGER -> 0x507A5555;
			default -> strong ? UiTheme.controlBorderStrong() : UiTheme.controlBorder();
		};
	}

	private int disabledText() {
		return style == Style.DANGER ? 0xFF9C7A7A : UiTheme.textSubtle();
	}
}
