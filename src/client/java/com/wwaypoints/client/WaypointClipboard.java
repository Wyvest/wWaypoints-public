package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class WaypointClipboard {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final String FORMAT_ID = "wwaypoints-waypoint-clipboard";
	public static final int FORMAT_VERSION = 1;

	public record Parsed(List<Waypoint> waypoints, Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById) {}

	private WaypointClipboard() {}

	public static String toClipboardJson(List<Waypoint> orderedWaypoints, Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById) {
		if (orderedWaypoints == null || orderedWaypoints.isEmpty()) {
			return null;
		}
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT_ID);
		root.addProperty("formatVersion", FORMAT_VERSION);
		root.addProperty("exportedAt", System.currentTimeMillis());
		JsonArray waypoints = new JsonArray();
		for (Waypoint waypoint : orderedWaypoints) {
			if (waypoint == null) continue;
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP && waypoint.getType() != Waypoint.Type.GROUP && waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			JsonObject obj = new JsonObject();
			obj.addProperty("id", waypoint.getId());
			obj.addProperty("name", waypoint.getName());
			obj.addProperty("x", waypoint.getX());
			obj.addProperty("y", waypoint.getY());
			obj.addProperty("z", waypoint.getZ());
			obj.addProperty("h", waypoint.getHueDeg());
			obj.addProperty("s", waypoint.getSaturation());
			obj.addProperty("v", waypoint.getValue());
			obj.addProperty("iconId", waypoint.getIconId());
			obj.addProperty("displayMode", waypoint.getDisplayMode().name());
			obj.addProperty("labelType", waypoint.getLabelType().name());
			obj.addProperty("locked", waypoint.isLocked());
			obj.addProperty("type", waypoint.getType().name());
			if (waypoint.hasSourcePresetId()) {
				obj.addProperty("sourcePresetId", waypoint.getSourcePresetId());
			}
			if (waypoint.hasPendingBlockIconResolution()) {
				obj.addProperty("pendingBlockIconResolution", true);
			}
			if (waypoint.hasLabelComposition()) {
				obj.add("labelComposition", GSON.toJsonTree(waypoint.getLabelComposition()));
			}
			if (waypoint.hasLabelGlobals()) {
				obj.add("labelGlobals", GSON.toJsonTree(waypoint.getLabelGlobals()));
			}
			if (waypoint.getBlockModelShape() != null) {
				obj.add("blockModelShape", GSON.toJsonTree(waypoint.getBlockModelShape()));
			}
			if (waypoint.isHidden()) {
				obj.addProperty("hidden", true);
			}

			if (waypoint.isAutoSupplyDrop()) obj.addProperty("autoSupplyDrop", true);
			if (waypoint.isAutoPickWaypoint()) obj.addProperty("autoPickWaypoint", true);
			if (waypoint.isDeathWaypoint()) obj.addProperty("deathWaypoint", true);
			if ((waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint()) && waypoint.hasDeleteOnArrivalOverride()) obj.addProperty("deleteOnArrival", waypoint.isDeleteOnArrival());

			if (waypoint.getLabelType() == Waypoint.LabelType.ICON && waypoint.getIconLabelMode() != Waypoint.IconLabelMode.BLOCK) {
				obj.addProperty("iconLabelMode", waypoint.getIconLabelMode().name());
			}
			if (waypoint.hasOutlineOpacityPercentOverride()) obj.addProperty("outlineOpacity", waypoint.getOutlineOpacityPercentOverride());
			if (waypoint.hasFillOpacityPercentOverride()) obj.addProperty("fillOpacity", waypoint.getFillOpacityPercentOverride());
			if (waypoint.hasOutlineThicknessOverride()) obj.addProperty("outlineThickness", waypoint.getOutlineThicknessOverride());
			if (waypoint.hasIconScaleOverride()) obj.addProperty("iconScale", waypoint.getIconScaleOverride());
			if (waypoint.hasShowDistanceOverride()) {
				Boolean v = waypoint.getShowDistanceOverride();
				if (v != null) obj.addProperty("showDistance", v);
			}
			if (waypoint.hasRenderThroughWallsOverride()) {
				Boolean v = waypoint.getRenderThroughWallsOverride();
				if (v != null) obj.addProperty("renderThroughWalls", v);
			}
			if (waypoint.hasLabelFadeRangeOverride()) {
				obj.addProperty("labelFadeStart", waypoint.getLabelFadeStartBlocksOverride());
				obj.addProperty("labelFadeEnd", waypoint.getLabelFadeEndBlocksOverride());
			}
			if (waypoint.isDynamicY()) {
				obj.addProperty("dynamicY", true);
				if (Math.abs(waypoint.getDynamicYOffset()) > 0.0000001) {
					obj.addProperty("dynamicYOffset", waypoint.getDynamicYOffset());
				}
			}
			if (waypoint.getType() == Waypoint.Type.GROUP && waypoint.hasGroupCollapseDistanceOverride()) {
				obj.addProperty("collapseDistance", waypoint.getGroupCollapseDistanceOverride());
			}

			if (waypoint.getType() == Waypoint.Type.CLUMP && clumpsById != null) {
				ClumpData clump = clumpsById.get(waypoint.getId());
				if (clump != null) {
					obj.addProperty("open", clump.isOpen());
					JsonArray members = new JsonArray();
					for (ClumpData.Member member : clump.getMembersByPos().values()) {
						if (member == null || member.pos() == null) continue;
						JsonObject memberObj = new JsonObject();
						memberObj.addProperty("x", member.pos().getX());
						memberObj.addProperty("y", member.pos().getY());
						memberObj.addProperty("z", member.pos().getZ());
						memberObj.addProperty("name", member.name());
						memberObj.addProperty("color", member.color());
						memberObj.addProperty("iconId", member.iconId());
						if (member.blockModelShape() != null) {
							memberObj.add("blockModelShape", GSON.toJsonTree(member.blockModelShape()));
						}
						members.add(memberObj);
					}
					obj.add("members", members);
				}
			}

			if (waypoint.getType() == Waypoint.Type.GROUP && groupsById != null) {
				GroupData group = groupsById.get(waypoint.getId());
				if (group != null) {
					JsonArray members = new JsonArray();
					for (String memberId : group.getMemberIds()) {
						if (memberId != null && !memberId.isBlank()) members.add(memberId);
					}
					obj.add("groupMembers", members);
				}
			}

			if (waypoint.getType() == Waypoint.Type.FOLDER && foldersById != null) {
				FolderData folder = foldersById.get(waypoint.getId());
				if (folder != null) {
					JsonArray members = new JsonArray();
					for (String memberId : folder.getMemberIds()) {
						if (memberId != null && !memberId.isBlank()) members.add(memberId);
					}
					obj.add("folderMembers", members);
				}
			}

			waypoints.add(obj);
		}
		root.add("waypoints", waypoints);
		return GSON.toJson(root);
	}

	public static Parsed parse(String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		JsonElement rootEl;
		try {
			rootEl = GSON.fromJson(text, JsonElement.class);
		} catch (Exception e) {
			return null;
		}
		if (rootEl == null || !rootEl.isJsonObject()) {
			return null;
		}
		JsonObject root = rootEl.getAsJsonObject();
		try {
			if (!root.has("format") || !FORMAT_ID.equalsIgnoreCase(root.get("format").getAsString())) {
				return null;
			}
		} catch (Exception e) {
			return null;
		}
		if (!root.has("waypoints") || !root.get("waypoints").isJsonArray()) {
			return null;
		}

		List<Waypoint> waypoints = new ArrayList<>();
		Map<String, ClumpData> clumpsById = new HashMap<>();
		Map<String, GroupData> groupsById = new HashMap<>();
		Map<String, FolderData> foldersById = new HashMap<>();
		for (JsonElement el : root.getAsJsonArray("waypoints")) {
			if (el == null || !el.isJsonObject()) continue;
			Waypoint waypoint = readWaypoint(el.getAsJsonObject(), clumpsById, groupsById, foldersById);
			if (waypoint != null) {
				waypoints.add(waypoint);
			}
		}
		if (waypoints.isEmpty()) {
			return null;
		}
		return new Parsed(waypoints, clumpsById, groupsById, foldersById);
	}

	private static Waypoint readWaypoint(JsonObject obj, Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById) {
		String id = obj.has("id") ? obj.get("id").getAsString() : UUID.randomUUID().toString();
		String name = obj.has("name") ? obj.get("name").getAsString() : "";
		int x = obj.has("x") ? obj.get("x").getAsInt() : 0;
		int y = obj.has("y") ? obj.get("y").getAsInt() : 0;
		int z = obj.has("z") ? obj.get("z").getAsInt() : 0;
		int legacyRgb = obj.has("color") ? obj.get("color").getAsInt() : 0xFFFFFF;
		float hue = obj.has("h") ? obj.get("h").getAsFloat() : Float.NaN;
		float sat = obj.has("s") ? obj.get("s").getAsFloat() : Float.NaN;
		float val = obj.has("v") ? obj.get("v").getAsFloat() : Float.NaN;
		String iconId = obj.has("iconId") ? obj.get("iconId").getAsString() : "minecraft:grass_block";
		boolean locked = obj.has("locked") && obj.get("locked").getAsBoolean();

		boolean autoSupplyDrop = obj.has("autoSupplyDrop") && obj.get("autoSupplyDrop").getAsBoolean();
		boolean autoPickWaypoint = obj.has("autoPickWaypoint") && obj.get("autoPickWaypoint").getAsBoolean();
		boolean deathWaypoint = obj.has("deathWaypoint") && obj.get("deathWaypoint").getAsBoolean();
		Boolean deleteOnArrival = obj.has("deleteOnArrival") ? Boolean.valueOf(obj.get("deleteOnArrival").getAsBoolean()) : null;

		String rawType = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
		Waypoint.Type type = "CLUMP".equalsIgnoreCase(rawType)
			? Waypoint.Type.CLUMP
			: ("GROUP".equalsIgnoreCase(rawType)
				? Waypoint.Type.GROUP
				: ("FOLDER".equalsIgnoreCase(rawType) ? Waypoint.Type.FOLDER : Waypoint.Type.NORMAL));

		// Migration: legacy "Group Collapse: OFF" groups become folders.
		if (type == Waypoint.Type.GROUP && obj.has("collapseEnabled")) {
			try {
				boolean collapseEnabled = obj.get("collapseEnabled").getAsBoolean();
				if (!collapseEnabled) {
					type = Waypoint.Type.FOLDER;
				}
			} catch (Exception ignored) {
			}
		}

		Waypoint waypoint = new Waypoint(id, new BlockPos(x, y, z), name, legacyRgb, iconId, locked, type);
		if (obj.has("blockModelShape")) {
			waypoint.setBlockModelShape(BlockModelShape.fromJson(GSON, obj.get("blockModelShape")));
		}
		if (obj.has("dynamicY")) {
			try {
				waypoint.setDynamicY(type == Waypoint.Type.NORMAL && obj.get("dynamicY").getAsBoolean());
				if (waypoint.isDynamicY() && obj.has("dynamicYOffset")) {
					waypoint.setDynamicYOffset(obj.get("dynamicYOffset").getAsDouble());
				}
			} catch (Exception ignored) {
			}
		}
		if (!Float.isNaN(hue) && !Float.isNaN(sat) && !Float.isNaN(val)) {
			waypoint.setColorHsv(hue, sat, val);
		}

		applyLabelSettings(obj, waypoint);
		applyVisibility(obj, waypoint);
		applyRenderingOverrides(obj, waypoint);
		waypoint.setAutoSupplyDrop(autoSupplyDrop);
		waypoint.setAutoPickWaypoint(autoPickWaypoint);
		waypoint.setDeathWaypoint(deathWaypoint);
		waypoint.setDeleteOnArrivalOverride(deleteOnArrival);
		readContainerData(obj, waypoint, type, id, legacyRgb, iconId, clumpsById, groupsById, foldersById);
		return waypoint;
	}

	private static void applyLabelSettings(JsonObject obj, Waypoint waypoint) {
		if (obj.has("displayMode")) {
			try {
				Waypoint.DisplayMode dm = Waypoint.DisplayMode.valueOf(obj.get("displayMode").getAsString().toUpperCase(Locale.ROOT));
				waypoint.setDisplayMode(dm);
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelType")) {
			try {
				waypoint.setLabelType(Waypoint.LabelType.valueOf(obj.get("labelType").getAsString().toUpperCase(Locale.ROOT)));
			} catch (Exception ignored) {
			}
		}
		if (obj.has("iconLabelMode")) {
			try {
				waypoint.setIconLabelMode(Waypoint.IconLabelMode.valueOf(obj.get("iconLabelMode").getAsString().toUpperCase(Locale.ROOT)));
			} catch (Exception ignored) {
			}
		}
		if (obj.has("sourcePresetId")) {
			try {
				String presetId = obj.get("sourcePresetId").getAsString();
				if (presetId != null && !presetId.isBlank()) {
					waypoint.setSourcePresetId(presetId);
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("pendingBlockIconResolution")) {
			try {
				waypoint.setPendingBlockIconResolution(obj.get("pendingBlockIconResolution").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			try {
				LabelComposition comp = GSON.fromJson(obj.get("labelComposition"), LabelComposition.class);
				if (comp != null) {
					waypoint.setLabelComposition(LabelCompositions.migrate(comp));
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelGlobals") && obj.get("labelGlobals").isJsonObject()) {
			try {
				LabelGlobals globals = GSON.fromJson(obj.get("labelGlobals"), LabelGlobals.class);
				if (globals != null) {
					waypoint.setLabelGlobals(LabelGlobals.copy(globals));
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
	}

	private static void applyVisibility(JsonObject obj, Waypoint waypoint) {
		boolean hidden = false;
		if (obj.has("hidden")) {
			try {
				hidden = obj.get("hidden").getAsBoolean();
			} catch (Exception ignored) {
			}
		}
		if (!hidden && obj.has("tags") && obj.get("tags").isJsonArray()) {
			for (JsonElement tagEl : obj.getAsJsonArray("tags")) {
				if (tagEl == null || !tagEl.isJsonPrimitive()) continue;
				String tagId = tagEl.getAsString();
				if ("builtin:hidden".equals(tagId)) {
					hidden = true;
					break;
				}
			}
		}
		waypoint.setHidden(hidden);
	}

	private static void applyRenderingOverrides(JsonObject obj, Waypoint waypoint) {
		if (obj.has("outlineOpacity")) {
			try {
				waypoint.setOutlineOpacityPercentOverride(obj.get("outlineOpacity").getAsInt());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("fillOpacity")) {
			try {
				waypoint.setFillOpacityPercentOverride(obj.get("fillOpacity").getAsInt());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("outlineThickness")) {
			try {
				waypoint.setOutlineThicknessOverride(obj.get("outlineThickness").getAsFloat());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("iconScale")) {
			try {
				waypoint.setIconScaleOverride(obj.get("iconScale").getAsFloat());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("showDistance")) {
			try {
				waypoint.setShowDistanceOverride(obj.get("showDistance").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("renderThroughWalls")) {
			try {
				waypoint.setRenderThroughWallsOverride(obj.get("renderThroughWalls").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelFadeStart") && obj.has("labelFadeEnd")) {
			try {
				float start = obj.get("labelFadeStart").getAsFloat();
				float end = obj.get("labelFadeEnd").getAsFloat();
				if (Float.isFinite(start) && Float.isFinite(end)) {
					start = Math.max(0.0f, Math.min(100.0f, start));
					end = Math.max(0.0f, Math.min(100.0f, end));
					if (start < end) {
						float tmp = start;
						start = end;
						end = tmp;
					}
					waypoint.setLabelFadeRangeOverride(start, end);
				}
			} catch (Exception ignored) {
			}
		}
	}

	private static void readContainerData(
		JsonObject obj,
		Waypoint waypoint,
		Waypoint.Type type,
		String id,
		int legacyRgb,
		String iconId,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById
	) {
		if (type == Waypoint.Type.CLUMP) {
			clumpsById.put(id, readClumpData(obj, waypoint, id, legacyRgb, iconId, type));
		}
		if (type == Waypoint.Type.GROUP) {
			groupsById.put(id, readGroupData(obj, id));
		}
		if (type == Waypoint.Type.FOLDER) {
			foldersById.put(id, readFolderData(obj, id));
		}
	}

	private static ClumpData readClumpData(JsonObject obj, Waypoint waypoint, String id, int legacyRgb, String iconId, Waypoint.Type type) {
		ClumpData clumpData = new ClumpData(id);
		if (obj.has("open")) {
			try {
				clumpData.setOpen(obj.get("open").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (type == Waypoint.Type.GROUP && obj.has("collapseDistance")) {
			try {
				float distance = obj.get("collapseDistance").getAsFloat();
				if (Float.isFinite(distance)) {
					waypoint.setGroupCollapseDistanceOverride(Math.max(0.0f, Math.min(128.0f, distance)));
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("members") && obj.get("members").isJsonArray()) {
			for (JsonElement memberEl : obj.getAsJsonArray("members")) {
				if (memberEl == null || !memberEl.isJsonObject()) continue;
				JsonObject member = memberEl.getAsJsonObject();
				int x = member.has("x") ? member.get("x").getAsInt() : 0;
				int y = member.has("y") ? member.get("y").getAsInt() : 0;
				int z = member.has("z") ? member.get("z").getAsInt() : 0;
				String name = member.has("name") ? member.get("name").getAsString() : "";
				int color = member.has("color") ? member.get("color").getAsInt() : legacyRgb;
				String memberIcon = member.has("iconId") ? member.get("iconId").getAsString() : iconId;
				BlockModelShape blockModelShape = member.has("blockModelShape") ? BlockModelShape.fromJson(GSON, member.get("blockModelShape")) : null;
				clumpData.putMember(new ClumpData.Member(new BlockPos(x, y, z), name, color, memberIcon, blockModelShape));
			}
		}
		clumpData.setAllColor(waypoint.getColor());
		clumpData.setAllIcon(iconId);
		return clumpData;
	}

	private static GroupData readGroupData(JsonObject obj, String id) {
		GroupData groupData = new GroupData(id);
		if (obj.has("groupMembers") && obj.get("groupMembers").isJsonArray()) {
			for (JsonElement memberEl : obj.getAsJsonArray("groupMembers")) {
				if (memberEl == null || !memberEl.isJsonPrimitive()) continue;
				groupData.addMember(memberEl.getAsString());
			}
		}
		return groupData;
	}

	private static FolderData readFolderData(JsonObject obj, String id) {
		FolderData folderData = new FolderData(id);
		JsonArray members = null;
		if (obj.has("folderMembers") && obj.get("folderMembers").isJsonArray()) {
			members = obj.getAsJsonArray("folderMembers");
		} else if (obj.has("groupMembers") && obj.get("groupMembers").isJsonArray()) {
			members = obj.getAsJsonArray("groupMembers");
		}
		if (members != null) {
			for (JsonElement memberEl : members) {
				if (memberEl == null || !memberEl.isJsonPrimitive()) continue;
				folderData.addMember(memberEl.getAsString());
			}
		}
		return folderData;
	}

}
