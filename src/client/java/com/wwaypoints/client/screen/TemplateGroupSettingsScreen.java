package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

public final class TemplateGroupSettingsScreen extends Screen {
	private static final int PANEL_W = 460;
	private static final int PANEL_H = 320;
	private static final int PAD = 10;

	private final Screen parent;
	private final String templateName;
	private final Runnable onClose;

	private WaypointTemplates.Group draft;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int pad;
	private int btnH;
	private int gap;
	private float screenScale = 1.0f;

	private GlassyButton iconButton;
	private GlassyButton collapsedIconButton;
	private GlassyButton collapsedToggle;
	private GlassyButton showDistanceOverride;

	public TemplateGroupSettingsScreen(Screen parent, String templateName, Runnable onClose) {
		super(Component.literal("Template Group Settings"));
		this.parent = parent;
		this.templateName = templateName;
		this.onClose = onClose;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		pad = PAD;
		btnH = 20;
		gap = 6;

		panelW = Math.min(PANEL_W, Math.max(260, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(220, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		WaypointTemplates.Template t = WaypointTemplates.getByName(templateName);
		if (t == null || t.group == null) {
			closeScreen();
			return;
		}
		draft = cloneGroup(t.group);

		int x = panelX + pad;
		int y = panelY + 34;
		int w = panelW - pad * 2;

		iconButton = new GlassyButton(x, y, w, btnH, Component.literal(iconLabel()), () -> openIconPicker(false));
		addRenderableWidget(iconButton);
		y += btnH + gap;

		collapsedIconButton = new GlassyButton(x, y, w, btnH, Component.literal(collapsedIconLabel()), () -> openIconPicker(true));
		addRenderableWidget(collapsedIconButton);
		y += btnH + gap;

		collapsedToggle = new GlassyButton(x, y, w, btnH, Component.literal(collapsedLabel()), this::toggleCollapsed);
		addRenderableWidget(collapsedToggle);
		y += btnH + gap + 6;

		showDistanceOverride = new GlassyButton(x, y, w, btnH, Component.literal(showDistanceLabel()), this::cycleShowDistanceOverride);
		addRenderableWidget(showDistanceOverride);
		y += btnH + gap;

		int sliderW = w - 66;
		int resetW = 60;

		AbstractSliderButton outlineOpacity = new PercentSlider(x, y, sliderW, btnH,
			() -> draft.outlineOpacityPercentOverride != null ? draft.outlineOpacityPercentOverride : 100,
			v -> draft.outlineOpacityPercentOverride = v,
			v -> Component.literal("Outline Opacity: " + v + "%")
		);
		addRenderableWidget(outlineOpacity);
		GlassyButton resetOutlineOpacity = new GlassyButton(x + sliderW + 6, y, resetW, btnH, Component.literal("Default"), () -> draft.outlineOpacityPercentOverride = null);
		addRenderableWidget(resetOutlineOpacity);
		y += btnH + gap;

		AbstractSliderButton fillOpacity = new PercentSlider(x, y, sliderW, btnH,
			() -> draft.fillOpacityPercentOverride != null ? draft.fillOpacityPercentOverride : 25,
			v -> draft.fillOpacityPercentOverride = v,
			v -> Component.literal("Fill Opacity: " + v + "%")
		);
		addRenderableWidget(fillOpacity);
		GlassyButton resetFillOpacity = new GlassyButton(x + sliderW + 6, y, resetW, btnH, Component.literal("Default"), () -> draft.fillOpacityPercentOverride = null);
		addRenderableWidget(resetFillOpacity);
		y += btnH + gap;

		AbstractSliderButton outlineThickness = new RangedFloatSlider(x, y, sliderW, btnH,
			() -> draft.outlineThicknessOverride != null ? draft.outlineThicknessOverride : 2.0f,
			v -> draft.outlineThicknessOverride = (float) v,
			0.0f,
			10.0f,
			0.5f,
			v -> Component.literal(String.format(Locale.ROOT, "Outline Thickness: %.1f", v))
		);
		addRenderableWidget(outlineThickness);
		GlassyButton resetThickness = new GlassyButton(x + sliderW + 6, y, resetW, btnH, Component.literal("Default"), () -> draft.outlineThicknessOverride = null);
		addRenderableWidget(resetThickness);
		y += btnH + gap;

		AbstractSliderButton iconScale = new RangedFloatSlider(x, y, sliderW, btnH,
			() -> draft.iconScaleOverride != null ? draft.iconScaleOverride : 1.0f,
			v -> draft.iconScaleOverride = (float) v,
			0.50f,
			4.00f,
			0.05f,
			v -> Component.literal(String.format(Locale.ROOT, "Icon Scale: %.2f", v)),
			true
		);
		addRenderableWidget(iconScale);
		GlassyButton resetScale = new GlassyButton(x + sliderW + 6, y, resetW, btnH, Component.literal("Default"), () -> draft.iconScaleOverride = null);
		addRenderableWidget(resetScale);

		int bottomY = panelY + panelH - pad - btnH;
		GlassyButton cancel = new GlassyButton(panelX + panelW - pad - 150, bottomY, 70, btnH, Component.literal("Cancel"), this::closeScreen);
		addRenderableWidget(cancel);

		GlassyButton apply = new GlassyButton(panelX + panelW - pad - 70, bottomY, 70, btnH, Component.literal("Apply"), this::applyAndClose, false, GlassyButton.Style.PRIMARY);
		addRenderableWidget(apply);
	}

	private void toggleCollapsed() {
		if (draft == null) {
			return;
		}
		draft.collapsed = !draft.collapsed;
		if (collapsedToggle != null) {
			collapsedToggle.setMessage(Component.literal(collapsedLabel()));
		}
	}

	private void cycleShowDistanceOverride() {
		if (draft == null) {
			return;
		}
		if (draft.showDistanceOverride == null) {
			draft.showDistanceOverride = Boolean.TRUE;
		} else if (Boolean.TRUE.equals(draft.showDistanceOverride)) {
			draft.showDistanceOverride = Boolean.FALSE;
		} else {
			draft.showDistanceOverride = null;
		}
		if (showDistanceOverride != null) {
			showDistanceOverride.setMessage(Component.literal(showDistanceLabel()));
		}
	}

	private void openIconPicker(boolean collapsed) {
		if (this.minecraft == null) return;
		this.minecraft.setScreen(new IconPickerScreen(this, id -> {
			if (collapsed) {
				draft.collapsedIconId = id;
				if (collapsedIconButton != null) collapsedIconButton.setMessage(Component.literal(collapsedIconLabel()));
			} else {
				draft.iconId = id;
				if (iconButton != null) iconButton.setMessage(Component.literal(iconLabel()));
			}
		}, false, null));
	}

	private void applyAndClose() {
		WaypointTemplates.updateGroupSettings(templateName, cloneGroup(draft));
		if (onClose != null) {
			onClose.run();
		}
		closeScreen();
	}

	private String iconLabel() {
		String iconId = draft != null && draft.iconId != null ? draft.iconId : "minecraft:grass_block";
		return "Icon: " + WaypointIcons.displayName(iconId);
	}

	private String collapsedIconLabel() {
		String iconId = draft != null && draft.collapsedIconId != null ? draft.collapsedIconId : (draft != null ? draft.iconId : null);
		if (iconId == null || iconId.isBlank()) iconId = "minecraft:grass_block";
		return "Collapsed Icon: " + WaypointIcons.displayName(iconId);
	}

	private String collapsedLabel() {
		return "Collapsed: " + (draft != null && draft.collapsed ? "ON" : "OFF");
	}

	private String showDistanceLabel() {
		String v = draft != null
			? (draft.showDistanceOverride == null ? "Default" : (draft.showDistanceOverride ? "ON" : "OFF"))
			: "Default";
		return "Show Distance Override: " + v;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, GlassyTheme.OVERLAY_DIM);
		int w = panelW > 0 ? panelW : PANEL_W;
		int h = panelH > 0 ? panelH : PANEL_H;
		guiGraphics.fill(panelX - 6, panelY - 6, panelX + w + 6, panelY + h + 6, 0x30000000);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + h, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(panelX, panelY, w, h, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + 24, GlassyTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + w / 2, panelY + 8, GlassyTheme.TEXT);
		super.render(guiGraphics, mx, my, delta);
		guiGraphics.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseDragged(event, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return super.mouseScrolled(mouseX / screenScale, mouseY / screenScale, deltaX, deltaY);
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			mc.setScreen(parent);
		}
	}

	private static WaypointTemplates.Group cloneGroup(WaypointTemplates.Group g) {
		WaypointTemplates.Group out = new WaypointTemplates.Group();
		out.colorRgb = g.colorRgb;
		out.hueDeg = g.hueDeg;
		out.saturation = g.saturation;
		out.value = g.value;
		out.iconId = g.iconId;
		out.collapsedIconId = g.collapsedIconId;
		out.collapsed = g.collapsed;
		out.labelType = g.labelType;
		out.iconLabelMode = g.iconLabelMode;
		out.locked = g.locked;
		out.renderThroughWallsOverride = g.renderThroughWallsOverride;
		out.outlineOpacityPercentOverride = g.outlineOpacityPercentOverride;
		out.fillOpacityPercentOverride = g.fillOpacityPercentOverride;
		out.outlineThicknessOverride = g.outlineThicknessOverride;
		out.iconScaleOverride = g.iconScaleOverride;
		out.showDistanceOverride = g.showDistanceOverride;
		return out;
	}

	private static final class PercentSlider extends AbstractSliderButton {
		private final java.util.function.IntSupplier getter;
		private final java.util.function.IntConsumer setter;
		private final java.util.function.IntFunction<Component> label;

		private PercentSlider(int x, int y, int width, int height, java.util.function.IntSupplier getter, java.util.function.IntConsumer setter, java.util.function.IntFunction<Component> label) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.label = label;
			refresh();
		}

		private void refresh() {
			int v = Mth.clamp(getter.getAsInt(), 0, 100);
			this.value = v / 100.0;
			this.setMessage(label.apply(v));
		}

		@Override
		protected void updateMessage() {
			int v = (int) Math.round(this.value * 100.0);
			this.setMessage(label.apply(v));
		}

		@Override
		protected void applyValue() {
			int v = (int) Math.round(this.value * 100.0);
			setter.accept(Mth.clamp(v, 0, 100));
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				int initial = Mth.clamp(getter.getAsInt(), 0, 100);
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Percent"),
					Integer.toString(initial),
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
							v = Mth.clamp(v, 0, 100);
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

	private static final class RangedFloatSlider extends AbstractSliderButton {
		private final java.util.function.DoubleSupplier getter;
		private final java.util.function.DoubleConsumer setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.DoubleFunction<Component> label;
		private final boolean allowTypedOutsideRange;

		private RangedFloatSlider(int x, int y, int width, int height, java.util.function.DoubleSupplier getter, java.util.function.DoubleConsumer setter, float min, float max, float step, java.util.function.DoubleFunction<Component> label) {
			this(x, y, width, height, getter, setter, min, max, step, label, false);
		}

		private RangedFloatSlider(int x, int y, int width, int height, java.util.function.DoubleSupplier getter, java.util.function.DoubleConsumer setter, float min, float max, float step, java.util.function.DoubleFunction<Component> label, boolean allowTypedOutsideRange) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step;
			this.label = label;
			this.allowTypedOutsideRange = allowTypedOutsideRange;
			refresh();
		}

		private void refresh() {
			double got = getter.getAsDouble();
			double knob = Mth.clamp(got, min, max);
			this.value = (knob - min) / Math.max(1e-6, (max - min));
			this.setMessage(label.apply(got));
		}

		@Override
		protected void updateMessage() {
			refresh();
		}

		@Override
		protected void applyValue() {
			double raw = min + this.value * (max - min);
			double snapped = step > 0.0f ? (Math.round(raw / step) * step) : raw;
			double v = Mth.clamp(snapped, min, max);
			setter.accept(v);
			refresh();
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				double got = getter.getAsDouble();
				String initial = Double.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					initial,
					NumericInputScreen.floatFilter(),
					allowTypedOutsideRange ? null : (s -> {
						try {
							double v = Double.parseDouble(s);
							if (!Double.isFinite(v)) {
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
							double raw = Double.parseDouble(s);
							if (!Double.isFinite(raw)) {
								return "Invalid number.";
							}
							double next;
							if (allowTypedOutsideRange) {
								next = raw;
							} else {
								double stepped = step > 0.0f ? (Math.round(raw / step) * step) : raw;
								next = Mth.clamp(stepped, min, max);
							}
							setter.accept(next);
							refresh();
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
}
