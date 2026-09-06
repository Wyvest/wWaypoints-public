package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetResolver;
import com.wwaypoints.client.label.preset.LabelPresetStore;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Serializes the version 10 waypoint dimension schema without owning file I/O. */
final class WaypointStorageSerializer {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int FORMAT_VERSION = 10;

	private WaypointStorageSerializer() {
	}

	static JsonObject buildRoot(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {
		JsonObject root = new JsonObject();
		root.addProperty("schema", "wwaypoints.dimension");
		root.addProperty("format", FORMAT_VERSION);
		root.add("uiState", buildUiState(foldedGroupIds, foldedFolderIds, waypointMenuNavStack));
		JsonArray items = new JsonArray();
		if (waypoints != null) {
			for (Waypoint waypoint : waypoints) {
				JsonObject item = buildV10Item(waypoint, clumpsById, groupsById, foldersById);
				if (item != null) {
					items.add(item);
				}
			}
		}
		root.add("items", items);
		return root;
	}

	private static JsonObject buildUiState(Set<String> foldedGroupIds, Set<String> foldedFolderIds, List<WaypointMenuNavigation.Entry> waypointMenuNavStack) {
		JsonObject ui = new JsonObject();
		JsonObject collapsed = new JsonObject();
		collapsed.add("groups", stringArray(foldedGroupIds));
		collapsed.add("folders", stringArray(foldedFolderIds));
		ui.add("collapsed", collapsed);
		JsonArray nav = new JsonArray();
		if (waypointMenuNavStack != null) {
			for (WaypointMenuNavigation.Entry entry : waypointMenuNavStack) {
				if (entry == null || entry.type() == null || entry.type() == WaypointMenuNavigation.ScopeType.ROOT) continue;
				String id = entry.id();
				if (id == null || id.isBlank()) continue;
				JsonObject obj = new JsonObject();
				obj.addProperty("type", entry.type().name().toLowerCase(java.util.Locale.ROOT));
				obj.addProperty("id", id);
				nav.add(obj);
			}
		}
		ui.add("navStack", nav);
		return ui;
	}

	private static JsonArray stringArray(Set<String> values) {
		JsonArray out = new JsonArray();
		if (values != null) {
			for (String value : values) {
				if (value != null && !value.isBlank()) {
					out.add(value);
				}
			}
		}
		return out;
	}

	private static JsonObject buildV10Item(Waypoint waypoint, Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById) {
		if (waypoint == null) return null;
		JsonObject item = new JsonObject();
		item.addProperty("id", waypoint.getId());
		item.addProperty("type", switch (waypoint.getType()) {
			case CLUMP -> "clump";
			case GROUP -> "group";
			case FOLDER -> "folder";
			case NORMAL -> "waypoint";
		});
		item.addProperty("name", waypoint.getName());
		JsonArray pos = new JsonArray();
		pos.add(waypoint.getX());
		pos.add(waypoint.getY());
		pos.add(waypoint.getZ());
		item.add("pos", pos);
		JsonObject color = new JsonObject();
		color.addProperty("h", waypoint.getHueDeg());
		color.addProperty("s", waypoint.getSaturation());
		color.addProperty("v", waypoint.getValue());
		item.add("color", color);
		item.addProperty("icon", waypoint.getIconId());
		JsonObject display = new JsonObject();
		display.addProperty("mode", waypoint.getDisplayMode().name().toLowerCase(java.util.Locale.ROOT));
		display.addProperty("hidden", waypoint.isHidden());
		display.addProperty("locked", waypoint.isLocked());
		item.add("display", display);
		JsonObject properties = buildV10Properties(waypoint);
		if (properties.size() > 0) {
			item.add("properties", properties);
		}
		item.add("label", buildV10Label(waypoint));
		if (waypoint.getBlockModelShape() != null) {
			item.add("blockModelShape", GSON.toJsonTree(waypoint.getBlockModelShape()));
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = clumpsById != null ? clumpsById.get(waypoint.getId()) : null;
			item.addProperty("open", clump == null || clump.isOpen());
			JsonArray blocks = new JsonArray();
			if (clump != null) {
				for (ClumpData.Member member : clump.getMembersByPos().values()) {
					if (member == null || member.pos() == null) continue;
					JsonObject block = new JsonObject();
					JsonArray blockPos = new JsonArray();
					blockPos.add(member.pos().getX());
					blockPos.add(member.pos().getY());
					blockPos.add(member.pos().getZ());
					block.add("pos", blockPos);
					if (member.name() != null && !member.name().isBlank()) {
						block.addProperty("name", member.name());
					}
					block.addProperty("color", member.color());
					if (member.iconId() != null && !member.iconId().isBlank()) {
						block.addProperty("icon", member.iconId());
					}
					if (member.blockModelShape() != null) {
						block.add("blockModelShape", GSON.toJsonTree(member.blockModelShape()));
					}
					blocks.add(block);
				}
			}
			item.add("blocks", blocks);
		} else if (waypoint.getType() == Waypoint.Type.GROUP) {
			GroupData group = groupsById != null ? groupsById.get(waypoint.getId()) : null;
			item.add("members", idListArray(group != null ? group.getMemberIds() : List.of()));
		} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
			FolderData folder = foldersById != null ? foldersById.get(waypoint.getId()) : null;
			item.add("members", idListArray(folder != null ? folder.getMemberIds() : List.of()));
		}
		return item;
	}

