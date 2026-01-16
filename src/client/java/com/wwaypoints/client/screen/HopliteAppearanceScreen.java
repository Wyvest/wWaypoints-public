package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class HopliteAppearanceScreen extends Screen {
	public enum Kind {
		SUPPLY_DROP("Auto Supply Drop Appearance"),
		AUTO_PICK("Auto Pick Appearance");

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
	private Button iconButton;
	private Button showDistance;
	private Button blockThroughWalls;

	public HopliteAppearanceScreen(Screen parent, Kind kind) {
		super(Component.literal(kind != null ? kind.label : "Hoplite Appearance"));
		this.parent = parent;
		this.kind = kind != null ? kind : Kind.SUPPLY_DROP;
	}

	private WwConfig.HopliteAppearance appearance() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return new WwConfig.HopliteAppearance();
		}
		return kind == Kind.AUTO_PICK ? cfg.hopliteAutoPickAppearance : cfg.hopliteSupplyDropAppearance;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		WwConfig cfg = wWaypointsClient.getConfig();
		WwConfig.HopliteAppearance a = appearance();

		int w = Math.min(this.width - 16, 420);
		int x = (this.width - w) / 2;
		int y = 34;
		int btnH = 20;
		int gap = 6;

		CycleButton.Builder<Waypoint.DisplayMode> dmBuilder = CycleButton.builder(v -> Component.literal(v.name()), a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.BOTH);
		dmBuilder.withValues(List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY, Waypoint.DisplayMode.HIDDEN));
		displayMode = dmBuilder.create(x, y, w, btnH, Component.literal("Display Mode"), (b, v) -> {
			a.displayMode = v;
			if ((v == Waypoint.DisplayMode.BOTH || v == Waypoint.DisplayMode.LABEL_ONLY) && (a.labelType == null || a.labelType == Waypoint.LabelType.NONE)) {
				a.labelType = Waypoint.LabelType.INITIAL;
			}
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(displayMode);
		y += btnH + gap;

		CycleButton.Builder<Waypoint.LabelType> ltBuilder = CycleButton.builder(v -> Component.literal(v.name()), a.labelType != null ? a.labelType : Waypoint.LabelType.INITIAL);
		ltBuilder.withValues(List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL));
		labelType = ltBuilder.create(x, y, w, btnH, Component.literal("Label Type"), (b, v) -> {
			a.labelType = v;
			wWaypointsClient.saveConfig();
			init();
		});
		labelType.active = a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.LABEL_ONLY;
		addRenderableWidget(labelType);
		y += btnH + gap;

		iconButton = Button.builder(Component.literal("Icon: " + (a.iconId != null ? a.iconId : "")), b -> {
			if (this.minecraft == null) return;
			this.minecraft.setScreen(new IconPickerScreen(this, id -> {
				WwConfig.HopliteAppearance ap = appearance();
				ap.iconId = id;
				wWaypointsClient.saveConfig();
				this.minecraft.setScreen(this);
			}, true, null));
		}).bounds(x, y, w, btnH).build();
		boolean showIcon = (a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.LABEL_ONLY) && a.labelType == Waypoint.LabelType.ICON;
		iconButton.visible = showIcon;
		iconButton.active = showIcon;
		addRenderableWidget(iconButton);
		y += btnH + gap;

		CycleButton.Builder<WwConfig.DefaultColorRule> crBuilder = CycleButton.builder(v -> Component.literal(v.name()), a.colorRule != null ? a.colorRule : WwConfig.DefaultColorRule.FIXED);
		crBuilder.withValues(List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM, WwConfig.DefaultColorRule.INHERIT));
		colorRule = crBuilder.create(x, y, w, btnH, Component.literal("Color Rule"), (b, v) -> {
			a.colorRule = v;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(colorRule);
		y += btnH + gap;

		fixedColor = new EditBox(this.font, x, y, w, btnH, Component.literal("Fixed color"));
		fixedColor.setHint(Component.literal("#RRGGBB"));
		fixedColor.setValue(String.format(Locale.ROOT, "#%06X", a.fixedColorRgb & 0xFFFFFF));
		fixedColor.setResponder(v -> {
			Integer rgb = parseRgb(v);
			if (rgb != null) {
				a.fixedColorRgb = rgb;
				wWaypointsClient.saveConfig();
			}
		});
		fixedColor.visible = a.colorRule == WwConfig.DefaultColorRule.FIXED;
		fixedColor.active = fixedColor.visible;
		addRenderableWidget(fixedColor);
		y += btnH + gap;

		showDistance = Button.builder(Component.literal(onOff("Show Distance", a.showDistance)), b -> {
			a.showDistance = !a.showDistance;
			b.setMessage(Component.literal(onOff("Show Distance", a.showDistance)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		showDistance.active = a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.LABEL_ONLY;
		addRenderableWidget(showDistance);
		y += btnH + gap;

		blockThroughWalls = Button.builder(Component.literal(onOff("Block Through Walls", a.blockThroughWalls)), b -> {
			a.blockThroughWalls = !a.blockThroughWalls;
			b.setMessage(Component.literal(onOff("Block Through Walls", a.blockThroughWalls)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		blockThroughWalls.active = a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.BLOCK_ONLY;
		addRenderableWidget(blockThroughWalls);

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
}
