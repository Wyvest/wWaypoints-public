package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Converts the copy tool's positional merge projection back into native storage. */
public final class WorldCopyDimensionCodec {
    private WorldCopyDimensionCodec() {}

    /** Copy supports the legacy array, detached projection and native items. Never coerce junk to an empty save. */
    public static boolean hasWaypointData(JsonElement root) {
        if (root == null || !root.isJsonObject()) return WaypointStorage.hasWaypointArray(root);
        JsonObject object = root.getAsJsonObject();
        return WaypointStorage.hasWaypointArray(object.get("waypoints")) || WaypointStorage.hasWaypointArray(object.get("items"));
    }

    public static JsonObject encode(JsonObject projection) {
        JsonObject root = new JsonObject();
        root.addProperty("schema", "wwaypoints.dimension");
        root.addProperty("format", 10);
        if (projection.has("uiState")) root.add("uiState", projection.get("uiState").deepCopy());
        JsonArray items = new JsonArray();
        for (JsonElement element : projection.getAsJsonArray("waypoints")) {
            JsonObject point = element.getAsJsonObject();
            String id = point.has("id") ? point.get("id").getAsString() : UUID.randomUUID().toString();
            if (point.has("_nativeCopyItem")) {
                // Preserve the exact native label snapshot and properties: passing this through
                // the legacy loader again would discard preset/composer state.
                JsonObject item = point.getAsJsonObject("_nativeCopyItem").deepCopy();
                item.addProperty("id", id);
                item.remove("cuboids");
                String type = item.has("type") ? item.get("type").getAsString() : "waypoint";
                String members = "folder".equals(type) ? "folderMembers" : "groupMembers";
                if (("group".equals(type) || "folder".equals(type)) && point.has(members))
                    item.add("members", point.get(members).deepCopy());
                items.add(item);
            } else {
                // Real legacy saves still need their established one-time migration.
                List<Waypoint> waypoints = new ArrayList<>();
                Map<String, ClumpData> clumps = new HashMap<>();
                Map<String, GroupData> groups = new HashMap<>();
                Map<String, FolderData> folders = new HashMap<>();
                WaypointStorage.readWaypointInto(id, point, waypoints, clumps, groups, folders, true);
                JsonObject converted = WaypointStorageSerializer.buildLegacyRoot(waypoints, clumps, groups, folders);
                for (JsonElement item : converted.getAsJsonArray("items")) items.add(item);
            }
        }
        root.add("items", items);
        return root;
    }
}
