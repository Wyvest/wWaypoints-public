package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Death waypoints switch applies to every saved dimension, not only the three vanilla ones. */
class DeathWaypointToggleDimensionsTest {
	private static final String WORLD = "toggle-test";
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final String MOON = "my_mod:moon/base";

	private final WaypointStorage.WorldLocation previous = WaypointStorage.getActiveLocation();
	private final ModConfig config = new ModConfig();
	private final WaypointManager active = new WaypointManager();
	private String activeDimension = OVERWORLD;
	private int activeSaves;
	@TempDir Path directory;

	@BeforeEach
	void prepare() {
		ModPaths.setGameDirOverrideForTests(directory);
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "Toggle test"));
		config.deathWaypointsAutoHiddenIds = new ArrayList<>();
	}

	@AfterEach
	void restore() {
		WaypointStorage.flushPendingSaves();
		WaypointStorage.setActiveLocation(previous);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void theSwitchReachesModdedDimensionsInBothDirections() {
		save(MOON, waypoint("moon-death", true), waypoint("moon-home", false));

		toggle(false);
		assertTrue(hidden(MOON, "moon-death"));
		assertFalse(hidden(MOON, "moon-home"));
		assertEquals(List.of("moon-death"), config.deathWaypointsAutoHiddenIds);

		toggle(true);
		assertFalse(hidden(MOON, "moon-death"));
		assertEquals(List.of(), config.deathWaypointsAutoHiddenIds);
	}

	@Test
	void aDeathThePlayerHidStaysHidden() {
		Waypoint hidden = waypoint("moon-death", true);
		hidden.setHidden(true);
		save(MOON, hidden);
		toggle(false);
		toggle(true);
		assertTrue(hidden(MOON, "moon-death"));
	}

	@Test
	void vanillaDimensionsAreStillUpdatedAlsoFromAModdedOne() {
		save(OVERWORLD, waypoint("home-death", true));
		save(NETHER, waypoint("nether-death", true));
		activeDimension = MOON;
		toggle(false);
		assertTrue(hidden(OVERWORLD, "home-death"));
		assertTrue(hidden(NETHER, "nether-death"));
	}

	@Test
	void theOpenDimensionIsSavedOnlyThroughItsLiveList() throws Exception {
		for (String open : List.of(OVERWORLD, MOON)) {
			activeDimension = open;
			activeSaves = 0;
			save(open, waypoint("saved-death", true));
			byte[] before = Files.readAllBytes(file(open));
			active.replaceAll(List.of(waypoint("live-death", true)), Map.of(), Map.of(), Map.of());
			toggle(false);
			assertTrue(active.getById("live-death").isHidden());
			assertEquals(1, activeSaves);
			assertArrayEquals(before, Files.readAllBytes(file(open)), open);
			Files.delete(file(open));
		}
	}

	@Test
	void unreadableAndUnaffectedFilesAreLeftAloneAndNoneAreCreated() throws Exception {
		save(MOON, waypoint("moon-home", false));
		Path damaged = file("my_mod:mars");
		Files.writeString(damaged, "{damaged");
		byte[] moon = Files.readAllBytes(file(MOON));
		Set<Path> before = saved(damaged.getParent());
		toggle(false);
		toggle(true);
		assertArrayEquals(moon, Files.readAllBytes(file(MOON)));
		assertEquals("{damaged", Files.readString(damaged));
		assertEquals(before, saved(damaged.getParent()));
	}

	private static Set<Path> saved(Path directory) throws Exception {
		try (Stream<Path> files = Files.walk(directory)) {
			return Set.copyOf(files.toList());
		}
	}

	private void toggle(boolean enabled) {
		new DeathWaypointRuntime(context()).syncHiddenStateAfterToggle(enabled);
	}

	private static Path file(String dimension) {
		return WaypointStorage.getPathForDimensionId(WORLD, dimension);
	}

	private static boolean hidden(String dimension, String id) {
		return WaypointStorage.loadByDimensionId(WORLD, dimension).waypoints().stream()
			.filter(waypoint -> id.equals(waypoint.getId())).findFirst().orElseThrow().isHidden();
	}

	private static void save(String dimension, Waypoint... waypoints) {
		WaypointStorage.saveByDimensionId(WORLD, dimension, List.of(waypoints), Map.of(), Map.of(), Map.of(),
			Set.of(), Set.of(), List.of());
	}

	private static Waypoint waypoint(String id, boolean death) {
		Waypoint waypoint = new Waypoint(id, new BlockPos(id.hashCode() % 1000, 64, 0), id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setDeathWaypoint(death);
		return waypoint;
	}

	private DeathWaypointRuntime.Context context() {
		return new DeathWaypointRuntime.Context() {
			@Override public WaypointManager activeManager() { return active; }
			@Override public ModConfig config() { return config; }
			@Override public String currentWorldId() { return WORLD; }
			@Override public String activeDimensionId() { return activeDimension; }
			@Override public String resolveDimensionId(Minecraft client) { return activeDimension; }
			@Override public String canonicalizeDimensionId(String raw) { return raw; }
			@Override public boolean syncDeathsFolder(WaypointManager manager, boolean enabled) {
				return SystemFolderService.syncDeathsFolder(manager, enabled, DeathWaypointService::isDeathWaypointLike);
			}
			@Override public void saveWaypoints() { activeSaves++; }
			@Override public void saveConfig() { }
		};
	}
}
