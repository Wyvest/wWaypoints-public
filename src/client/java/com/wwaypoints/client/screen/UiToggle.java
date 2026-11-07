package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class UiToggle extends com.wwaypoints.client.compat.CompatAbstractWidget implements DefaultSetting {
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;
	private float anim = Float.NaN;

	public UiToggle(int x, int y, int w, int h, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, w, h, Component.empty());
		this.getter = getter;
		this.setter = setter;
	}

	private boolean value() {
		return getter != null && getter.getAsBoolean();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (setter != null) {
				setter.accept(!value());
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (UiKeyActivation.canActivate(this, event)) {
			if (setter != null) setter.accept(!value());
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		boolean on = value();
		float target = on ? 1.0f : 0.0f;
		if (!Float.isFinite(anim)) {
			anim = target;
		} else if (!UiAnimations.enabled()) {
			anim = target;
		} else {
			float speed = (isHovered && active) ? 0.35f : 0.22f;
			anim = Mth.lerp(speed, anim, target);
		}

		int trackOff = active ? UiTheme.CONTROL_BG : UiTheme.CONTROL_BG_DISABLED;
		int trackOn = active ? 0xCC4C9AFF : 0x805D7188;
		int track = lerpArgb(trackOff, trackOn, anim);

		int border = (isHovered || isFocused()) && active ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER;
		int knob = active ? (on ? 0xFFEAF4FF : 0xFFE6E6E6) : 0xFF9AA6B2;

		guiGraphics.fill(x, y, x + w, y + h, track);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, border);

		int knobSize = knobSize(h);
		int knobX = (int) Math.round(Mth.lerp(anim, x + 3, x + w - knobSize - 3));
		int knobY = y + (h - knobSize) / 2;
		guiGraphics.fill(knobX, knobY, knobX + knobSize, knobY + knobSize, knob);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, knobX, knobY, knobSize, knobSize, 0x60FFFFFF);
	}

    static int knobSize(int height) {
        return Math.max(8, height - 6);
    }

	private static int lerpArgb(int a, int b, float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		int aa = (a >>> 24) & 0xFF;
		int ar = (a >> 16) & 0xFF;
		int ag = (a >> 8) & 0xFF;
		int ab = a & 0xFF;
		int ba = (b >>> 24) & 0xFF;
		int br = (b >> 16) & 0xFF;
		int bg = (b >> 8) & 0xFF;
		int bb = b & 0xFF;
		int alpha = (int) Math.round(Mth.lerp(t, aa, ba));
		int r = (int) Math.round(Mth.lerp(t, ar, br));
		int g = (int) Math.round(Mth.lerp(t, ag, bg));
		int bl = (int) Math.round(Mth.lerp(t, ab, bb));
		return (alpha << 24) | (r << 16) | (g << 8) | bl;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
		narrationElementOutput.add(NarratedElementType.TITLE, Component.literal(value() ? "Enabled" : "Disabled"));
	}
    public boolean hasDefault() { return getter instanceof SettingsDefaults.Toggle; }
    public boolean differsFromDefault() {
        return getter instanceof SettingsDefaults.Toggle setting && setting.stored().getAsBoolean() != setting.defaultValue();
    }
    public void revertToDefault() {
        if (getter instanceof SettingsDefaults.Toggle setting && setter != null) setter.accept(setting.defaultValue());
    }
}
