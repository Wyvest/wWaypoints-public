package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

@Environment(EnvType.CLIENT)
final class WaypointScaleExponentSlider extends AbstractSliderButton {
	private static final double UI_MIN = 0.01;
	private static final double UI_MAX = 0.6;
	private static final double LN_MIN = Math.log(0.01);
	private static final double LN_RANGE = Math.log(0.6) - LN_MIN;
	private final DoubleSupplier getter;
	private final DoubleConsumer setter;
	private double animValue;
	private final double defaultValue01;
	private final double defaultExponent;

	WaypointScaleExponentSlider(int x, int y, int width, int height, DoubleSupplier getter, DoubleConsumer setter, double defaultExponent) {
		super(x, y, width, height, Component.empty(), 0.0);
		this.getter = getter;
		this.setter = setter;
		this.defaultExponent = defaultExponent;
		this.refreshFromConfig();
		this.animValue = this.value;
		this.defaultValue01 = exponentToSlider(defaultExponent);
	}

	void refreshFromConfig() {
		double exp = this.getter != null ? this.getter.getAsDouble() : UI_MIN;
		if (exp <= 0.0) {
			exp = UI_MIN;
		}

		this.value = exponentToSlider(exp);
		this.updateMessage();
	}

	protected void updateMessage() {
		double exp = sliderToExponent(this.value);
		this.setMessage(Component.literal(formatExponentForUi(exp)));
	}

	protected void applyValue() {
		double exp = sliderToExponent(this.value);
		if (this.setter != null) {
			this.setter.accept(exp);
		}
	}

	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		double speed = this.isHovered ? 0.55 : 0.3;
		this.animValue = Mth.lerp(speed, this.animValue, this.value);
		SettingsScreen.renderUiSlider(
			guiGraphics,
			mouseX,
			mouseY,
			this.getX(),
			this.getY(),
			this.getWidth(),
			this.getHeight(),
			this.animValue,
			this.defaultValue01,
			this.getMessage(),
			this.active,
			this.isHovered
		);
	}

	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null) {
				return true;
			}
			Screen parent = mc.screen;
			double got = this.getter != null ? this.getter.getAsDouble() : UI_MIN;
			if (!Double.isFinite(got) || got <= 0.0) {
				got = UI_MIN;
			}

			String initial = formatExponentForUi(got);
			String def = formatExponentForUi(this.defaultExponent);
			mc.setScreen(
				new NumericInputScreen(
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
							return !(v < UI_MIN) && !(v > UI_MAX) ? null : "Value outside allowed range.";
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					},
					s -> {
						try {
							double v = Double.parseDouble(s);
							if (Double.isFinite(v) && !(v <= 0.0)) {
								double clamped = Mth.clamp(v, UI_MIN, UI_MAX);
								if (this.setter != null) {
									this.setter.accept(clamped);
								}

								this.refreshFromConfig();
								this.animValue = this.value;
								return null;
							}
							return "Enter a positive number.";
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				)
			);
			return true;
		}
		if (event != null
			&& this.active
			&& this.visible
			&& event.button() == 0
			&& this.isMouseOver(event.x(), event.y())
			&& SettingsScreen.isShiftDown()) {
			this.value = this.defaultValue01;
			this.applyValue();
			this.updateMessage();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null && this.active && this.visible && event.button() == 0 && SettingsScreen.isShiftDown()) {
			this.value = this.defaultValue01;
			this.applyValue();
			this.updateMessage();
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

		while (i > 0 && raw.charAt(i - 1) == '0') {
			i--;
		}

		if (i > 0 && raw.charAt(i - 1) == '.') {
			i--;
		}

		return raw.substring(0, Math.max(1, i));
	}
}
