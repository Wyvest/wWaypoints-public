package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointCreationStyle;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListCreateActionsTest {
	@Test
	void newFolderIsNotOfferedInsideASystemFolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint deaths = manager.createEmptyFolder("Deaths", 0xFFFFFF);
		Waypoint hoplite = manager.createEmptyFolder("Hoplite", 0xFFFFFF);
		deaths.setIconId("minecraft:structure_void");
		hoplite.setIconId("wwaypoints:autopick");

		assertFalse(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.FOLDER, deaths.getId(), manager));
		assertFalse(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.FOLDER, hoplite.getId(), manager));
	}

	@Test
	void newFolderIsNotOfferedInsideASubfolder() {
		WaypointManager manager = new WaypointManager();
		Waypoint outer = manager.createEmptyFolder("Outer", 0xFFFFFF);
		Waypoint inner = manager.createEmptyFolder("Inner", 0xFFFFFF);
		manager.addMemberToFolder(outer, inner);

		assertTrue(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.ROOT, null, manager));
		assertTrue(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.FOLDER, outer.getId(), manager));
		assertFalse(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.FOLDER, inner.getId(), manager));
		assertFalse(WaypointListCreateActions.canCreateFolder(WaypointMenuNavigation.ScopeType.GROUP, "group", manager));
	}

	@Test
	void draftSetBackToGlobalValuesRemovesThePresetOverrides() {
		ModConfig config = new ModConfig();
		LabelPreset preset = preset(!config.renderThroughWalls);
		WaypointCreationStyle draft = WaypointCreationStyle.fromPreset(preset);
		draft.fillOpacityPercent = -1;
		draft.outlineOpacityPercent = -1;
		draft.blockThroughWalls = config.renderThroughWalls;

		Waypoint created = created(preset, draft, config);

		assertFalse(created.hasFillOpacityPercentOverride());
		assertFalse(created.hasOutlineOpacityPercentOverride());
		assertFalse(created.hasRenderThroughWallsOverride());
	}

	@Test
	void untouchedDraftKeepsThePresetOverrides() {
		ModConfig config = new ModConfig();
		for (boolean throughWalls : new boolean[] {true, false}) {
			LabelPreset preset = preset(throughWalls);

			Waypoint created = created(preset, WaypointCreationStyle.fromPreset(preset), config);

			assertEquals(50, created.getFillOpacityPercentOverride());
			assertEquals(60, created.getOutlineOpacityPercentOverride());
			assertEquals(throughWalls, created.getRenderThroughWallsOverride());
		}
	}

	@Test
	void appearanceOnlyDraftCountsAsInProgress() {
		assertTrue(WaypointListCreateActions.isDraftInProgress(false, true, "", "", "", ""));
		assertTrue(WaypointListCreateActions.isDraftInProgress(true, false, "Base", "", "", ""));
		assertFalse(WaypointListCreateActions.isDraftInProgress(true, false, "", "", "", ""));
		assertFalse(WaypointListCreateActions.isDraftInProgress(false, false, "", "", "", ""));
	}

	private static LabelPreset preset(boolean throughWalls) {
		LabelPreset preset = new LabelPreset();
		preset.fillOpacityPercent = 50;
		preset.outlineOpacityPercent = 60;
		preset.blockThroughWalls = throughWalls;
		return preset;
	}

	private static Waypoint created(LabelPreset preset, WaypointCreationStyle draft, ModConfig config) {
		Waypoint waypoint = new Waypoint("new", BlockPos.ZERO, "", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		WaypointLabelPresetService.applyPresetBlockProperties(waypoint, preset);
		WaypointListCreateActions.applyDraftStyleOverrides(waypoint, draft, config);
		return waypoint;
	}

	@Test
	void newBlockJoinsOnlyAnEditableClumpInTheOpenScope() {
		WaypointManager manager = new WaypointManager();
		BlockPos clumpPos = new BlockPos(10, 64, 10);
		Waypoint clump = manager.createWaypoint(clumpPos, "Clump", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.CLUMP);
		ClumpData data = manager.getClumpData(clump.getId());
		data.putMember(new ClumpData.Member(clumpPos, "", 0xFFFFFF, "minecraft:stone"));
		data.setOpen(true);
		Waypoint folder = manager.createEmptyFolder("Folder", 0xFFFFFF);
		manager.addMemberToFolder(folder, clump);
		Function<Waypoint, String> denial = waypoint -> manager.isLockedIncludingContainers(waypoint) ? "locked" : null;

		var open = WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> true, denial);
		assertSame(clump, open.clump());
		assertNull(open.denial());

		folder.setLocked(true);
		assertEquals("locked",
			WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> true, denial).denial());

		var outside = WaypointListCreateActions.adjacentClumpJoin(manager, clumpPos.above(), id -> false, denial);
		assertNull(outside.clump());
		assertNull(outside.denial());
	}
}
