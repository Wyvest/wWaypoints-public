package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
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

	private record Section(int y, String label) {}

	private CycleButton<Waypoint.DisplayMode> displayMode;
	private CycleButton<Waypoint.LabelType> labelType;
	private CycleButton<WwConfig.DefaultColorRule> colorRule;
	private ColorSwatchButton fixedColorSwatch;
	private EditBox fixedColorHex;
	private Button iconButton;
	private Button showDistance;
	private Button blockThroughWalls;

	private final List<Section> sections = new ArrayList<>();

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private float screenScale = 1.0f;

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
		sections.clear();
		WwConfig.HopliteAppearance a = appearance();

		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		int pad = 10;
		int btnH = 20;
		int gap = 6;
		int sectionGap = 10;

		panelW = Math.min(440, Math.max(260, this.width - 24));
		panelH = Math.min(320, Math.max(220, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int x = panelX + pad;
		int w = panelW - pad * 2;
		int y = panelY + 34;

		sections.add(new Section(y - 12, "Display"));
		CycleButton.Builder<Waypoint.DisplayMode> dmBuilder = CycleButton.builder(v -> Component.literal(switch (v) {
			case BOTH -> "Both";
			case LABEL_ONLY -> "Label only";
			case BLOCK_ONLY -> "Block only";
			case HIDDEN -> "Hidden";
		}), a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.BOTH);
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

		boolean labelEnabled = a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.LABEL_ONLY;
		if (labelEnabled) {
			CycleButton.Builder<Waypoint.LabelType> ltBuilder = CycleButton.builder(v -> Component.literal(switch (v) {
				case TEXT -> "Text";
				case ICON -> "Icon";
				case INITIAL -> "Initial";
				case NONE -> "None";
			}), a.labelType != null ? a.labelType : Waypoint.LabelType.INITIAL);
			ltBuilder.withValues(List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL));
			labelType = ltBuilder.create(x, y, w, btnH, Component.literal("Label Type"), (b, v) -> {
				a.labelType = v;
				wWaypointsClient.saveConfig();
				init();
			});
			addRenderableWidget(labelType);
			y += btnH + gap;
		}

		iconButton = Button.builder(Component.literal("Icon: " + (a.iconId != null ? a.iconId : "")), b -> {
			if (this.minecraft == null) return;
			this.minecraft.setScreen(new IconPickerScreen(this, id -> {
				WwConfig.HopliteAppearance ap = appearance();
				ap.iconId = id;
				wWaypointsClient.saveConfig();
				this.minecraft.setScreen(this);
			}, true, null));
		}).bounds(x, y, w, btnH).build();
		boolean showIcon = labelEnabled && a.labelType == Waypoint.LabelType.ICON;
		if (showIcon) {
			addRenderableWidget(iconButton);
			y += btnH + gap;
		}

		y += sectionGap;
		sections.add(new Section(y - 12, "Color"));
		CycleButton.Builder<WwConfig.DefaultColorRule> crBuilder = CycleButton.builder(v -> Component.literal(switch (v) {
			case FIXED -> "Fixed";
			case RANDOM -> "Random";
			case INHERIT -> "Inherit";
		}), a.colorRule != null ? a.colorRule : WwConfig.DefaultColorRule.FIXED);
		crBuilder.withValues(List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM, WwConfig.DefaultColorRule.INHERIT));
		colorRule = crBuilder.create(x, y, w, btnH, Component.literal("Color Rule"), (b, v) -> {
			a.colorRule = v;
			wWaypointsClient.saveConfig();
			init();
		});
		addRenderableWidget(colorRule);
		y += btnH + gap;

		boolean fixed = a.colorRule == WwConfig.DefaultColorRule.FIXED;
		if (fixed) {
			int sw = btnH;
			fixedColorSwatch = new ColorSwatchButton(x, y, sw, () -> a.fixedColorRgb, () -> {
				if (this.minecraft == null) return;
				this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), a.fixedColorRgb, rgb -> {
					WwConfig.HopliteAppearance ap = appearance();
					ap.fixedColorRgb = rgb;
					wWaypointsClient.saveConfig();
				}));
			});
			addRenderableWidget(fixedColorSwatch);

			fixedColorHex = new EditBox(this.font, x + sw + 6, y, Math.max(1, w - sw - 6), btnH, Component.literal("Hex"));
			fixedColorHex.setHint(Component.literal("#RRGGBB"));
			fixedColorHex.setValue(String.format(Locale.ROOT, "#%06X", a.fixedColorRgb & 0xFFFFFF));
			fixedColorHex.setResponder(v -> {
				Integer rgb = parseRgb(v);
				if (rgb != null) {
					a.fixedColorRgb = rgb;
					wWaypointsClient.saveConfig();
				}
			});
			addRenderableWidget(fixedColorHex);
			y += btnH + gap;
		}

		y += sectionGap;
		sections.add(new Section(y - 12, "Label"));
		showDistance = Button.builder(Component.literal(onOff("Show Distance", a.showDistance)), b -> {
			a.showDistance = !a.showDistance;
			b.setMessage(Component.literal(onOff("Show Distance", a.showDistance)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		showDistance.active = labelEnabled;
		addRenderableWidget(showDistance);
		if (!labelEnabled) {
			showDistance.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Disabled because Display Mode does not include labels.").withStyle(ChatFormatting.GRAY)));
		}
		y += btnH + gap;

		y += sectionGap;
		sections.add(new Section(y - 12, "Block"));
		boolean blockEnabled = a.displayMode == Waypoint.DisplayMode.BOTH || a.displayMode == Waypoint.DisplayMode.BLOCK_ONLY;
		blockThroughWalls = Button.builder(Component.literal(onOff("Block Through Walls", a.blockThroughWalls)), b -> {
			a.blockThroughWalls = !a.blockThroughWalls;
			b.setMessage(Component.literal(onOff("Block Through Walls", a.blockThroughWalls)));
			wWaypointsClient.saveConfig();
		}).bounds(x, y, w, btnH).build();
		blockThroughWalls.active = blockEnabled;
		addRenderableWidget(blockThroughWalls);
		if (!blockEnabled) {
			blockThroughWalls.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Disabled because Display Mode does not include blocks.").withStyle(ChatFormatting.GRAY)));
		}

		int backY = panelY + panelH - pad - btnH;
		Button back = Button.builder(Component.literal("Back"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		}).bounds(panelX + panelW - pad - 90, backY, 90, btnH).build();
		addRenderableWidget(back);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		guiGraphics.fill(panelX - 4, panelY - 4, panelX + panelW + 4, panelY + panelH + 4, 0x50000000);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC0101010);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 8, 0xFFFFFFFF);

		for (Section s : sections) {
			guiGraphics.drawString(this.font, Component.literal(s.label), panelX + 10, s.y, 0xFF4C9AFF, false);
		}

		super.render(guiGraphics, mx, my, partialTick);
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
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseDragged(event, dragX / screenScale, dragY / screenScale);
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
