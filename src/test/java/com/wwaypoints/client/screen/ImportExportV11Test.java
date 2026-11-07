package com.wwaypoints.client.screen;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImportExportV11Test {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory;
    @Test void normalizerExpandsCompactClumpWithoutDroppingProperties() {
        var root = JsonParser.parseString("""
            {"format":11,"items":[],"v11Clumps":[{"id":"clump","type":"clump","name":"Cube",
            "pos":[0,0,0],"open":true,"blocks":[],"cuboids":[{"a":[0,0,0],"b":[2,0,0],
            "properties":{"name":"Member","color":123,"icon":"minecraft:stone"}}]}]}
            """).getAsJsonObject();
        assertEquals(1, ImportExportDataService.dimensionItemCount(root));
        var legacy = ImportExportDataService.normalizeDimensionJson(root);
        var item = legacy.getAsJsonArray("waypoints").get(0).getAsJsonObject();
        assertEquals("clump", item.get("id").getAsString());
        assertEquals(3, item.getAsJsonArray("members").size());
        var member = item.getAsJsonArray("members").get(1).getAsJsonObject();
        assertEquals(1, member.get("x").getAsInt());
        assertEquals("Member", member.get("name").getAsString());
        assertEquals("minecraft:stone", member.get("iconId").getAsString());
        assertEquals(123, member.get("color").getAsInt());
        var saved = com.wwaypoints.client.WorldCopyDimensionCodec.encode(legacy);
        assertEquals(10, saved.get("format").getAsInt());
        var nativeItem = saved.getAsJsonArray("items").get(0).getAsJsonObject();
        assertFalse(nativeItem.has("cuboids"));
        assertEquals(3, nativeItem.getAsJsonArray("blocks").size());
    }

    @Test void copyingModernItemsPreservesPresetAndCustomizationsWithIndependentIds() throws Exception {
        var source = JsonParser.parseString("""
            {"format":10,"items":[{"id":"original","type":"waypoint","pos":[1,64,2],
            "properties":{"outlineOpacity":23,"fillOpacity":41},
            "label":{"preset":"my-preset","customizations":{"composition":{"text":{"source":"LITERAL","literalText":"Exact snapshot"}},
            "globals":{"scale":1.5}}}}]}
            """).getAsJsonObject();
        var projection = ImportExportDataService.normalizeDimensionJson(source);
        projection.getAsJsonArray("waypoints").get(0).getAsJsonObject().addProperty("id", "new-copy");
        var saved = com.wwaypoints.client.WorldCopyDimensionCodec.encode(projection);
        var item = saved.getAsJsonArray("items").get(0).getAsJsonObject();
        var original = source.getAsJsonArray("items").get(0).getAsJsonObject();
        assertEquals(original.get("label"), item.get("label"));
        assertEquals(original.get("properties"), item.get("properties"));
        assertEquals("new-copy", item.get("id").getAsString());
        assertEquals("original", original.get("id").getAsString());
        assertFalse(item.has("_nativeCopyItem"));
        com.wwaypoints.client.ModPaths.setGameDirOverrideForTests(directory);
        var previous = com.wwaypoints.client.WaypointStorage.getActiveLocation();
        com.wwaypoints.client.WaypointStorage.clearActiveLocation();
        try {
            var path = com.wwaypoints.client.WaypointStorage.getPathForDimensionId("copied", "minecraft:overworld");
            java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.writeString(path, saved.toString());
            var loaded = com.wwaypoints.client.WaypointStorage.loadByDimensionId("copied", "minecraft:overworld");
            assertEquals(1, loaded.waypoints().size());
            assertEquals("my-preset", loaded.waypoints().get(0).getSourcePresetId());
            assertEquals(23, loaded.waypoints().get(0).getOutlineOpacityPercentOverride());
            assertEquals(41, loaded.waypoints().get(0).getFillOpacityPercentOverride());
        } finally {
            com.wwaypoints.client.WaypointStorage.setActiveLocation(previous);
            com.wwaypoints.client.ModPaths.setGameDirOverrideForTests(null);
        }
    }
}
