package com.wwaypoints.importers.xaero;

import java.util.List;
import java.util.Objects;

/** Source eligibility and asynchronous progress, independent of widgets and Minecraft screens. */
final class XaeroImportSession {
	enum Phase { IDLE, SCANNING, READY, SCAN_FAILED, IMPORTING, IMPORT_FAILED, COMPLETE }
	Phase phase = Phase.IDLE;
	XaeroWaypointImporter.ScanResult scan;
	XaeroWaypointImporter.Profile selected;
	List<XaeroWaypointImporter.Profile> sources = List.of();
	String notice;
	private String previousKey;
	private long generation;

	boolean busy() { return phase == Phase.SCANNING || phase == Phase.IMPORTING; }
	boolean hasSource() { return selected != null && count(selected) > 0; }
	/** Waypoints were found, but only in dimensions the import cannot target. */
	boolean onlyUnsupportedDimensions() {
		return scan != null && sources.isEmpty()
			&& scan.scansByProfile().values().stream().anyMatch(XaeroWaypointImporter.ProfileScan::hasUnsupportedDimensions);
	}
	int count(XaeroWaypointImporter.Profile source) {
		var parsed = scan == null || source == null ? null : scan.scansByProfile().get(source);
		return parsed == null ? 0 : parsed.total();
	}
	long beginScan() {
		if (selected != null) previousKey = selected.folderKey();
		phase = Phase.SCANNING;
		notice = null;
		scan = null;
		selected = null;
		sources = List.of();
		return ++generation;
	}
	void finishScan(long request, XaeroWaypointImporter.ScanResult result, XaeroWaypointImporter.Profile current, Throwable failure) {
		if (request != generation) return;
		if (failure != null || result == null) {
			phase = Phase.SCAN_FAILED;
			notice = "Could not read Xaero saves. Try scanning again.";
			return;
		}
		scan = result;
		sources = result.profiles().stream().filter(source -> count(source) > 0).toList();
		selected = sources.stream().filter(source -> Objects.equals(source.folderKey(), previousKey)).findFirst()
			.orElse(sources.contains(current) ? current : null);
		phase = Phase.READY;
	}
	void select(XaeroWaypointImporter.Profile source) {
		if (busy()) return;
		selected = sources.contains(source) ? source : null;
		notice = null;
		phase = Phase.READY;
	}
	long beginImport() {
		if (!hasSource() || busy()) throw new IllegalStateException("Choose a usable Xaero source first");
		phase = Phase.IMPORTING;
		notice = "Importing waypoints...";
		return ++generation;
	}
	void finishImport(long request, XaeroWaypointImporter.ImportResult result, Throwable failure) {
		if (request != generation) return;
		if (failure != null || result == null) {
			phase = Phase.IMPORT_FAILED;
			Throwable cause = failure instanceof java.util.concurrent.CompletionException ? failure.getCause() : failure;
			String reason = cause instanceof XaeroImportTarget.Failure ? cause.getMessage() : "Import failed.";
			notice = reason + " Check the destination before retrying.";
			return;
		}
		phase = Phase.COMPLETE;
		notice = result.imported() + " imported, " + result.skippedDuplicates() + " skipped, "
			+ result.overwritten() + " replaced" + (result.failedLines() > 0 ? ", " + result.failedLines() + " unreadable" : "") + ".";
	}
}
