package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class XaeroWaypointImporter {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "wwaypoints-xaero-import");
		t.setDaemon(true);
		return t;
	});

	private XaeroWaypointImporter() {}

	public enum Scope {
		CURRENT_WORLD,
		ALL_WORLDS
	}

	public enum DuplicateMode {
		SKIP,
		OVERWRITE_EXISTING
	}

	public record Profile(Path rootDir, String displayName) {}

	public record ScanResult(
		List<Profile> profiles,
		Map<Profile, ProfileScan> scansByProfile
	) {}

	public record ProfileScan(
		Map<WaypointStorage.DimensionKey, List<XaeroWaypointParser.Parsed>> byDimension,
		int failedLines
	) {
		public int total() {
			int n = 0;
			for (List<XaeroWaypointParser.Parsed> list : byDimension.values()) n += list.size();
			return n;
		}
	}

	public record ImportResult(int imported, int skippedDuplicates, int overwritten, int failedLines) {}

	public static CompletableFuture<ScanResult> scanAsync(Path xaeroRoot) {
		return CompletableFuture.supplyAsync(() -> scan(xaeroRoot), EXEC);
	}

	public static ScanResult scan(Path xaeroRoot) {
		List<Profile> profiles = discoverProfiles(xaeroRoot);
		LOGGER.info("Xaero scan: root={} profiles={}", xaeroRoot, profiles.size());
		Map<Profile, ProfileScan> scans = new HashMap<>();
		for (Profile p : profiles) {
			scans.put(p, scanProfile(p));
		}
		return new ScanResult(profiles, scans);
	}

	public static List<Profile> discoverProfiles(Path xaeroRoot) {
		List<Profile> out = new ArrayList<>();
		if (xaeroRoot == null || !Files.isDirectory(xaeroRoot)) {
			return out;
		}
		try (var stream = Files.list(xaeroRoot)) {
			stream.filter(Files::isDirectory).forEach(dir -> out.add(new Profile(dir, dir.getFileName().toString())));
		} catch (IOException ignored) {
		}
		return out;
	}

	private static ProfileScan scanProfile(Profile profile) {
		Map<WaypointStorage.DimensionKey, List<XaeroWaypointParser.Parsed>> byDim = new EnumMap<>(WaypointStorage.DimensionKey.class);
		for (WaypointStorage.DimensionKey k : WaypointStorage.DimensionKey.values()) {
			byDim.put(k, new ArrayList<>());
		}
		int[] failed = {0};
		if (profile == null || profile.rootDir == null || !Files.isDirectory(profile.rootDir)) {
			return new ProfileScan(byDim, failed[0]);
		}
		try (var walk = Files.walk(profile.rootDir, 16)) {
			walk.filter(Files::isRegularFile).forEach(p -> {
				String fn = p.getFileName() != null ? p.getFileName().toString().toLowerCase(Locale.ROOT) : "";
				if (!fn.endsWith(".txt")) return;
				WaypointStorage.DimensionKey dim = dimensionFromPath(p);
				try (BufferedReader reader = Files.newBufferedReader(p)) {
					String line;
					while ((line = reader.readLine()) != null) {
						String trimmed = line != null ? line.trim() : "";
						if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
							continue;
						}
						// Xaero minimap files contain many different record types; we only care about waypoint lines.
						if (!trimmed.toLowerCase(Locale.ROOT).startsWith("waypoint")) {
							continue;
						}
						XaeroWaypointParser.Parsed parsed = XaeroWaypointParser.parseLine(line);
						if (parsed == null) {
							failed[0]++;
							continue;
						}
						byDim.get(dim).add(parsed);
					}
				} catch (IOException e) {
					failed[0]++;
				} catch (Throwable t) {
					failed[0]++;
				}
			});
		} catch (IOException ignored) {
		}
		return new ProfileScan(byDim, failed[0]);
	}

	private static WaypointStorage.DimensionKey dimensionFromPath(Path file) {
		if (file == null) return WaypointStorage.DimensionKey.OVERWORLD;
		String s = file.toString().toLowerCase(Locale.ROOT);
		if (s.contains("dim-1") || s.contains("the_nether") || s.contains("nether")) {
			return WaypointStorage.DimensionKey.NETHER;
		}
		if (s.contains("dim1") || s.contains("the_end") || s.contains("end")) {
			return WaypointStorage.DimensionKey.END;
		}
		return WaypointStorage.DimensionKey.OVERWORLD;
	}

	public static ImportResult importIntoCurrentWorld(
		ScanResult scan,
		Scope scope,
		List<Profile> selectedProfiles,
		DuplicateMode duplicateMode,
		boolean createImportedGroup,
		String importedGroupName,
		List<String> applyTagIds
	) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return new ImportResult(0, 0, 0, 0);
		}

		String worldId = getWorldId();
		if (worldId == null || worldId.isBlank()) {
			return new ImportResult(0, 0, 0, 0);
		}

		List<Profile> profilesToUse = new ArrayList<>();
		if (scope == Scope.ALL_WORLDS) {
			if (selectedProfiles != null && !selectedProfiles.isEmpty()) {
				profilesToUse.addAll(selectedProfiles);
			} else {
				profilesToUse.addAll(scan.profiles());
			}
		} else {
			if (selectedProfiles != null && !selectedProfiles.isEmpty()) {
				profilesToUse.add(selectedProfiles.getFirst());
			}
		}
		if (profilesToUse.isEmpty()) {
			return new ImportResult(0, 0, 0, 0);
		}

		LOGGER.info(
			"Xaero import: world={} scope={} profiles={} duplicateMode={} group={} tags={}",
			worldId,
			scope,
			profilesToUse.size(),
			duplicateMode,
			createImportedGroup,
			applyTagIds != null ? applyTagIds.size() : 0
		);

		int imported = 0;
		int skipped = 0;
		int overwritten = 0;
		int failed = 0;
		for (Profile p : profilesToUse) {
			ProfileScan ps = scan.scansByProfile().get(p);
			if (ps != null) failed += ps.failedLines();
		}

		boolean reloadActiveAfter = false;
		for (WaypointStorage.DimensionKey dim : WaypointStorage.DimensionKey.values()) {
			Map<Profile, List<XaeroWaypointParser.Parsed>> sources = new HashMap<>();
			for (Profile p : profilesToUse) {
				ProfileScan ps = scan.scansByProfile().get(p);
				if (ps == null) continue;
				List<XaeroWaypointParser.Parsed> list = ps.byDimension.get(dim);
				if (list == null || list.isEmpty()) continue;
				sources.put(p, list);
			}
			if (sources.isEmpty()) continue;

			boolean active = dim.id.equals(wWaypointsClient.getActiveDimensionId());
			WaypointStorage.LoadResult loaded = WaypointStorage.load(worldId, dim);
			WaypointManager mgr = new WaypointManager();
			mgr.replaceAll(loaded.waypoints(), loaded.trapsById(), loaded.clumpsById(), loaded.groupsById());
			Waypoint importedGroup = null;
			String safeGroupName = importedGroupName != null ? importedGroupName.trim() : "";
			if (safeGroupName.isEmpty()) {
				safeGroupName = "Xaero Import";
			}

			for (List<XaeroWaypointParser.Parsed> list : sources.values()) {
				for (XaeroWaypointParser.Parsed wp : list) {
					if (wp == null) continue;
					BlockPos pos = new BlockPos(wp.x(), wp.y(), wp.z());
					Waypoint existingAt = mgr.getWaypointAt(pos);
					if (existingAt != null) {
						if (duplicateMode == DuplicateMode.OVERWRITE_EXISTING && existingAt.getType() == Waypoint.Type.NORMAL) {
							existingAt.setName(wp.name());
							if (wp.rgb() != null) {
								existingAt.setColor(wp.rgb());
							}
							applyMinimapImportStyle(existingAt);
							existingAt.setLocked(true);
							if (applyTagIds != null) {
								for (String tagId : applyTagIds) {
									existingAt.addCustomTagId(tagId);
								}
							}
							if (createImportedGroup) {
								if (importedGroup == null) {
									importedGroup = findOrCreateImportedGroup(mgr, safeGroupName, pos);
								}
								if (importedGroup != null) {
									mgr.addMemberToGroup(importedGroup, existingAt);
								}
							}
							overwritten++;
						} else {
							skipped++;
						}
						continue;
					}

					int rgb = wp.rgb() != null ? (wp.rgb() & 0xFFFFFF) : 0xFFFFFF;
					Waypoint created = mgr.createWaypoint(pos, wp.name(), rgb, "minecraft:grass_block", true, Waypoint.Type.NORMAL);
					applyMinimapImportStyle(created);
					if (applyTagIds != null) {
						for (String tagId : applyTagIds) {
							created.addCustomTagId(tagId);
						}
					}
					if (createImportedGroup) {
						if (importedGroup == null) {
							importedGroup = findOrCreateImportedGroup(mgr, safeGroupName, pos);
						}
						if (importedGroup != null) {
							mgr.addMemberToGroup(importedGroup, created);
						}
					}
					imported++;
				}
			}

			WaypointStorage.save(
				worldId,
				dim,
				mgr.getInternal(),
				mgr.getTrapsByIdInternal(),
				mgr.getClumpsByIdInternal(),
				mgr.getGroupsByIdInternal()
			);
			if (active) {
				reloadActiveAfter = true;
			}
		}

		if (reloadActiveAfter) {
			// Import runs off-thread; apply the saved result back into the live manager on the client thread.
			Minecraft.getInstance().execute(wWaypointsClient::reloadActiveDimensionWaypoints);
		}

		LOGGER.info(
			"Xaero import done: imported={} skippedDuplicates={} overwritten={} failedLines={}",
			imported,
			skipped,
			overwritten,
			failed
		);
		return new ImportResult(imported, skipped, overwritten, failed);
	}

	private static Waypoint findOrCreateImportedGroup(WaypointManager mgr, String name, BlockPos pos) {
		if (mgr == null) return null;
		String n = name != null ? name.trim() : "";
		if (n.isEmpty()) n = "Xaero Import";
		for (Waypoint wp : mgr.getWaypoints()) {
			if (wp == null || wp.getType() != Waypoint.Type.GROUP) continue;
			String wn = wp.getName() != null ? wp.getName().trim() : "";
			if (!wn.isEmpty() && wn.equalsIgnoreCase(n)) {
				return wp;
			}
		}
		BlockPos safePos = pos != null ? pos : BlockPos.ZERO;
		return mgr.createEmptyGroup(n, safePos, 0xAAAAAA);
	}

	private static void applyCreateDefaults(Waypoint waypoint, BlockPos pos, boolean activeDimensionLoaded) {
		if (waypoint == null) {
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		Waypoint.LabelType type = cfg != null && cfg.defaultLabelType != null ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
		waypoint.setLabelType(type);
		if (type == Waypoint.LabelType.ICON) {
			Waypoint.IconLabelMode mode = cfg != null && cfg.defaultIconLabelMode != null ? cfg.defaultIconLabelMode : Waypoint.IconLabelMode.BLOCK;
			waypoint.setIconLabelMode(mode);
		}
		if (activeDimensionLoaded && pos != null) {
			String iconId = iconIdForLoadedWorldBlock(pos);
			if (iconId != null && !iconId.isBlank()) {
				waypoint.setIconId(iconId);
			}
		}
	}

	private static void applyMinimapImportStyle(Waypoint waypoint) {
		if (waypoint == null) return;
		waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
		waypoint.setLabelType(Waypoint.LabelType.TEXT);
		waypoint.setFillOpacityPercentOverride(0);
		waypoint.setOutlineOpacityPercentOverride(0);
		waypoint.setLocked(true);
	}

	private static String iconIdForLoadedWorldBlock(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || pos == null) {
			return "minecraft:grass_block";
		}
		try {
			var state = mc.level.getBlockState(pos);
			var fluid = state.getFluidState();
			if (fluid != null && !fluid.isEmpty()) {
				if (fluid.is(Fluids.WATER) || fluid.is(Fluids.FLOWING_WATER)) {
					var id = BuiltInRegistries.ITEM.getKey(Items.WATER_BUCKET);
					return id != null ? id.toString() : "minecraft:water_bucket";
				}
				if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA)) {
					var id = BuiltInRegistries.ITEM.getKey(Items.LAVA_BUCKET);
					return id != null ? id.toString() : "minecraft:lava_bucket";
				}
			}
			var item = state.getBlock().asItem();
			if (item == null || item == Items.AIR) {
				item = Items.GRASS_BLOCK;
			}
			var id = BuiltInRegistries.ITEM.getKey(item);
			return id != null ? id.toString() : "minecraft:grass_block";
		} catch (Throwable t) {
			return "minecraft:grass_block";
		}
	}

	private static String getWorldId() {
		return wWaypointsClient.getCurrentWorldId();
	}
}
