package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;

import java.util.UUID;

/** Constructs independent preset copies while preserving origin metadata. */
final class LabelPresetFactory {
	private LabelPresetFactory() {
	}

	static LabelPreset fromBuiltIn(BuiltInPresets.Definition definition, String name, LabelPresetMigration migration) {
		if (definition == null) return null;
		LabelPreset preset = new LabelPreset(UUID.randomUUID().toString(), name, definition.builtInId(),
			definition.factory().get(), definition.globalsFactory().get());
		migration.setBuiltInOrigin(preset, definition);
		return preset;
	}

	static LabelPreset duplicate(LabelPreset source, String name, LabelPresetMigration migration) {
		if (source == null) return null;
		LabelPreset copy = new LabelPreset(
			UUID.randomUUID().toString(), name, source.builtInId,
			source.composition != null ? LabelCompositions.deepCopy(source.composition) : new LabelComposition(),
			LabelGlobals.copy(source.globals != null ? source.globals : new LabelGlobals())
		);
		copy.visibleInLists = source.visibleInLists;
		copy.blockRender = source.blockRender;
		copy.blockThroughWalls = source.blockThroughWalls;
		copy.outlineOpacityPercent = source.outlineOpacityPercent;
		copy.fillOpacityPercent = source.fillOpacityPercent;
		copy.outlineThickness = source.outlineThickness;
		copy.colorRule = source.colorRule != null ? source.colorRule : ModConfig.DefaultColorRule.RANDOM;
		copy.fixedColorRgb = source.fixedColorRgb;
		copy.originColorRule = com.wwaypoints.client.LabelPresetColorService.normalizedRule(source);
		copy.originFixedColorRgb = source.fixedColorRgb & 0xFFFFFF;
		copy.originBuiltInId = source.originBuiltInId;
		copy.originPresetId = source.id;
		copy.originComposition = source.originComposition != null
			? LabelCompositions.deepCopy(source.originComposition)
			: (source.composition != null ? LabelCompositions.deepCopy(source.composition) : null);
		copy.originGlobals = LabelGlobals.copy(source.originGlobals != null
			? source.originGlobals : (source.globals != null ? source.globals : new LabelGlobals()));
		migration.ensureOrigin(copy);
		return copy;
	}

	static LabelPreset imported(
		String name, String sourceBuiltInId, LabelComposition composition, LabelGlobals globals,
		boolean blockRender, boolean visibleInLists, boolean blockThroughWalls,
		int outlineOpacityPercent, int fillOpacityPercent, Float outlineThickness,
		ModConfig.DefaultColorRule colorRule, int fixedColorRgb, String originBuiltInId,
		String originPresetId, LabelComposition originComposition, LabelGlobals originGlobals,
		LabelPresetMigration migration
	) {
		LabelComposition importedComposition = composition != null
			? LabelCompositions.deepCopy(composition) : new LabelComposition();
		LabelCompositions.migrate(importedComposition);
		LabelPreset preset = new LabelPreset(
			UUID.randomUUID().toString(), name,
			sourceBuiltInId != null && !sourceBuiltInId.isBlank() ? sourceBuiltInId : null,
			importedComposition, globals != null ? LabelGlobals.copy(globals) : new LabelGlobals()
		);
		preset.blockRender = blockRender;
		preset.visibleInLists = visibleInLists;
		preset.blockThroughWalls = blockThroughWalls;
		preset.outlineOpacityPercent = outlineOpacityPercent;
		preset.fillOpacityPercent = fillOpacityPercent;
		preset.outlineThickness = outlineThickness != null && Float.isFinite(outlineThickness) ? outlineThickness : null;
		preset.colorRule = colorRule != null && colorRule != ModConfig.DefaultColorRule.INHERIT
			? colorRule : ModConfig.DefaultColorRule.RANDOM;
		preset.fixedColorRgb = fixedColorRgb & 0xFFFFFF;
		preset.originColorRule = preset.colorRule;
		preset.originFixedColorRgb = preset.fixedColorRgb;
		preset.originBuiltInId = originBuiltInId != null && !originBuiltInId.isBlank() ? originBuiltInId : null;
		preset.originPresetId = originPresetId != null && !originPresetId.isBlank() ? originPresetId : null;
		preset.originComposition = originComposition != null ? LabelCompositions.deepCopy(originComposition) : null;
		if (preset.originComposition != null) LabelCompositions.migrate(preset.originComposition);
		preset.originGlobals = originGlobals != null ? LabelGlobals.copy(originGlobals) : null;
		migration.ensureOrigin(preset);
		return preset;
	}
}
