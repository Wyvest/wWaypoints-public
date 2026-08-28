package com.wwaypoints.client.screen;

import java.util.Locale;
import java.util.function.*;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.util.Mth;

final class StylistPercentSlider extends com.wwaypoints.client.compat.CompatSliderButton {
		private final IntConsumer setter;
		private final IntFunction<Component> label;

	StylistPercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label) {
			super(x, y, width, height, label.apply(UiSliderUtil.clampPercent(getter.getAsInt())), UiSliderUtil.clampPercent(getter.getAsInt()) / 100.0);
			this.setter = setter;
			this.label = label;
		}

		@Override
		protected void updateMessage() {
			int pct = (int) Math.round(this.value * 100.0);
			this.setMessage(label.apply(UiSliderUtil.clampPercent(pct)));
		}

		@Override
		protected void applyValue() {
			int pct = (int) Math.round(this.value * 100.0);
			setter.accept(UiSliderUtil.clampPercent(pct));
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			updateMessage();
			UiSliderUtil.renderSlider(
				guiGraphics, mouseX, mouseY, getX(), getY(), getWidth(), getHeight(),
				this.value, Double.NaN, getMessage(), active, isHovered
			);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				net.minecraft.client.gui.screens.Screen parent = com.wwaypoints.client.compat.ClientScreenCompat.screen(mc);
				int initial = UiSliderUtil.clampPercent((int) Math.round(this.value * 100.0));
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Percent"),
					Integer.toString(initial),
					Integer.toString(initial),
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
							v = UiSliderUtil.clampPercent(v);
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
			return super.mouseClicked(event, doubleClick);
		}
	}
final class WaypointScaleExponentSlider extends com.wwaypoints.client.compat.CompatSliderButton {
		private final java.util.function.DoubleSupplier getter;
		private final java.util.function.DoubleConsumer setter;

		private WaypointScaleExponentSlider(
			int x,
			int y,
			int width,
			int height,
			java.util.function.DoubleSupplier getter,
			java.util.function.DoubleConsumer setter
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			refreshFromConfig();
		}

		void refreshFromConfig() {
			double exp = getter.getAsDouble();
			if (exp <= 0.0) {
				exp = WaypointScaleExponentMath.UI_MIN;
			}
			this.value = WaypointScaleExponentMath.exponentToSlider(exp);
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			double exp = WaypointScaleExponentMath.sliderToExponent(this.value);
			int curve = (int) Math.round(exp * 100.0);
			String msg = "Waypoint Scale Exponent: " + WaypointScaleExponentMath.formatForUi(exp) + " (Curve: " + curve + ")";
			this.setMessage(Component.literal(msg));
		}

		@Override
		protected void applyValue() {
			double exp = WaypointScaleExponentMath.sliderToExponent(this.value);
			setter.accept(exp);
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			updateMessage();
			UiSliderUtil.renderSlider(
				guiGraphics, mouseX, mouseY, getX(), getY(), getWidth(), getHeight(),
				this.value, Double.NaN, getMessage(), active, isHovered
			);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				net.minecraft.client.gui.screens.Screen parent = com.wwaypoints.client.compat.ClientScreenCompat.screen(mc);
				double got = getter.getAsDouble();
				if (!Double.isFinite(got) || got <= 0.0) {
					got = WaypointScaleExponentMath.UI_MIN;
				}
				String initial = WaypointScaleExponentMath.formatForUi(got);
				String def = WaypointScaleExponentMath.formatForUi(0.10);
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
							if (v < WaypointScaleExponentMath.UI_MIN || v > WaypointScaleExponentMath.UI_MAX) {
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
							setter.accept(WaypointScaleExponentMath.clampExponent(v));
							refreshFromConfig();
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

final class StylistRangedFloatSlider extends com.wwaypoints.client.compat.CompatSliderButton {
		private final java.util.function.Supplier<Float> getter;
		private final java.util.function.Consumer<Float> setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.Function<Float, Component> label;
		private final boolean allowTypedOutsideRange;

	StylistRangedFloatSlider(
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
			this(x, y, width, height, getter, setter, min, max, step, label, false);
		}

	StylistRangedFloatSlider(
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
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			float got = getter != null ? getter.get() : Float.NaN;
			float knob = Float.isFinite(got) ? Mth.clamp(got, min, max) : min;
			this.value = (knob - min) / Math.max(0.0001f, (max - min));
			this.setMessage(label.apply(got));
		}

		@Override
		protected void applyValue() {
			float raw = (float) (min + (max - min) * this.value);
			float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
			float clamped = Mth.clamp(stepped, min, max);
			setter.accept(clamped);
			updateMessage();
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			updateMessage();
			UiSliderUtil.renderSlider(
				guiGraphics, mouseX, mouseY, getX(), getY(), getWidth(), getHeight(),
				this.value, Double.NaN, getMessage(), active, isHovered
			);
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				net.minecraft.client.gui.screens.Screen parent = com.wwaypoints.client.compat.ClientScreenCompat.screen(mc);
				float got = getter != null ? getter.get() : Float.NaN;
				String initial = Float.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					initial,
					initial,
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
							float raw = Float.parseFloat(s);
							if (!Float.isFinite(raw)) {
								return "Invalid number.";
							}
							float next;
							if (allowTypedOutsideRange) {
								next = raw;
							} else {
								float stepped = step <= 0.0f ? raw : Math.round(raw / step) * step;
								next = Mth.clamp(stepped, min, max);
							}
							setter.accept(next);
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
