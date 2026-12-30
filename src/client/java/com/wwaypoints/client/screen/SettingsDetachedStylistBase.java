package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;

/**
 * The style a waypoint had when its Label Stylist last read or saved it. The editor works on its own copy,
 * so this tells a friend's synced change apart from the player's edit.
 */
final class SettingsDetachedStylistBase {
	private LabelComposition composition;
	private LabelGlobals globals;

	void remember(ModConfig cfg, LabelComposition draft) {
		composition = LabelCompositions.deepCopy(draft);
		globals = LabelGlobals.fromConfig(cfg);
	}

	void takeOthersChanges(Waypoint waypoint, ModConfig cfg, SettingsComposerUndoModel history) {
		if (waypoint == null || cfg == null || composition == null || !waypoint.hasLabelComposition() || !waypoint.hasLabelGlobals()) return;
		LabelComposition live = LabelCompositions.deepCopy(waypoint.getLabelComposition());
		LabelGlobals liveGlobals = LabelGlobals.copy(waypoint.getLabelGlobals());
		LabelGlobals mine = LabelGlobals.fromConfig(cfg);
		// The editor has no controls for the scale curve, so its copy never holds the waypoint's own.
		liveGlobals.scaleAnchorDistances = globals.scaleAnchorDistances;
		liveGlobals.scaleAnchorSizes = globals.scaleAnchorSizes;
		if (LabelCompositions.equals(composition, live) && LabelGlobals.equals(globals, liveGlobals)) return;
		LabelCompositions.takeOthersChanges(cfg.defaultLabelComposition, composition, live);
		LabelGlobals.withOthersChanges(mine, globals, liveGlobals).applyToConfig(cfg);
		LabelComposition before = composition;
		LabelGlobals beforeGlobals = globals;
		history.rebase(step -> {
			LabelCompositions.takeOthersChanges(step.composition(), before, live);
			return new SettingsComposerUndoModel.State(step.composition(),
				step.labelHeight() == beforeGlobals.labelEyeOffset ? liveGlobals.labelEyeOffset : step.labelHeight(),
				java.util.Objects.equals(step.fadeStart(), beforeGlobals.labelFadeStartBlocks) ? liveGlobals.labelFadeStartBlocks : step.fadeStart(),
				java.util.Objects.equals(step.fadeEnd(), beforeGlobals.labelFadeEndBlocks) ? liveGlobals.labelFadeEndBlocks : step.fadeEnd());
		});
		composition = live;
		globals = liveGlobals;
	}
}
