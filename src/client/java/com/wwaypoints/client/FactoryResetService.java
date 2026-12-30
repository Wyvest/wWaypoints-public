package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPresetStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Deletes all persistent data owned by wWaypoints.
 */
public final class FactoryResetService {
	private static final List<String> LEGACY_CLIENT_FILES = List.of(
		"wwaypoints.json",
		"wwaypoints_label_presets.json",
		"wwaypoints_templates.json"
	);

	private FactoryResetService() {
	}

	public record Result(boolean success, List<Path> failedPaths) {
		public Result {
			failedPaths = failedPaths != null ? List.copyOf(failedPaths) : List.of();
		}
	}

	public static Result deleteAllPersistentData() {
		List<Path> failed = new ArrayList<>();
		WaypointSaveQueue.forgetFailedSaves();
		deleteOwnedBaseDir(failed);
		deleteLegacyClientFiles(failed);
		return new Result(failed.isEmpty(), failed);
	}

	/** Rebuilds the persisted label defaults after a successful data deletion. */
	public static void restoreShippingLabelDefaults(ModConfig config) {
		LabelPresetStore.clearCacheForFactoryReset();
		LabelPresetStore.resetToShippingDefaults();
		StartupStateService.syncActivePresetState(config);
	}

	private static void deleteOwnedBaseDir(List<Path> failed) {
		Path base = ModPaths.baseDir().toAbsolutePath().normalize();
		Path name = base.getFileName();
		if (name == null || !"wwaypoints".equalsIgnoreCase(name.toString())) {
			failed.add(base);
			return;
		}
		deleteRecursively(base, failed);
	}

	private static void deleteLegacyClientFiles(List<Path> failed) {
		Path legacyConfigDir = ModPaths.legacyConfigDir().toAbsolutePath().normalize();
		for (String name : LEGACY_CLIENT_FILES) {
			deleteFileIfExists(legacyConfigDir.resolve(name), failed);
			deleteFileIfExists(legacyConfigDir.resolve(name + ".bak"), failed);
			deleteFileIfExists(legacyConfigDir.resolve(name + ".tmp"), failed);
		}
	}

	private static void deleteRecursively(Path root, List<Path> failed) {
		if (!Files.exists(root)) {
			return;
		}
		try (Stream<Path> stream = Files.walk(root)) {
			for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
				deleteFileIfExists(path, failed);
			}
		} catch (IOException e) {
			failed.add(root);
		}
	}

	private static void deleteFileIfExists(Path path, List<Path> failed) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException e) {
			failed.add(path);
		}
	}
}