	private static JsonArray idListArray(List<String> ids) {
		JsonArray out = new JsonArray();
		if (ids != null) {
			for (String id : ids) {
				if (id != null && !id.isBlank()) {
					out.add(id);
				}
			}
		}
		return out;
	}

	private static JsonObject buildV10Properties(Waypoint waypoint) {
		JsonObject props = new JsonObject();
		if (waypoint.isAutoSupplyDrop()) props.addProperty("autoSupplyDrop", true);
		if (waypoint.isAutoPickWaypoint()) props.addProperty("autoPickWaypoint", true);
		if (waypoint.isDeathWaypoint()) props.addProperty("deathWaypoint", true);
		if ((waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint()) && waypoint.hasDeleteOnArrivalOverride()) {
			props.addProperty("deleteOnArrival", waypoint.isDeleteOnArrival());
		}
		if (waypoint.hasOutlineOpacityPercentOverride()) props.addProperty("outlineOpacity", waypoint.getOutlineOpacityPercentOverride());
		if (waypoint.hasFillOpacityPercentOverride()) props.addProperty("fillOpacity", waypoint.getFillOpacityPercentOverride());
		if (waypoint.hasOutlineThicknessOverride()) props.addProperty("outlineThickness", waypoint.getOutlineThicknessOverride());
		if (waypoint.hasIconScaleOverride()) props.addProperty("iconScale", waypoint.getIconScaleOverride());
		if (waypoint.hasShowDistanceOverride() && waypoint.getShowDistanceOverride() != null) props.addProperty("showDistance", waypoint.getShowDistanceOverride());
		if (waypoint.hasRenderThroughWallsOverride() && waypoint.getRenderThroughWallsOverride() != null) props.addProperty("renderThroughWalls", waypoint.getRenderThroughWallsOverride());
		if (waypoint.hasLabelFadeRangeOverride()) {
			props.addProperty("labelFadeStart", waypoint.getLabelFadeStartBlocksOverride());
			props.addProperty("labelFadeEnd", waypoint.getLabelFadeEndBlocksOverride());
		}
		if (waypoint.isDynamicY()) { props.addProperty("dynamicY", true); if (Math.abs(waypoint.getDynamicYOffset()) > 0.0000001) props.addProperty("dynamicYOffset", waypoint.getDynamicYOffset()); }
		if (waypoint.getType() == Waypoint.Type.GROUP && waypoint.hasGroupCollapseDistanceOverride()) {
			props.addProperty("collapseDistance", waypoint.getGroupCollapseDistanceOverride());
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER && waypoint.hasFolderNavigationKeybind()) props.addProperty("folderKeybind", waypoint.getFolderNavigationKeybind());
		return props;
	}

	private static JsonObject buildV10Label(Waypoint waypoint) {
		JsonObject label = new JsonObject();
		String sourcePresetId = waypoint.getSourcePresetId();
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			label.addProperty("preset", sourcePresetId);
		} else {
			label.add("preset", JsonNull.INSTANCE);
		}
		if (waypoint.hasPendingBlockIconResolution()) {
			label.addProperty("pendingBlockIconResolution", true);
		}
		LabelComposition wpComp = waypoint.getLabelComposition();
		LabelGlobals wpGlobals = waypoint.getLabelGlobals();
		if (isSpecialWaypoint(waypoint)) {
			if (wpComp == null) {
				LabelComposition effective = LabelPresetResolver.storedComposition(waypoint, com.wwaypoints.WaypointsClient.getConfig());
				wpComp = effective != null ? LabelCompositions.deepCopy(effective) : null;
			}
			if (wpGlobals == null) {
				LabelGlobals effective = LabelPresetResolver.storedGlobals(waypoint);
				wpGlobals = effective != null ? LabelGlobals.copy(effective) : null;
			}
		}
		JsonObject customizations = new JsonObject();
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			LabelComposition presetComp = LabelPresetStore.getCompositionForPresetId(sourcePresetId);
			LabelGlobals presetGlobals = LabelPresetStore.getGlobalsForPresetId(sourcePresetId);
			if (wpComp != null) {
				customizations.add("composition", GSON.toJsonTree(wpComp));
			}
			if (wpGlobals != null && (presetGlobals == null || !LabelGlobals.equals(wpGlobals, presetGlobals))) {
				customizations.add("globals", GSON.toJsonTree(wpGlobals));
			}
		} else {
			if (wpComp != null) customizations.add("composition", GSON.toJsonTree(wpComp));
			if (wpGlobals != null) customizations.add("globals", GSON.toJsonTree(wpGlobals));
		}
		boolean customized = customizations.size() > 0;
		label.addProperty("customized", customized);
		label.add("customizations", customized ? customizations : JsonNull.INSTANCE);
		return label;
	}

	private static boolean isSpecialWaypoint(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.NORMAL
			&& (waypoint.isDeathWaypoint()
				|| waypoint.isAutoSupplyDrop()
				|| waypoint.isAutoPickWaypoint()
				|| com.wwaypoints.WaypointsClient.isAutoPickWaypoint(waypoint));
	}

}
