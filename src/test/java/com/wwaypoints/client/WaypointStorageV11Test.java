package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class WaypointStorageV11Test {
    @TempDir Path directory;

    @Test void compactSharingDoesNotMigrateLocalClumps() {
        var loaded = WaypointStorageV10Reader.loadV10(legacy());
        WaypointManager manager = new WaypointManager();
        manager.replaceAll(loaded.waypoints(), loaded.clumpsById());
        JsonObject snapshot = WaypointSharingCodec.snapshotWaypoint(manager, manager.getById("a"));
        assertEquals(11, snapshot.get("format").getAsInt());
        assertEquals(1, snapshot.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("cuboids").size());
        assertEquals(10, save(loaded).get("format").getAsInt());
        WaypointManager recipient = new WaypointManager();
        Waypoint received = WaypointSharingCodec.importOneTime(recipient, snapshot, "compact");
        assertNotNull(received);
        assertEquals(2, recipient.getClumpData(received.getId()).size());
        JsonObject persisted = WaypointStorageSerializer.buildRoot(recipient.getWaypoints(),
            recipient.getClumpsByIdInternal(), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
        assertEquals(11, persisted.get("format").getAsInt());
        assertEquals(2, WaypointStorageV10Reader.loadV10(persisted).clumpsById().get(received.getId()).size());
    }

    @Test void loadingDoesNotMutateItsInputOrRetainMutableJsonFromTheCaller() {
        JsonObject source = legacy();
        JsonObject original = source.deepCopy();
        var loaded = WaypointStorageV10Reader.loadV10(source);
        JsonArray projected = WaypointStorageV10Reader.expandedItems(source);
        projected.get(0).getAsJsonObject().getAsJsonArray("blocks").remove(0);
        projected.get(2).getAsJsonObject().getAsJsonArray("pos").remove(0);
        assertEquals(original, source);
        source.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("blocks").remove(0);
        assertEquals(original.get("items"), save(loaded).get("items"));

        loaded.waypoints().get(0).setName("Changed");
        JsonObject compact = save(loaded);
        JsonObject before = compact.deepCopy();
        var reopened = WaypointStorageV10Reader.loadV10(compact);
        assertEquals(before, compact);
        compact.getAsJsonArray("v11Clumps").get(0).getAsJsonObject().addProperty("name", "Other");
        assertEquals(before, save(reopened));
    }

    @Test void undoCanReuseLoadedClumpDataWithoutSharingMutableSaveOutput() {
        var source = WaypointStorageV10Reader.loadV10(legacy());
        source.waypoints().get(0).setName("Changed");
        // Start each case from freshly read data, including the compact form of the edited clump.
        for (JsonObject fixture : List.of(legacy(), save(source))) {
            var live = WaypointStorageV10Reader.loadV10(fixture);
            var copy = WaypointStorageV10Reader.loadV10(fixture);
            ClumpData original = live.clumpsById().get("a");
            ClumpData snapshot = copy.clumpsById().get("a");
            snapshot.copyStorageBaselineFrom(original);
            assertNotNull(original.storageBaseline);
            assertSame(original.storageBaseline, snapshot.storageBaseline);
            JsonObject expected = save(live);
            JsonObject exposed = save(copy);
            String items = exposed.has("v11Clumps") ? "v11Clumps" : "items";
            exposed.getAsJsonArray(items).get(0).getAsJsonObject().addProperty("name", "Mutated");
            assertEquals(expected, save(live));
            assertEquals(expected, save(copy));
            original.clear();
            assertNotEquals(expected, save(live));
            assertEquals(expected, save(copy));
            WaypointStorageSerializer.rememberLoaded(live.waypoints().get(0), original, null, false);
            assertNotSame(original.storageBaseline, snapshot.storageBaseline);
            assertEquals(expected, save(copy));
        }
    }

    @Test void unchangedLegacyClumpsSurviveUnrelatedEditsAndSelectiveMigration() {
        JsonObject legacy = legacy();
        var loaded = WaypointStorageV10Reader.loadV10(legacy);
        assertEquals(legacy.get("items"), save(loaded).get("items"));
        loaded.waypoints().get(2).setName("Unrelated edit");
        JsonObject unchanged = save(loaded);
        assertEquals(10, unchanged.get("format").getAsInt());
        assertEquals(legacy.getAsJsonArray("items").get(0), unchanged.getAsJsonArray("items").get(0));
        loaded.waypoints().get(0).setName("Changed clump");
        JsonObject changed = save(loaded);
        assertEquals(11, changed.get("format").getAsInt());
        assertEquals(1, changed.getAsJsonArray("v11Clumps").size());
        assertEquals(legacy.getAsJsonArray("items").get(1), changed.getAsJsonArray("items").get(0));
        var roundtrip = WaypointStorageV10Reader.loadV10(changed);
        assertEquals(List.of("a", "b", "normal"), roundtrip.waypoints().stream().map(Waypoint::getId).toList());
        assertEquals(changed, save(roundtrip));
        assertEquals(2, roundtrip.clumpsById().get("a").size());
        assertEquals("", roundtrip.clumpsById().get("a").getMembersByPos().get(BlockPos.ZERO).name());
    }

    @Test void memberChangesMigrateOnlyTheirClumpAndWireRemainsExpanded() {
        var loaded = WaypointStorageV10Reader.loadV10(legacy());
        loaded.clumpsById().get("b").setAllColor(0xabcdef);
        JsonObject saved = save(loaded);
        assertEquals("b", saved.getAsJsonArray("v11Clumps").get(0).getAsJsonObject().get("id").getAsString());
        var decoded = WaypointStorageV10Reader.loadV10(saved);
        JsonObject wire = WaypointStorageSerializer.buildLegacyRoot(decoded.waypoints(), decoded.clumpsById(), Map.of(), Map.of());
        assertEquals(10, wire.get("format").getAsInt());
        assertFalse(wire.has("v11Clumps"));
        assertEquals(2, wire.getAsJsonArray("items").get(1).getAsJsonObject().getAsJsonArray("blocks").size());
        assertEquals(0xabcdef, decoded.clumpsById().get("b").getMembersByPos().values().iterator().next().color());
    }

    @Test void malformedCompactClumpRejectsWholeDimension() {
        var loaded = WaypointStorageV10Reader.loadV10(legacy());
        loaded.waypoints().get(0).setName("Changed");
        JsonObject root = save(loaded);
        JsonObject box = root.getAsJsonArray("v11Clumps").get(0).getAsJsonObject().getAsJsonArray("cuboids").get(0).getAsJsonObject();
        box.getAsJsonArray("b").set(0, new com.google.gson.JsonPrimitive(100_000));
        assertThrows(IllegalArgumentException.class, () -> WaypointStorageV10Reader.loadV10(root));
    }

    @Test void rejectedNetworkGeometryLeavesExistingTreeIntact() {
        var loaded = WaypointStorageV10Reader.loadV10(legacy());
        WaypointManager manager = new WaypointManager();
        manager.replaceAll(loaded.waypoints(), loaded.clumpsById());
        JsonObject snapshot = WaypointSharingCodec.snapshotWaypoint(manager, manager.getById("a"));
        JsonObject item = snapshot.getAsJsonArray("items").get(0).getAsJsonObject();
        item.getAsJsonArray("cuboids").add(item.getAsJsonArray("cuboids").get(0).deepCopy());
        assertFalse(WaypointSharingSafety.acceptsIncoming(snapshot));
        assertNull(WaypointSharingCodec.importOneTime(manager, snapshot, "invalid"));
        assertEquals(3, manager.getWaypoints().size());
        assertEquals(2, manager.getClumpData("a").size());
    }

    @Test void preUpgradeBackupIsPreservedAndLegacyReaderSeesNoEmptyCompressedClump() throws Exception {
        Path path = directory.resolve("overworld.json");
        JsonObject legacy = legacy();
        Files.writeString(path, legacy.toString());
        var loaded = WaypointStorageV10Reader.loadV10(legacy);
        loaded.waypoints().get(0).setName("Changed");
        JsonObject root = save(loaded);
        WaypointStorageWriter.write(path, root);
        assertEquals(legacy.toString(), Files.readString(directory.resolve("overworld.json.pre-v11.bak")));
        loaded.waypoints().get(0).setName("Changed again");
        WaypointStorageWriter.write(path, save(loaded));
        assertEquals(legacy.toString(), Files.readString(directory.resolve("overworld.json.pre-v11.bak")));
        assertNotNull(WaypointStorage.tryLoad(path));
        // Historical readers traverse items only: changed clumps are absent, never loaded empty.
        JsonObject oldReaderView = root.deepCopy();
        oldReaderView.remove("v11Clumps");
        oldReaderView.remove("itemOrder");
        assertFalse(WaypointStorageV10Reader.loadV10(oldReaderView).clumpsById().containsKey("a"));
    }

    @Test void savingAfterRecoveryKeepsTheDamagedSourceAndTheReadableBackup() throws Exception {
        Path file = directory.resolve("overworld.json");
        Path backup = directory.resolve("overworld.json.bak");
        Path original = directory.resolve("overworld.json.pre-v11.bak");
        String contents = legacy().toString();
        Files.writeString(backup, contents);
        String damaged = "{\"items\":[";
        Files.writeString(file, damaged);

        var loaded = WaypointStorage.tryLoadWithBackups(file);
        assertNotNull(loaded);
        loaded.waypoints().get(0).setName("Repaired");
        JsonObject recovered = save(loaded);
        assertTrue(recovered.has("v11Clumps"));
        assertTrue(WaypointStorageWriter.write(file, recovered));

        var reopened = WaypointStorage.tryLoad(file);
        assertNotNull(reopened);
        assertEquals("Repaired", reopened.waypoints().get(0).getName());
        assertEquals(2, reopened.clumpsById().get("a").size());
        assertEquals(contents, Files.readString(backup));
        assertEquals(damaged, Files.readString(original));
    }

    @Test void writingCompactDataStillRefusesAnUnreadableSourceWithoutAUsableBackup() throws Exception {
        Path file = directory.resolve("overworld.json");
        String damaged = "{\"items\":[";
        Files.writeString(file, damaged);
        Files.writeString(directory.resolve("overworld.json.bak"), "not a dimension");
        var loaded = WaypointStorageV10Reader.loadV10(legacy());
        loaded.waypoints().get(0).setName("Replacement");

        assertFalse(WaypointStorageWriter.write(file, save(loaded)));
        assertEquals(damaged, Files.readString(file));
        assertFalse(Files.exists(directory.resolve("overworld.json.pre-v11.bak")));
    }

    private static JsonObject legacy() {
        WaypointManager manager = new WaypointManager();
        Waypoint a = manager.createWaypointWithId("a", BlockPos.ZERO, "First", 123, "stone", false, Waypoint.Type.CLUMP);
        Waypoint b = manager.createWaypointWithId("b", new BlockPos(4, 0, 0), "Second", 456, "stone", false, Waypoint.Type.CLUMP);
        Waypoint normal = manager.createWaypointWithId("normal", new BlockPos(8, 0, 0), "Normal", 789, "stone", false, Waypoint.Type.NORMAL);
        ClumpData ca = clump("a", 0), cb = clump("b", 4);
        return WaypointStorageSerializer.buildLegacyRoot(List.of(a, b, normal), Map.of("a", ca, "b", cb), Map.of(), Map.of());
    }

    private static ClumpData clump(String id, int x) {
        ClumpData result = new ClumpData(id);
        result.putMember(new ClumpData.Member(new BlockPos(x, 0, 0), "", 123, "stone"));
        result.putMember(new ClumpData.Member(new BlockPos(x + 1, 0, 0), "", 123, "stone"));
        return result;
    }

    private static JsonObject save(WaypointStorage.LoadResult loaded) {
        return WaypointStorageSerializer.buildRoot(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(),
            loaded.foldersById(), Set.of(), Set.of(), List.of());
    }

    @Test void onlyLegacySavesDropNumberedPlaceholderNames() {
        JsonObject current = legacy();
        for (var item : current.getAsJsonArray("items")) item.getAsJsonObject().addProperty("name", "WP 12");
        for (Waypoint waypoint : WaypointStorageV10Reader.loadV10(current).waypoints()) assertEquals("WP 12", waypoint.getName());

        var old = WaypointStorage.readDimension(new java.io.BufferedReader(new java.io.StringReader(
            "[{\"name\":\"WP 12\",\"x\":1,\"y\":2,\"z\":3}]")));
        assertEquals("", old.waypoints().get(0).getName());
    }
}
