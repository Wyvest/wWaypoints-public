package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;

import java.util.List;
import java.util.regex.Pattern;

/** Compatibility normalization for saved preset copies and built-in origins. */
final class LabelPresetMigration {
	private final List<LabelPreset> presets;

	LabelPresetMigration(List<LabelPreset> presets) {
		this.presets = presets;
	}

	private List<LabelPreset> presets() {
		return presets;
	}

	boolean ensureOrigin(LabelPreset p) {
		if (p == null) return false;
		boolean changed = com.wwaypoints.client.LabelPresetColorService.ensureColorOrigin(p);
		if ((p.originBuiltInId == null || p.originBuiltInId.isBlank()) && p.builtInId != null && !p.builtInId.isBlank()) {
			p.originBuiltInId = p.builtInId;
			changed = true;
		}
		if (p.originComposition != null) {
			LabelCompositions.migrate(p.originComposition);
		}
		if (p.originComposition == null) {
			LabelComposition origin = null;
			if (p.originBuiltInId != null && !p.originBuiltInId.isBlank()) {
				origin = BuiltInPresets.compositionFor(p.originBuiltInId);
			}
			if (origin == null && p.composition != null) {
				origin = p.composition;
			}
			p.originComposition = origin != null ? LabelCompositions.deepCopy(origin) : null;
			changed = true;
		}
		if (p.originGlobals == null) {
			LabelGlobals origin = null;
			if (p.originBuiltInId != null && !p.originBuiltInId.isBlank()) {
				origin = BuiltInPresets.globalsFor(p.originBuiltInId);
			}
			if (origin == null && p.globals != null) {
				origin = p.globals;
			}
			p.originGlobals = LabelGlobals.copy(origin != null ? origin : new LabelGlobals());
			changed = true;
		}
		return changed;
	}

	void setBuiltInOrigin(LabelPreset p, BuiltInPresets.Definition def) {
		if (p == null || def == null) return;
		p.originBuiltInId = def.builtInId();
		p.originPresetId = null;
		p.originComposition = LabelCompositions.deepCopy(def.factory().get());
		p.originGlobals = LabelGlobals.copy(def.globalsFactory().get());
	}

	void setSelfOrigin(LabelPreset p) {
		if (p == null) return;
		p.originBuiltInId = null;
		p.originPresetId = null;
		p.originComposition = p.composition != null ? LabelCompositions.deepCopy(p.composition) : null;
		p.originGlobals = LabelGlobals.copy(p.globals != null ? p.globals : new LabelGlobals());
	}

	boolean normalizeLegacyDefaultPresetCopies() {
		boolean changed = false;
		for (LabelPreset p : presets()) {
			if (upgradeOldModernDefault(p)) {
				changed = true;
			}
		}
		return changed;
	}

	/**
	 * If {@code preset} is an unmodified copy of the pre-overhaul "Modern Text" / "Modern Icon"
	 * built-in (i.e., its composition exactly matches the old factory output), rewrite it to the
	 * current factory's composition. Returns true if the preset was changed.
	 *
	 * <p>Users who edited their default presets are left alone — only pristine copies are upgraded
	 * so the Library re-skin doesn't quietly stomp customizations.
	 */
	boolean upgradeOldModernDefault(LabelPreset p) {
		if (p == null) return false;
		String targetBuiltInId = modernBuiltInIdForLegacyDefault(p);
		if (targetBuiltInId == null) return false;
		LabelComposition oldComp = oldModernCompositionFor(p.builtInId);
		if (oldComp == null) return false;
		if (!LabelCompositions.equals(p.composition, oldComp)) return false;
		BuiltInPresets.Definition def = BuiltInPresets.find(targetBuiltInId);
		if (def == null) return false;
		p.builtInId = def.builtInId();
		p.composition = def.factory().get();
		p.globals = def.globalsFactory().get();
		setBuiltInOrigin(p, def);
		p.lastModifiedMs = System.currentTimeMillis();
		return true;
	}

	String modernBuiltInIdForLegacyDefault(LabelPreset p) {
		if (p == null) return null;
		String builtInId = p.builtInId != null ? p.builtInId.trim() : "";
		if ("default.icon".equals(builtInId) || "builtin.icon".equals(builtInId)) return "builtin.icon";
		if ("default.text".equals(builtInId) || "builtin.text".equals(builtInId)) return "builtin.text";
		return null;
	}

