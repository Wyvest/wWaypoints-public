package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.TextElement;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Factory definitions for the built-in label presets ("Library" presets).
 *
 * <p>Two defaults that ship in My Presets on a clean install:
 * <ul>
 *   <li>{@code default.text} — full waypoint name with a semi-transparent background</li>
 *   <li>{@code default.icon} — block icon with a semi-transparent background</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class BuiltInPresets {
	public record Definition(
		String builtInId,
		String displayName,
		java.util.function.Supplier<LabelComposition> factory,
		java.util.function.Supplier<LabelGlobals> globalsFactory
	) {}

	private static final java.util.List<Definition> DEFINITIONS = java.util.List.of(
		new Definition("default.text", "Text", BuiltInPresets::buildDefaultText, BuiltInPresets::buildDefaultGlobals),
		new Definition("default.icon", "Icon", BuiltInPresets::buildDefaultIcon, BuiltInPresets::buildDefaultGlobals),
		new Definition("default.xaero", "Xaero", BuiltInPresets::buildXaero, BuiltInPresets::buildXaeroGlobals)
	);

	/** Built-in IDs that get auto-installed into My Presets on a fresh install. */
	public static final java.util.List<String> DEFAULT_INSTALLED = java.util.List.of("default.text", "default.icon", "default.xaero");

	private BuiltInPresets() {
	}

	public static java.util.List<Definition> all() {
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

	// -- Factories ----------------------------------------------------------

	private static LabelGlobals buildDefaultGlobals() {
		LabelGlobals g = new LabelGlobals();
		g.totalScale = 1.0f;
		g.labelEyeOffset = 2.5f;
		g.showDistance = true;
		g.alwaysShowDistance = true;
		g.colorLabels = false;
		g.textShadow = true;
		g.textShadowOpacityPercent = 70;
		return g;
	}

	private static LabelComposition buildDefaultText() {
		LabelComposition c = new LabelComposition();
		TextElement text = new TextElement();
		text.visible = true;
		text.source = TextElement.Source.WAYPOINT_NAME;
		text.style.opacityPercent = 50;
		text.style.paddingPercent = 10;
		text.style.backgroundEnabled = true;
		text.style.shadowEnabled = true;
		text.style.shadowOpacityPercent = 70;
		c.text = text;
		DistanceElement dist = new DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.style.opacityPercent = 50;
		dist.style.paddingPercent = 10;
		dist.style.backgroundEnabled = true;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("text");
		c.layerOrder.add("distance");
		return c;
	}

	private static LabelGlobals buildXaeroGlobals() {
		LabelGlobals g = new LabelGlobals();
		g.totalScale = 1.0f;
		g.labelEyeOffset = 2.0f;
		g.showDistance = true;
		g.alwaysShowDistance = false;
		g.colorLabels = false;
		g.textShadow = false;
		g.textShadowOpacityPercent = 0;
		return g;
	}

	private static LabelComposition buildXaero() {
		LabelComposition c = new LabelComposition();

		IconElement initial = new IconElement();
		initial.visible = true;
		initial.source = IconElement.Source.FIRST_LETTER;
		initial.capitalizeInitial = true;
		initial.squareBackground = true;
		initial.scale = 1.0f;
		initial.style.opacityPercent = 60;
		initial.style.paddingPercent = 25;
		initial.style.backgroundEnabled = true;
		initial.style.coloredFill = true;
		initial.style.outlineEnabled = false;
		initial.style.shadowEnabled = false;
		initial.style.shadowOpacityPercent = 0;
		c.icon = initial;

		TextElement name = new TextElement();
		name.visible = true;
		name.source = TextElement.Source.WAYPOINT_NAME;
		name.scale = 0.7f;
		name.style.opacityPercent = 0;
		name.style.paddingPercent = 0;
		name.style.backgroundEnabled = false;
		name.style.shadowEnabled = true;
		name.style.shadowOpacityPercent = 80;
		c.text = name;

		DistanceElement dist = new DistanceElement();
		dist.visible = true;
		dist.alwaysShow = false;
		dist.scale = 0.6f;
		dist.style.opacityPercent = 0;
		dist.style.paddingPercent = 0;
		dist.style.backgroundEnabled = false;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 80;
		c.distance = dist;

		c.layerOrder.clear();
		c.layerOrder.add("icon");
		c.layerOrder.add("text");
		c.layerOrder.add("distance");
		return c;
	}

	private static LabelComposition buildDefaultIcon() {
		LabelComposition c = new LabelComposition();
		IconElement icon = new IconElement();
		icon.visible = true;
		icon.source = IconElement.Source.BLOCK;
		icon.iconId = "minecraft:grass_block";
		icon.scale = 1.0f;
		icon.squareBackground = true;
		icon.style.opacityPercent = 50;
		icon.style.paddingPercent = 10;
		icon.style.backgroundEnabled = true;
		icon.style.shadowEnabled = true;
		icon.style.shadowOpacityPercent = 70;
		c.icon = icon;
		DistanceElement dist = new DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.style.opacityPercent = 50;
		dist.style.paddingPercent = 10;
		dist.style.backgroundEnabled = true;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("icon");
		c.layerOrder.add("distance");
		return c;
	}

}
