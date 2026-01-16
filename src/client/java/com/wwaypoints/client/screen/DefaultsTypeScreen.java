package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;

public final class DefaultsTypeScreen extends Screen {
	public enum Kind {
		SINGLE_WAYPOINT("Single Waypoint Defaults"),
		CLUMP("Clump Defaults"),
		GROUP("Group Defaults");

		final String label;

		Kind(String label) {
			this.label = label;
		}
	}

	private final Screen parent;
	private final Kind kind;

	private CycleButton<Waypoint.DisplayMode> displayMode;
	private CycleButton<Waypoint.LabelType> labelType;
	private CycleButton<WwConfig.DefaultColorRule> colorRule;
	private EditBox fixedColor;
	private Button showDistance;
	private Button blockThroughWalls;
	private Button extraOptions;
	private Button clumpEditDefault;

	private AbstractSliderButton outlineOpacity;
	private AbstractSliderButton fillOpacity;
	private AbstractSliderButton outlineThickness;
	private AbstractSliderButton iconScale;

	public DefaultsTypeScreen(Screen parent, Kind kind) {
		super(Component.literal(kind != null ? kind.label : "Defaults"));
		this.parent = parent;
		this.kind = kind != null ? kind : Kind.SINGLE_WAYPOINT;
	}

	private WwConfig.TypeDefaults defaults() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return new WwConfig.TypeDefaults();
		}
		return switch (kind) {
			case SINGLE_WAYPOINT -> cfg.singleWaypointDefaults;
			case CLUMP -> cfg.clumpDefaults;
			case GROUP -> cfg.groupDefaults;
		};
	}

	@Override
	protected void init() {
		this.clearWidgets();
		WwConfig cfg = wWaypointsClient.getConfig();
		WwConfig.TypeDefaults d = defaults();

		int w = Math.min(this.width - 16, 420);
		int x = (this.width - w) / 2;
		int y = 34;
		int btnH = 20;
		int gap = 6;

		CycleButton.Builder<Waypoint.DisplayMode> dmBuilder = CycleButton.builder(v -> Component.literal(v.name()), d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH);
		dmBuilder.withValues(List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY, Waypoint.DisplayMode.HIDDEN));
		displayMode = dmBuilder.create(x, y, w, btnH, Component.literal("Display Mode"), (b, v) -> {
			d.displayMode = v;
			if ((v == Waypoint.DisplayMode.BOTH || v == Waypoint.DisplayMode.LABEL_ONLY) && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
				d.labelType = Waypoint.LabelType.INITIAL;
			}
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(displayMode);
		y += btnH + gap;

		CycleButton.Builder<Waypoint.LabelType> ltBuilder = CycleButton.builder(v -> Component.literal(v.name()), d.labelType != null ? d.labelType : Waypoint.LabelType.INITIAL);
		ltBuilder.withValues(List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL));
		labelType = ltBuilder.create(x, y, w, btnH, Component.literal("Label Type"), (b, v) -> {
			d.labelType = v;
			wWaypointsClient.saveConfig();
		});
		labelType.active = d.displayMode == Waypoint.DisplayMode.BOTH || d.displayMode == Waypoint.DisplayMode.LABEL_ONLY;
		addRenderableWidget(labelType);
		y += btnH + gap;

		CycleButton.Builder<WwConfig.DefaultColorRule> crBuilder = CycleButton.builder(v -> Component.literal(v.name()), d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM);
		crBuilder.withValues(List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM, WwConfig.DefaultColorRule.INHERIT));
		colorRule = crBuilder.create(x, y, w, btnH, Component.literal("Color Rule"), (b, v) -> {
			d.colorRule = v;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(colorRule);
		y += btnH + gap;

		fixedColor = new EditBox(this.font, x, y, w, btnH, Component.literal("Fixed color"));
		fixedColor.setHint(Component.literal("#RRGGBB"));
		fixedColor.setValue(String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 0xFFFFFF));
		fixedColor.setResponder(v -> {
			Integer rgb = parseRgb(v);
			if (rgb != null) {
				d.fixedColorRgb = rgb;
				wWaypointsClient.saveConfig();
			}
		});
		fixedColor.visible = d.colorRule == WwConfig.DefaultColorRule.FIXED;
		fixedColor.active = fixedColor.visible;
		addRenderableWidget(fixedColor);
		y += btnH + gap;

		showDistance = Button.builder(Component.literal(onOff("Show Distance", d.showDistance)), b -> {
			d.showDistance = !d.showDistance;
			b.setMessage(Component.literal(onOff("Show Distance", d.showDistance)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(showDistance);
		y += btnH + gap;

		blockThroughWalls = Button.builder(Component.literal(onOff("Block Through Walls", d.blockThroughWalls)), b -> {
			d.blockThroughWalls = !d.blockThroughWalls;
			b.setMessage(Component.literal(onOff("Block Through Walls", d.blockThroughWalls)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(blockThroughWalls);
		y += btnH + gap;

		if (kind == Kind.CLUMP) {
			boolean on = cfg != null && cfg.clumpEditDefault;
			clumpEditDefault = Button.builder(Component.literal(onOff("Edit clumps by default", on)), b -> {
				WwConfig c = wWaypointsClient.getConfig();
				c.clumpEditDefault = !c.clumpEditDefault;
				b.setMessage(Component.literal(onOff("Edit clumps by default", c.clumpEditDefault)));
				wWaypointsClient.saveConfig();
			}).bounds(x, y, w, btnH).build();
			addRenderableWidget(clumpEditDefault);
			y += btnH + gap;
		}

		extraOptions = Button.builder(Component.literal(onOff("Extra options", d.extraOptions)), b -> {
			d.extraOptions = !d.extraOptions;
			b.setMessage(Component.literal(onOff("Extra options", d.extraOptions)));
			wWaypointsClient.saveConfig();
			init();
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(extraOptions);
		y += btnH + gap;

		if (d.extraOptions) {
			outlineOpacity = new PercentSlider(x, y, w, btnH, () -> d.outlineOpacityPercent, v -> {
				d.outlineOpacityPercent = v;
				wWaypointsClient.saveConfig();
			}, v -> Component.literal("Outline Opacity: " + (v < 0 ? "Default" : (v + "%"))));
			addRenderableWidget(outlineOpacity);
			y += btnH + gap;

			fillOpacity = new PercentSlider(x, y, w, btnH, () -> d.fillOpacityPercent, v -> {
				d.fillOpacityPercent = v;
				wWaypointsClient.saveConfig();
			}, v -> Component.literal("Fill Opacity: " + (v < 0 ? "Default" : (v + "%"))));
			addRenderableWidget(fillOpacity);
			y += btnH + gap;

			outlineThickness = new RangedFloatSlider(x, y, w, btnH, () -> d.outlineThickness != null ? d.outlineThickness : Float.NaN, v -> {
				d.outlineThickness = v;
				wWaypointsClient.saveConfig();
			}, 0.0f, 10.0f, 0.5f, v -> Component.literal(Float.isNaN(v) ? "Outline Thickness: Default" : String.format(Locale.ROOT, "Outline Thickness: %.1f", v)));
			addRenderableWidget(outlineThickness);
			y += btnH + gap;

			iconScale = new RangedFloatSlider(x, y, w, btnH, () -> d.iconScale != null ? d.iconScale : Float.NaN, v -> {
				d.iconScale = v;
				wWaypointsClient.saveConfig();
			}, 0.5f, 4.0f, 0.1f, v -> Component.literal(Float.isNaN(v) ? "Label Scale: Default" : String.format(Locale.ROOT, "Label Scale: %.1f", v)));
			addRenderableWidget(iconScale);
			y += btnH + gap;
		}

		Button done = Button.builder(Component.literal("Done"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		}).bounds(x, this.height - 28, w, 20).build();
		addRenderableWidget(done);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		super.render(guiGraphics, mouseX, mouseY, partialTick);
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
		if (kind == Kind.GROUP && defaults().colorRule == WwConfig.DefaultColorRule.INHERIT) {
			guiGraphics.drawCenteredString(this.font, Component.literal("Note: group color cannot inherit; INHERIT behaves like FIXED when applying.").withStyle(ChatFormatting.GRAY), this.width / 2, 24, 0xFF8FA0B3);
		}
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}

	private static String onOff(String label, boolean on) {
		return label + ": " + (on ? "ON" : "OFF");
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

	private static final class PercentSlider extends AbstractSliderButton {
		private final java.util.function.IntSupplier getter;
		private final java.util.function.IntConsumer setter;
		private final java.util.function.IntFunction<Component> label;

		PercentSlider(int x, int y, int w, int h, java.util.function.IntSupplier getter, java.util.function.IntConsumer setter, java.util.function.IntFunction<Component> label) {
			super(x, y, w, h, Component.empty(), 0.0);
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
			v = Mth.clamp(v, 0, 100);
			if (setter != null) {
				setter.accept(v);
			}
			updateMessage();
		}
	}

	private static final class RangedFloatSlider extends AbstractSliderButton {
		private final java.util.function.Supplier<Float> getter;
		private final java.util.function.Consumer<Float> setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.Function<Float, Component> label;

		RangedFloatSlider(int x, int y, int w, int h, java.util.function.Supplier<Float> getter, java.util.function.Consumer<Float> setter, float min, float max, float step, java.util.function.Function<Float, Component> label) {
			super(x, y, w, h, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step;
			this.label = label;
			float v = getter != null ? getter.get() : Float.NaN;
			if (Float.isNaN(v)) {
				v = min;
			}
			this.value = (Mth.clamp(v, min, max) - min) / Math.max(0.000001f, (max - min));
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			float v = getter != null ? getter.get() : Float.NaN;
			if (label != null) {
				this.setMessage(label.apply(v));
			}
		}

		@Override
		protected void applyValue() {
			float v = (float) (min + this.value * (max - min));
			if (Float.isFinite(step) && step > 0.0f) {
				v = Math.round(v / step) * step;
			}
			v = Mth.clamp(v, min, max);
			if (setter != null) {
				setter.accept(v);
			}
			updateMessage();
		}
	}
}