	LabelComposition oldModernCompositionFor(String builtInId) {
		if ("default.text".equals(builtInId) || "builtin.text".equals(builtInId)) return buildOldModernText();
		if ("default.icon".equals(builtInId) || "builtin.icon".equals(builtInId)) return buildOldModernIcon();
		return null;
	}

	LabelComposition buildOldModernText() {
		LabelComposition c = new LabelComposition();
		com.wwaypoints.client.label.compose.TextElement text = new com.wwaypoints.client.label.compose.TextElement();
		text.visible = true;
		text.source = com.wwaypoints.client.label.compose.TextElement.Source.WAYPOINT_NAME;
		text.scale = 1.0f;
		text.style.opacityPercent = 90;
		text.style.paddingPercent = 8;
		text.style.backgroundEnabled = false;
		text.style.shadowEnabled = true;
		text.style.shadowOpacityPercent = 70;
		c.text = text;
		com.wwaypoints.client.label.compose.DistanceElement dist = new com.wwaypoints.client.label.compose.DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.scale = 0.7f;
		dist.style.opacityPercent = 80;
		dist.style.paddingPercent = 6;
		dist.style.backgroundEnabled = false;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("text");
		c.layerOrder.add("distance");
		return c;
	}

	LabelComposition buildOldModernIcon() {
		LabelComposition c = new LabelComposition();
		com.wwaypoints.client.label.compose.IconElement icon = new com.wwaypoints.client.label.compose.IconElement();
		icon.visible = true;
		icon.source = com.wwaypoints.client.label.compose.IconElement.Source.BLOCK;
		icon.iconId = "minecraft:grass_block";
		icon.scale = 1.0f;
		icon.squareBackground = true;
		icon.style.opacityPercent = 90;
		icon.style.paddingPercent = 10;
		icon.style.backgroundEnabled = false;
		icon.style.shadowEnabled = true;
		icon.style.shadowOpacityPercent = 70;
		c.icon = icon;
		com.wwaypoints.client.label.compose.DistanceElement dist = new com.wwaypoints.client.label.compose.DistanceElement();
		dist.visible = true;
		dist.alwaysShow = true;
		dist.scale = 0.65f;
		dist.style.opacityPercent = 80;
		dist.style.paddingPercent = 6;
		dist.style.backgroundEnabled = false;
		dist.style.shadowEnabled = true;
		dist.style.shadowOpacityPercent = 70;
		c.distance = dist;
		c.layerOrder.clear();
		c.layerOrder.add("icon");
		c.layerOrder.add("distance");
		return c;
	}

	boolean removeRetiredDevPresetCopies() {
		boolean changed = false;
		for (int i = presets().size() - 1; i >= 0; i--) {
			LabelPreset p = presets().get(i);
			if (p == null) {
				presets().remove(i);
				changed = true;
				continue;
			}
			String name = p.name != null ? p.name.trim() : "";
			String bid = p.builtInId != null ? p.builtInId.trim() : "";
			if (BuiltInPresets.RETIRED_BUILTIN_IDS.contains(bid)
				|| name.equalsIgnoreCase("Small")
				|| name.equalsIgnoreCase("Medium")
				|| name.equalsIgnoreCase("Big")) {
				presets().remove(i);
				changed = true;
			}
		}
		return changed;
	}

	boolean removeOldFallbackPresetCopies() {
		boolean changed = false;
		for (int i = presets().size() - 1; i >= 0; i--) {
			LabelPreset p = presets().get(i);
			if (!isOldFallbackPresetCopy(p)) {
				continue;
			}
			presets().remove(i);
			changed = true;
		}
		return changed;
	}

	boolean isOldFallbackPresetCopy(LabelPreset p) {
		if (p == null || p.builtInId == null || p.name == null) {
			return false;
		}
		String bid = p.builtInId.trim();
		String name = p.name.trim();
		if (!(("builtin.icon".equals(bid) && name.matches("(?i)Icon( \\([0-9]+\\))?"))
			|| ("builtin.text".equals(bid) && name.matches("(?i)Text( \\([0-9]+\\))?")))) {
			return false;
		}
		LabelComposition builtInComposition = BuiltInPresets.compositionFor(bid);
		LabelGlobals builtInGlobals = BuiltInPresets.globalsFor(bid);
		return LabelCompositions.equals(p.composition, builtInComposition) && LabelGlobals.equals(p.globals, builtInGlobals);
	}

