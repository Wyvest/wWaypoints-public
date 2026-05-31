package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class BuiltInPresets {
	public record Definition(
		String builtInId,
		String displayName,
		java.util.function.Supplier<LabelComposition> factory,
		java.util.function.Supplier<LabelGlobals> globalsFactory
	) {}

	private static final int[] DEFAULT_ANCHOR_SIZES = new int[]{26, 18, 11, 7, 5, 4, 4};

	private static final List<Definition> DEFINITIONS = List.of(
		new Definition("builtin.icon", "Icon", BuiltInPresets::buildIconComposition, () -> buildGlobals(2.5F, true)),
		new Definition("builtin.text", "Text", BuiltInPresets::buildTextComposition, () -> buildGlobals(2.5F, true)),
		new Definition("builtin.icon_colored", "Icon (Colored)", BuiltInPresets::buildIconColoredComposition, () -> buildGlobals(2.5F, true)),
		new Definition("builtin.text_colored", "Text (Colored)", BuiltInPresets::buildTextColoredComposition, () -> buildGlobals(2.5F, true)),
		new Definition("builtin.simple", "Simple", BuiltInPresets::buildSimpleComposition, () -> buildGlobals(1.5F, false))
	);

	public static final List<String> DEFAULT_INSTALLED = List.of(
		"builtin.icon",
		"builtin.text"
	);

	public static final List<String> RETIRED_BUILTIN_IDS = List.of(
		"default.small",
		"default.medium",
		"default.big",
		"default.text",
		"default.icon",
		"default.xaero"
	);

	private BuiltInPresets() {
	}

	public static List<Definition> all() {
		return DEFINITIONS;
	}

	public static Map<String, Definition> byId() {
		Map<String, Definition> m = new LinkedHashMap<>();
		for (Definition d : DEFINITIONS) m.put(d.builtInId(), d);
		return m;
	}

	public static Definition find(String builtInId) {
		if (builtInId == null) return null;
		for (Definition d : DEFINITIONS) {
			if (builtInId.equals(d.builtInId())) return d;
		}
		return null;
	}

	public static LabelComposition compositionFor(String builtInId) {
		Definition d = find(builtInId);
		return d != null ? d.factory().get() : null;
	}

	public static LabelGlobals globalsFor(String builtInId) {
		Definition d = find(builtInId);
		return d != null ? d.globalsFactory().get() : null;
	}

	private static LabelGlobals buildGlobals(float labelEyeOffset, boolean centerWhenDone) {
		LabelGlobals g = new LabelGlobals();
		g.totalScale = 1.0F;
		g.labelEyeOffset = labelEyeOffset;
		g.showDistance = true;
		g.alwaysShowDistance = true;
		g.labelFadeStartBlocks = 2.0F;
		g.labelFadeEndBlocks = 1.0F;
		g.colorLabels = false;
		g.textShadow = true;
		g.textShadowOpacityPercent = 70;
		g.previewColorRgb = 0x4CAEFF;
		g.alwaysCenterHorizontally = true;
		g.centerWhenDone = centerWhenDone;
		g.scaleExp = 0.3;
		g.scaleRefDistance = 5.0;
		g.scaleMaxPx = 32;
		g.scaleMinPx = 4;
		g.scaleSizeAdaptStrength = 0.0;
		g.scaleNearClamp = false;
		g.scaleAnchorDistances = LabelGlobals.DEFAULT_ANCHOR_DISTANCES.clone();
		g.scaleAnchorSizes = DEFAULT_ANCHOR_SIZES.clone();
		return g;
	}

	private static LabelComposition buildIconComposition() {
		LabelComposition c = fullComposition(List.of("shape", "text", "distance", "icon"), 6.528247F, 88.84317F);
		c.icon.visible = true;
		c.icon.offsetX = -6.528246F;
		c.icon.offsetY = -101.16322F;
		c.text.visible = false;
		c.distance.visible = true;
		c.distance.showOnlyWhenFacing = true;
		c.distance.hideWhenNear = false;
		c.distance.offsetX = -6.528246F;
		c.distance.offsetY = -73.16312F;
		c.distance.scale = 0.75F;
		c.shape.visible = false;
		return c;
	}

	private static LabelComposition buildTextComposition() {
		LabelComposition c = fullComposition(List.of("distance", "text", "shape", "icon"), 6.528247F, 160.73723F);
		c.icon.visible = false;
		c.text.visible = true;
		c.text.offsetX = -6.528246F;
		c.text.offsetY = -173.40727F;
		c.distance.visible = true;
		c.distance.showOnlyWhenFacing = true;
		c.distance.hideWhenNear = false;
		c.distance.offsetX = -6.528246F;
		c.distance.offsetY = -144.7072F;
		c.distance.scale = 0.75F;
		c.shape.visible = false;
		return c;
	}

	private static LabelComposition buildIconColoredComposition() {
		LabelComposition c = fullComposition(List.of("shape", "text", "distance", "icon"), 6.528247F, 89.403175F);
		c.icon.visible = true;
		c.icon.offsetX = -6.528246F;
		c.icon.offsetY = -101.16322F;
		c.icon.style.coloredFill = true;
		c.icon.style.outlineEnabled = true;
		c.icon.style.outlineThicknessPercent = 50;
		c.icon.style.coloredOutline = true;
		c.text.visible = false;
		c.distance.visible = true;
		c.distance.showOnlyWhenFacing = true;
		c.distance.hideWhenNear = false;
		c.distance.offsetX = -6.528246F;
		c.distance.offsetY = -72.04312F;
		c.distance.scale = 0.75F;
		c.shape.visible = false;
		return c;
	}

	private static LabelComposition buildTextColoredComposition() {
		LabelComposition c = fullComposition(List.of("shape", "icon", "distance", "text"), 6.528247F, 161.40923F);
		c.icon.visible = false;
		c.text.visible = true;
		c.text.offsetX = -6.528246F;
		c.text.offsetY = -173.40727F;
		c.text.style.paddingPercent = 15;
		c.text.style.coloredFill = true;
		c.text.style.outlineEnabled = true;
		c.text.style.outlineThicknessPercent = 35;
		c.text.style.coloredOutline = true;
		c.distance.visible = true;
		c.distance.showOnlyWhenFacing = true;
		c.distance.hideWhenNear = false;
		c.distance.offsetX = -6.528246F;
		c.distance.offsetY = -143.36319F;
		c.distance.scale = 0.75F;
		c.shape.visible = false;
		return c;
	}

	private static LabelComposition buildSimpleComposition() {
		LabelComposition c = fullComposition(List.of("text", "distance", "shape", "icon"), 6.528247F, 89.52191F);
		c.icon.visible = true;
		c.icon.offsetX = -6.528246F;
		c.icon.offsetY = -111.31004F;
		c.text.visible = false;
		c.text.offsetX = -6.528247F;
		c.text.offsetY = -89.52191F;
		c.distance.visible = false;
		c.distance.hideWhenNear = true;
		c.shape.visible = true;
		c.shape.offsetX = -6.528247F;
		c.shape.offsetY = -85.88693F;
		c.shape.scaleX = 0.65000004F;
		c.shape.scaleY = 0.65000004F;
		return c;
	}

	private static LabelComposition fullComposition(List<String> order, float groupOffsetX, float groupOffsetY) {
		LabelComposition c = new LabelComposition();
		c.layerOrder.clear();
		c.layerOrder.addAll(order);
		c.icon = defaultIcon();
		c.text = defaultText();
		c.distance = defaultDistance();
		c.shape = defaultShape();
		c.groupOffsetX = groupOffsetX;
		c.groupOffsetY = groupOffsetY;
		return c;
	}

	private static IconElement defaultIcon() {
		IconElement icon = new IconElement();
		icon.visible = false;
		icon.source = IconElement.Source.FIRST_LETTER;
		icon.iconId = "minecraft:grass_block";
		icon.customIconFile = "";
		icon.capitalizeInitial = true;
		icon.squareBackground = true;
		icon.style = defaultStyle();
		return icon;
	}

	private static TextElement defaultText() {
		TextElement text = new TextElement();
		text.visible = false;
		text.source = TextElement.Source.WAYPOINT_NAME;
		text.literalText = "";
		text.style = defaultStyle();
		return text;
	}

	private static DistanceElement defaultDistance() {
		DistanceElement distance = new DistanceElement();
		distance.visible = false;
		distance.hideWhenNear = false;
		distance.showOnlyWhenFacing = false;
		distance.alwaysShow = true;
		distance.nearFadeBlocks = 20;
		distance.style = defaultStyle();
		return distance;
	}

	private static ShapeElement defaultShape() {
		ShapeElement shape = new ShapeElement();
		shape.visible = false;
		shape.type = ShapeElement.Type.TRIANGLE;
		shape.rotationDeg = 180;
		shape.fillRgb = 0;
		shape.coloredFill = false;
		shape.fillOpacityPercent = 50;
		shape.outlineEnabled = false;
		shape.outlineRgb = 0xFFFFFF;
		shape.coloredOutline = false;
		shape.outlineOpacityPercent = 100;
		shape.outlineThicknessPercent = 16;
		shape.style = defaultStyle();
		shape.style.backgroundEnabled = false;
		shape.style.outlineThicknessPercent = 16;
		shape.style.coloredOutline = false;
		return shape;
	}

	private static ElementStyle defaultStyle() {
		ElementStyle style = new ElementStyle();
		style.opacityPercent = 50;
		style.paddingPercent = 10;
		style.backgroundEnabled = true;
		style.backgroundColorMode = 0;
		style.backgroundColorRgb = 0;
		style.coloredFill = false;
		style.outlineEnabled = false;
		style.outlineThicknessPixels = 2;
		style.outlineThicknessPercent = 16;
		style.coloredOutline = false;
		style.shadowEnabled = true;
		style.shadowOpacityPercent = 70;
		return style;
	}
}
