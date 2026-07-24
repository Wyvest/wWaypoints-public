package com.wwaypoints.client.screen;

import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class SettingsComposerPreviewModel {
	private SettingsComposerPreviewModel() {
	}

	static void configurePreviewWaypoint(
		Waypoint previewWaypoint,
		Waypoint detachedWaypoint,
		ModConfig cfg,
		LabelComposition comp,
		LabelPreset activePreset
	) {
		if (detachedWaypoint != null) {
			previewWaypoint.setColor(detachedWaypoint.getColor());
			previewWaypoint.setName(detachedWaypoint.getName() != null && !detachedWaypoint.getName().isBlank() ? detachedWaypoint.getName() : "Waypoint");
			previewWaypoint.setIconId(
				detachedWaypoint.getIconId() != null && !detachedWaypoint.getIconId().isBlank() ? detachedWaypoint.getIconId() : "minecraft:grass_block"
			);
		} else {
			previewWaypoint.setColor(LabelPresetColorService.previewRgb(activePreset));
			previewWaypoint.setName(cfg.labelTextDefaultName != null && !cfg.labelTextDefaultName.isBlank() ? cfg.labelTextDefaultName : "wWaypoint");
			previewWaypoint.setIconId(comp.icon != null && comp.icon.iconId != null && !comp.icon.iconId.isBlank() ? comp.icon.iconId : "minecraft:grass_block");
		}
		previewWaypoint.setLabelType(Waypoint.LabelType.TEXT);
		previewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		previewWaypoint.setLabelGlobals(LabelGlobals.fromConfig(cfg));
	}

	static int previewDistanceBlocks(Waypoint waypoint, Minecraft minecraft, int previewDistIdx, int[] previewDistances) {
		Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
		if (waypoint != null && mc != null && mc.player != null && waypoint.getPosition() != null) {
			double dx = waypoint.getPosition().getX() + 0.5 - mc.player.getX();
			double dy = waypoint.getPosition().getY() + 0.5 - mc.player.getY();
			double dz = waypoint.getPosition().getZ() + 0.5 - mc.player.getZ();
			return Math.max(0, Mth.floor(Math.sqrt(dx * dx + dy * dy + dz * dz)));
		}
		return previewDistances[Mth.clamp(previewDistIdx, 0, previewDistances.length - 1)];
	}
}







