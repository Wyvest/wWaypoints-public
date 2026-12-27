package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.WaypointStorage;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class XaeroImportSessionTest {
	private static XaeroWaypointImporter.Profile source(String key) {
		return new XaeroWaypointImporter.Profile(Path.of(key), key, key);
	}
	private static XaeroWaypointImporter.ProfileScan parsed(boolean usable) {
		var dimensions = new EnumMap<WaypointStorage.DimensionKey, List<XaeroWaypointParser.Parsed>>(WaypointStorage.DimensionKey.class);
		for (var key : WaypointStorage.DimensionKey.values()) dimensions.put(key, List.of());
		if (usable) dimensions.put(WaypointStorage.DimensionKey.OVERWORLD,
			List.of(new XaeroWaypointParser.Parsed("Home", 1, 64, 2, 123, false)));
		return new XaeroWaypointImporter.ProfileScan(dimensions, 0, false);
	}
	private static XaeroWaypointImporter.ScanResult scan(XaeroWaypointImporter.Profile source, boolean usable) {
		return new XaeroWaypointImporter.ScanResult(List.of(source), Map.of(source, parsed(usable)));
	}

	@Test void zeroWaypointFoldersNeverExposeImportOptions() {
		var state = new XaeroImportSession();
		var empty = source("empty");
		state.finishScan(state.beginScan(), scan(empty, false), empty, null);
		assertTrue(state.sources.isEmpty());
		assertFalse(state.hasSource());
		assertThrows(IllegalStateException.class, state::beginImport);
	}

	@Test void otherWorldNeedsAnExplicitChoiceAndCurrentWorldCanBeDetected() {
		var state = new XaeroImportSession();
		var other = source("other");
		state.finishScan(state.beginScan(), scan(other, true), null, null);
		assertEquals(List.of(other), state.sources);
		assertFalse(state.hasSource());
		state.select(other);
		assertTrue(state.hasSource());
		var current = new XaeroImportSession();
		current.finishScan(current.beginScan(), scan(other, true), other, null);
		assertTrue(current.hasSource());
	}

	@Test void rescanningRetainsOnlyAStillUsableSelection() {
		var state = new XaeroImportSession();
		var source = source("world");
		state.finishScan(state.beginScan(), scan(source, true), source, null);
		state.finishScan(state.beginScan(), scan(source, true), null, null);
		assertTrue(state.hasSource());
		state.finishScan(state.beginScan(), scan(source, false), source, null);
		assertFalse(state.hasSource());
	}

	@Test void failureIsStableAndOlderCompletionCannotReplaceANewScan() {
		var state = new XaeroImportSession();
		long old = state.beginScan(), next = state.beginScan();
		var source = source("world");
		state.finishScan(old, scan(source, true), source, null);
		assertEquals(XaeroImportSession.Phase.SCANNING, state.phase);
		state.finishScan(next, null, null, new IllegalStateException("fixture"));
		assertEquals(XaeroImportSession.Phase.SCAN_FAILED, state.phase);
		assertFalse(state.busy());
		assertFalse(state.hasSource());
		assertNotNull(state.notice);
	}

	@Test void importFailureReleasesBusyStateAndSupportsRetry() {
		var state = new XaeroImportSession();
		var source = source("world");
		state.finishScan(state.beginScan(), scan(source, true), source, null);
		long request = state.beginImport();
		assertTrue(state.busy());
		state.finishImport(request, null, new IllegalStateException("fixture"));
		assertFalse(state.busy());
		assertTrue(state.hasSource());
		assertEquals(XaeroImportSession.Phase.IMPORT_FAILED, state.phase);
		assertFalse(state.notice.contains("fixture"));
		state.finishImport(state.beginImport(), null, new java.util.concurrent.CompletionException(
			new XaeroImportTarget.Failure("Could not save Nether waypoints.")));
		assertEquals("Could not save Nether waypoints. Check the destination before retrying.", state.notice);
		state.finishImport(state.beginImport(), new XaeroWaypointImporter.ImportResult(1, 2, 3, 0), null);
		assertEquals(XaeroImportSession.Phase.COMPLETE, state.phase);
		assertEquals("1 imported, 2 skipped, 3 replaced.", state.notice);
	}

	@Test void aSaveWithOnlyCustomDimensionsIsNotReportedAsMissing() {
		var source = source("world");
		var custom = new XaeroWaypointImporter.ProfileScan(parsed(false).byDimension(), 3, true);
		var state = new XaeroImportSession();
		state.finishScan(state.beginScan(), new XaeroWaypointImporter.ScanResult(List.of(source), Map.of(source, custom)), source, null);
		assertTrue(state.onlyUnsupportedDimensions());
		state.finishScan(state.beginScan(), scan(source, false), source, null);
		assertFalse(state.onlyUnsupportedDimensions());
		state.finishScan(state.beginScan(), scan(source, true), source, null);
		assertFalse(state.onlyUnsupportedDimensions());
	}
}