	boolean normalizeBuiltInPresetCopies() {
		boolean changed = false;
		for (LabelPreset p : presets()) {
			BuiltInPresets.Definition def = builtInDefinitionForPreset(p);
			if (p == null || def == null) {
				continue;
			}
			if (!isUntouchedBuiltInCopy(p, def)) {
				continue;
			}
			LabelComposition freshComposition = def.factory().get();
			LabelGlobals freshGlobals = def.globalsFactory().get();
			boolean presetChanged = false;
			if (!def.builtInId().equals(p.builtInId)) {
				p.builtInId = def.builtInId();
				presetChanged = true;
			}
			if (!LabelCompositions.equals(p.composition, freshComposition)) {
				p.composition = freshComposition;
				presetChanged = true;
			}
			if (!LabelGlobals.equals(p.globals, freshGlobals)) {
				p.globals = freshGlobals;
				presetChanged = true;
			}
			if (presetChanged) {
				p.lastModifiedMs = System.currentTimeMillis();
				changed = true;
			}
		}
		return changed;
	}

	BuiltInPresets.Definition builtInDefinitionForPreset(LabelPreset p) {
		if (p == null) {
			return null;
		}
		BuiltInPresets.Definition def = p.builtInId != null ? BuiltInPresets.find(p.builtInId) : null;
		if (def != null) {
			return def;
		}
		return builtInDefinitionForUntouchedNameCopy(p);
	}

	BuiltInPresets.Definition builtInDefinitionForUntouchedNameCopy(LabelPreset p) {
		String builtInId = p != null ? builtInIdForDisplayName(p.name) : null;
		BuiltInPresets.Definition def = builtInId != null ? BuiltInPresets.find(builtInId) : null;
		return isUntouchedBuiltInCopy(p, def) ? def : null;
	}

	boolean isUntouchedBuiltInCopy(LabelPreset p, BuiltInPresets.Definition def) {
		if (p == null || def == null) {
			return false;
		}
		LabelComposition freshComposition = def.factory().get();
		LabelGlobals freshGlobals = def.globalsFactory().get();
		LabelGlobals globals = p.globals != null ? p.globals : freshGlobals;
		return LabelCompositions.equals(p.composition, freshComposition)
			&& LabelGlobals.equals(globals, freshGlobals);
	}

	boolean orderDefaultInstalledFirst() {
		boolean changed = false;
		int insertAt = 0;
		for (String bid : BuiltInPresets.DEFAULT_INSTALLED) {
			LabelPreset preset = findByBuiltInIdNoLoad(bid);
			if (preset == null) continue;
			int current = presets().indexOf(preset);
			if (current >= 0 && current != insertAt) {
				presets().remove(current);
				presets().add(insertAt, preset);
				changed = true;
			}
			insertAt++;
		}
		return changed;
	}

	/**
	 * One-shot wipe: clears every saved My Preset and reinstalls the current shipping defaults.
	 * Called by the {@code presetsMigratedToSizes} flag in ModConfig.
	 */

	private String builtInIdForDisplayName(String name) {
		if (name == null || name.isBlank()) return null;
		String trimmed = name.trim();
		for (BuiltInPresets.Definition definition : BuiltInPresets.all()) {
			String displayName = definition.displayName();
			if (displayName != null && (displayName.equalsIgnoreCase(trimmed)
				|| trimmed.matches("(?i)" + Pattern.quote(displayName) + " \\([0-9]+\\)"))) {
				return definition.builtInId();
			}
		}
		return null;
	}

	private LabelPreset findByIdNoLoad(String id) {
		if (id == null) return null;
		for (LabelPreset preset : presets) {
			if (preset != null && id.equals(preset.id)) return preset;
		}
		return null;
	}

	private LabelPreset findByBuiltInIdNoLoad(String builtInId) {
		if (builtInId == null || builtInId.isBlank()) return null;
		for (LabelPreset preset : presets) {
			if (preset != null && builtInId.equals(preset.builtInId)) return preset;
		}
		return null;
	}
}
