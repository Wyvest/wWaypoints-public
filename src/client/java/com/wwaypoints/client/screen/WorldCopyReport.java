package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointSaveCatalog;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What an import from another world brought over. Dimensions are written one by one, so it can stop halfway. */
final class WorldCopyReport {
	private final List<String> imported = new ArrayList<>();
	private final Set<String> missing = new LinkedHashSet<>();
	private final List<String> unreadable = new ArrayList<>();

	WorldCopyReport(JsonObject world) {
		if (world != null && world.has("dimensions") && world.get("dimensions").isJsonObject()) {
			missing.addAll(ImportExportDataService.dimensionIds(world.getAsJsonObject("dimensions")));
		}
		if (world != null && world.has(WaypointSaveCatalog.UNREADABLE_DIMENSIONS)) {
			world.getAsJsonArray(WaypointSaveCatalog.UNREADABLE_DIMENSIONS).forEach(id -> unreadable.add(id.getAsString()));
		}
	}

	void imported(String dimensionId) {
		missing.remove(dimensionId);
		imported.add(dimensionId);
	}

	/** Everything in this dimension was already here. */
	void unchanged(String dimensionId) {
		missing.remove(dimensionId);
	}

	/** @param waypoints the number imported, or negative when the import stopped */
	String status(int waypoints) {
		String damaged = unreadable.isEmpty() ? "" : " Could not read: " + names(unreadable) + ".";
		if (waypoints >= 0) return "Import complete (" + waypoints + (waypoints == 1 ? " waypoint" : " waypoints") + ")." + damaged;
		if (imported.isEmpty()) return "Import failed." + damaged;
		return "Not imported: " + names(missing) + ". Imported: " + names(imported) + "." + damaged;
	}

	private static String names(Iterable<String> dimensionIds) {
		List<String> names = new ArrayList<>();
		for (String id : dimensionIds) {
			names.add(switch (ImportExportDataService.canonicalizeDimensionId(id)) {
				case "minecraft:overworld" -> "Overworld";
				case "minecraft:the_nether" -> "Nether";
				case "minecraft:the_end" -> "End";
				default -> id;
			});
		}
		return String.join(", ", names);
	}
}
