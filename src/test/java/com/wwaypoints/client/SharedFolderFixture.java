package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;

/** A shared folder "root" holding the waypoint "home", as two players' clients would each have it. */
public final class SharedFolderFixture {
	private SharedFolderFixture() { }

	public static WaypointManager folder(String name) {
		var manager = new WaypointManager();
		manager.createWaypointWithId("root", BlockPos.ZERO, name, 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.FOLDER);
		add(manager, "home", "Home");
		return manager;
	}

	/** Adds the kinds of waypoints whose saved form differs most from what is shared. */
	public static void addVariety(WaypointManager manager) {
		LabelComposition style = LabelCompositions.defaultComposition();
		style.groupOffsetX = 0.1F;
		Waypoint styled = add(manager, "styled", "Styled");
		styled.setLabelType(Waypoint.LabelType.STYLIST);
		styled.setLabelComposition(style);
		styled.setLabelGlobals(new LabelGlobals());
		styled.setColorHsv(211.7F, 0.33F, 0.71F);
		styled.setHidden(true);
		Waypoint clump = manager.createWaypointWithId("clump", BlockPos.ZERO, "Tower", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.CLUMP);
		manager.addMemberToClump(clump, new BlockPos(0, 64, 0), "");
		manager.addMemberToClump(clump, new BlockPos(0, 65, 0), "Top");
		manager.addMemberToFolder(manager.getById("root"), clump);
		Waypoint nested = manager.createWaypointWithId("nested", BlockPos.ZERO, "Nested", 0x55AAFF, "minecraft:grass_block", true, Waypoint.Type.FOLDER);
		manager.addMemberToFolder(manager.getById("root"), nested);
		Waypoint group = manager.createEmptyGroup("Group", new BlockPos(3, 64, 3), 0x55AAFF);
		manager.addMemberToFolder(manager.getById("root"), group);
	}

	/** Saves the waypoints and reads them back, as closing and starting the game does. */
	public static void reload(WaypointManager manager) {
		String dimension = "minecraft:overworld";
		WaypointStorage.saveByDimensionId("sp_Reload", dimension, manager.getWaypoints(), manager.getClumpsByIdInternal(),
			manager.getGroupsByIdInternal(), manager.getFoldersByIdInternal(), java.util.Set.of(), java.util.Set.of(), java.util.List.of());
		var loaded = WaypointStorage.loadByDimensionId("sp_Reload", dimension);
		manager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
	}

	public static Waypoint add(WaypointManager manager, String id, String name) {
		var waypoint = manager.createWaypointWithId(id, new BlockPos(id.length(), 64, 0), name, 0x55AAFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(manager.getById("root"), waypoint);
		return waypoint;
	}
}
