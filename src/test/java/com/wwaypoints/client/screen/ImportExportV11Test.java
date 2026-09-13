package com.wwaypoints.client.screen;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImportExportV11Test {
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
    }
}
