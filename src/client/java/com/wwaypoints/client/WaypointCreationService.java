package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.core.BlockPos;
import java.util.function.Function;

/** Initializes non-keybound creation through the preset library's fallback preset. */
public final class WaypointCreationService {
	private WaypointCreationService() { }

	public static void initializeNewWaypoint(BlockPos pos, Waypoint waypoint,
		WaypointManager manager, Function<BlockPos, String> worldIconResolver) {
		if (waypoint == null) return;
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			return;
		}
		WaypointCreationStyle style = WaypointCreationStyle.fromPreset(LabelPresetStore.defaultPreset());
		WaypointLabelPresetService.applyCreationPreset(waypoint, style);
		if (pos != null && worldIconResolver != null) {
			String icon = worldIconResolver.apply(pos);
			if (icon != null && !icon.isBlank()) waypoint.setIconId(icon);
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP && manager != null) manager.setClumpOpen(waypoint.getId(), true);
	}
}
