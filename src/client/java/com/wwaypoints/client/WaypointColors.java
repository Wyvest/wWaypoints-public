package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class WaypointColors {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final int FORMAT_VERSION = 1;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public record Entry(String name, int rgb) {}

	private static final List<Entry> DEFAULT_WAYPOINT_PRESET = List.of(
		new Entry("White", 0xFFFFFF),
		new Entry("Black", 0x000000),
		new Entry("Red", 0xFF2D20),
		new Entry("Orange", 0xFF9F1C),
		new Entry("Yellow", 0xFFE330),
		new Entry("Green", 0x21D85B),
		new Entry("Aqua", 0x19B7FF),
		new Entry("Blue", 0x5D38FF),
		new Entry("Pink", 0xF044B7)
	);
	private static final List<Entry> DEFAULT_FOLDER_PRESET = List.of(
		new Entry("White", 0xFFFFFF),
		new Entry("Washed Black", 0x2B2A43),
		new Entry("Red", 0xE63232),
		new Entry("Orange", 0xF38C2C),
		new Entry("Yellow", 0xFFC043),
		new Entry("Lime", 0x21D85B),
		new Entry("Aqua", 0x57C4F5),
		new Entry("Purple", 0xB15AE9),
		new Entry("Pink", 0xF050D5)
	);
	private static final List<Entry> LEGACY_FOLDER_PRESET = List.of(
		new Entry("Slate", 0x101722),
		new Entry("Graphite", 0x2B313A),
		new Entry("Brick", 0x9D3B35),
		new Entry("Amber", 0xB87919),
		new Entry("Moss", 0x4E8A3A),
		new Entry("Teal", 0x2D8C8C),
		new Entry("Steel", 0x3E6FA8),
		new Entry("Violet", 0x6D55A8),
		new Entry("Rose", 0xA84F75)
	);
	public static final List<Entry> PRESET = Collections.unmodifiableList(DEFAULT_WAYPOINT_PRESET);

	private static boolean loaded;
	private static final List<Entry> waypointPreset = new ArrayList<>();
	private static final List<Entry> folderPreset = new ArrayList<>();

	private WaypointColors() {
	}

	private static Path getPath() {
		return WwPaths.configDir().resolve("colors").resolve("waypoint_menu_palettes.json");
	}

	public static synchronized List<Entry> waypointPreset() {
		ensureLoaded();
		return Collections.unmodifiableList(new ArrayList<>(waypointPreset));
	}

	public static synchronized List<Entry> folderPreset() {
		ensureLoaded();
		return Collections.unmodifiableList(new ArrayList<>(folderPreset));
	}

	public static synchronized int presetRgb(boolean folder, int index) {
		ensureLoaded();
		List<Entry> list = folder ? folderPreset : waypointPreset;
		if (index < 0 || index >= list.size()) {
			return defaultPresetRgb(folder, Math.max(0, Math.min(index, DEFAULT_WAYPOINT_PRESET.size() - 1)));
		}
		return list.get(index).rgb() & 0xFFFFFF;
	}

	public static synchronized int defaultPresetRgb(boolean folder, int index) {
		List<Entry> list = folder ? DEFAULT_FOLDER_PRESET : DEFAULT_WAYPOINT_PRESET;
		if (index < 0 || index >= list.size()) {
			return 0x000000;
		}
		return list.get(index).rgb() & 0xFFFFFF;
	}

	public static synchronized boolean presetMatchesDefault(boolean folder, int index) {
		return (presetRgb(folder, index) & 0xFFFFFF) == (defaultPresetRgb(folder, index) & 0xFFFFFF);
	}

	public static synchronized void setPresetRgb(boolean folder, int index, int rgb) {
		ensureLoaded();
		List<Entry> list = folder ? folderPreset : waypointPreset;
		List<Entry> defaults = folder ? DEFAULT_FOLDER_PRESET : DEFAULT_WAYPOINT_PRESET;
		if (index < 0 || index >= list.size() || index >= defaults.size()) {
			return;
		}
		Entry def = defaults.get(index);
		list.set(index, new Entry(def.name(), rgb & 0xFFFFFF));
		save();
	}

	public static synchronized void resetPresetRgb(boolean folder, int index) {
		setPresetRgb(folder, index, defaultPresetRgb(folder, index));
	}

	public static Entry findClosest(int rgb) {
		ensureLoaded();
		int base = rgb & 0xFFFFFF;
		Entry best = waypointPreset.getFirst();
		int bestDist = Integer.MAX_VALUE;
		for (Entry entry : waypointPreset) {
			int dist = distSq(base, entry.rgb());
			if (dist < bestDist) {
				bestDist = dist;
				best = entry;
			}
		}
		return best;
	}

	public static Entry next(int currentRgb) {
		ensureLoaded();
		if (waypointPreset.isEmpty()) {
			return new Entry("White", 0xFFFFFF);
		}
		int base = currentRgb & 0xFFFFFF;
		for (int i = 0; i < waypointPreset.size(); i++) {
			if ((waypointPreset.get(i).rgb() & 0xFFFFFF) == base) {
				return waypointPreset.get((i + 1) % waypointPreset.size());
			}
		}
		return waypointPreset.getFirst();
	}

	public static Entry randomDifferent(int currentRgb) {
		ensureLoaded();
		if (waypointPreset.isEmpty()) {
			return new Entry("White", 0xFFFFFF);
		}
		int base = currentRgb & 0xFFFFFF;
		if (waypointPreset.size() == 1) {
			return waypointPreset.getFirst();
		}

		Entry pick = waypointPreset.get(ThreadLocalRandom.current().nextInt(waypointPreset.size()));
		for (int attempts = 0; attempts < 8; attempts++) {
			if ((pick.rgb() & 0xFFFFFF) != base) {
				return pick;
			}
			pick = waypointPreset.get(ThreadLocalRandom.current().nextInt(waypointPreset.size()));
		}
		return pick;
	}

	private static synchronized void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		waypointPreset.clear();
		folderPreset.clear();
		waypointPreset.addAll(DEFAULT_WAYPOINT_PRESET);
		folderPreset.addAll(DEFAULT_FOLDER_PRESET);

		Path path = getPath();
		if (Files.exists(path)) {
			try (BufferedReader reader = Files.newBufferedReader(path)) {
				PaletteFile file = GSON.fromJson(reader, PaletteFile.class);
				if (file != null) {
					mergePalette(waypointPreset, DEFAULT_WAYPOINT_PRESET, file.waypointColors);
					mergePalette(folderPreset, DEFAULT_FOLDER_PRESET, file.folderColors, LEGACY_FOLDER_PRESET);
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to read waypoint color palettes {}", path, e);
			}
		}
	}

	private static void mergePalette(List<Entry> target, List<Entry> defaults, List<Integer> saved) {
		mergePalette(target, defaults, saved, List.of());
	}

	@SafeVarargs
	private static void mergePalette(List<Entry> target, List<Entry> defaults, List<Integer> saved, List<Entry>... legacyDefaults) {
		if (target == null || defaults == null || saved == null) return;
		for (int i = 0; i < Math.min(target.size(), saved.size()); i++) {
			Integer rgb = saved.get(i);
			if (rgb == null) continue;
			if (legacyDefaults != null) {
				boolean matchesLegacy = false;
				for (List<Entry> legacy : legacyDefaults) {
					if (legacy != null && i < legacy.size() && (rgb & 0xFFFFFF) == (legacy.get(i).rgb() & 0xFFFFFF)) {
						matchesLegacy = true;
						break;
					}
				}
				if (matchesLegacy) {
					continue;
				}
			}
			target.set(i, new Entry(defaults.get(i).name(), rgb & 0xFFFFFF));
		}
	}

	private static synchronized void save() {
		Path path = getPath();
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {
		}
		PaletteFile file = new PaletteFile();
		file.formatVersion = FORMAT_VERSION;
		file.waypointColors = toRgbList(waypointPreset);
		file.folderColors = toRgbList(folderPreset);

		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
		try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(file, writer);
		} catch (IOException e) {
			LOGGER.warn("Failed to write waypoint color palettes to {}", tmp, e);
			return;
		}
		try {
			if (Files.exists(path)) {
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			}
		} catch (IOException ignored) {
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException atomicMoveError) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException moveError) {
				LOGGER.warn("Failed to move waypoint color palettes save from {} to {}", tmp, path, moveError);
			}
		}
	}

	private static List<Integer> toRgbList(List<Entry> entries) {
		List<Integer> out = new ArrayList<>();
		for (Entry entry : entries) {
			out.add(entry != null ? (entry.rgb() & 0xFFFFFF) : 0x000000);
		}
		return out;
	}

	private static final class PaletteFile {
		int formatVersion = FORMAT_VERSION;
		List<Integer> waypointColors;
		List<Integer> folderColors;
	}

	private static int distSq(int a, int b) {
		int ar = (a >> 16) & 0xFF;
		int ag = (a >> 8) & 0xFF;
		int ab = a & 0xFF;
		int br = (b >> 16) & 0xFF;
		int bg = (b >> 8) & 0xFF;
		int bb = b & 0xFF;
		int dr = ar - br;
		int dg = ag - bg;
		int db = ab - bb;
		return dr * dr + dg * dg + db * db;
	}
}
