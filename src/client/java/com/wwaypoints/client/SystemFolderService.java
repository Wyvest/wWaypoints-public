package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.function.Predicate;

public final class SystemFolderService {
	private static final int DEATH_WAYPOINT_COLOR = 0xC8C8C8;
	private static final String DEATHS_FOLDER_NAME = "Deaths";
	private static final String DEATHS_FOLDER_ICON_ID = "minecraft:structure_void";
	private static final String DEATHS_FOLDER_ICON_ID_LEGACY = "wwaypoints:deaths_folder";
	private static final String HOPLITE_FOLDER_NAME = "Hoplite";
	private static final String HOPLITE_FOLDER_ICON_ID = "wwaypoints:autopick";
	private static final int HOPLITE_FOLDER_COLOR = 0xFF8A00;

	private SystemFolderService() {
	}

	public static boolean isDeathsFolder(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.FOLDER
			&& (DEATHS_FOLDER_ICON_ID.equals(waypoint.getIconId()) || DEATHS_FOLDER_ICON_ID_LEGACY.equals(waypoint.getIconId()));
	}

	public static boolean isHopliteFolder(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.FOLDER
			&& (HOPLITE_FOLDER_NAME.equals(waypoint.getName()) || HOPLITE_FOLDER_ICON_ID.equals(waypoint.getIconId()));
	}

	public static boolean isHopliteFolderMemberAllowed(Waypoint waypoint, Predicate<Waypoint> hopliteWaypointMatcher) {
		if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER || waypoint.getType() == Waypoint.Type.GROUP) {
			return false;
		}
		if (hopliteWaypointMatcher != null && hopliteWaypointMatcher.test(waypoint)) {
			return true;
		}
		return isManualHopliteOriginWaypoint(waypoint);
	}

	public static boolean isManualHopliteOriginWaypoint(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.NORMAL
			&& !waypoint.isDeathWaypoint()
			&& waypoint.getPosition() != null
			&& waypoint.getPosition().getX() == 0
			&& waypoint.getPosition().getZ() == 0;
	}

	public static boolean syncDeathsFolder(WaypointManager manager, boolean enabled, Predicate<Waypoint> deathWaypointMatcher) {
		if (manager == null) {
			return false;
		}

		ArrayList<Waypoint> deaths = collectNormalWaypoints(manager, deathWaypointMatcher);
		Waypoint deathsFolder = findSystemFolder(manager, SystemFolderService::isDeathsFolder);

		if (!enabled || deaths.isEmpty()) {
			if (deathsFolder == null) {
				return false;
			}
			manager.removeWaypoint(deathsFolder);
			return true;
		}

		boolean changed = false;
		if (deathsFolder == null) {
			deathsFolder = manager.createEmptyFolder(DEATHS_FOLDER_NAME, DEATH_WAYPOINT_COLOR);
			deathsFolder.setIconId(DEATHS_FOLDER_ICON_ID);
			changed = true;
		} else {
			if (!DEATHS_FOLDER_ICON_ID.equals(deathsFolder.getIconId())) {
				deathsFolder.setIconId(DEATHS_FOLDER_ICON_ID);
				changed = true;
			}
			if (!DEATHS_FOLDER_NAME.equals(deathsFolder.getName())) {
				deathsFolder.setName(DEATHS_FOLDER_NAME);
				changed = true;
			}
			if ((deathsFolder.getColor() & 0xFFFFFF) != (DEATH_WAYPOINT_COLOR & 0xFFFFFF)) {
				deathsFolder.setColor(DEATH_WAYPOINT_COLOR);
				changed = true;
			}
		}
		if (manager.getFolderIdForWaypoint(deathsFolder.getId()) != null) {
			manager.removeWaypointFromFolder(deathsFolder.getId());
			changed = true;
		}

		changed |= pruneFolderMembers(manager, deathsFolder, deathWaypointMatcher);
		changed |= addMissingFolderMembers(manager, deathsFolder, deaths);
		return changed;
	}

	public static boolean syncHopliteFolder(WaypointManager manager, boolean enabled, Predicate<Waypoint> hopliteWaypointMatcher) {
		if (manager == null) {
			return false;
		}

		ArrayList<Waypoint> hopliteWaypoints = collectNormalWaypoints(manager, hopliteWaypointMatcher);
		Waypoint folder = findSystemFolder(manager, SystemFolderService::isHopliteFolder);

		if (!enabled || hopliteWaypoints.isEmpty()) {
			if (folder == null) {
				return false;
			}
			manager.removeWaypoint(folder);
			return true;
		}

		boolean changed = false;
		if (folder == null) {
			folder = manager.createEmptyFolder(HOPLITE_FOLDER_NAME, HOPLITE_FOLDER_COLOR);
			folder.setIconId(HOPLITE_FOLDER_ICON_ID);
			changed = true;
		} else {
			if (!HOPLITE_FOLDER_NAME.equals(folder.getName())) {
				folder.setName(HOPLITE_FOLDER_NAME);
				changed = true;
			}
			if (!HOPLITE_FOLDER_ICON_ID.equals(folder.getIconId())) {
				folder.setIconId(HOPLITE_FOLDER_ICON_ID);
				changed = true;
			}
			if ((folder.getColor() & 0xFFFFFF) != (HOPLITE_FOLDER_COLOR & 0xFFFFFF)) {
				folder.setColor(HOPLITE_FOLDER_COLOR);
				changed = true;
			}
		}
		if (manager.getFolderIdForWaypoint(folder.getId()) != null) {
			manager.removeWaypointFromFolder(folder.getId());
			changed = true;
		}

		if (folder.hasSourcePresetId() || folder.hasLabelComposition() || folder.hasLabelGlobals()) {
			folder.clearSourcePresetId();
			folder.clearLabelComposition();
			folder.clearLabelGlobals();
			folder.setLabelType(Waypoint.LabelType.TEXT);
			changed = true;
		}

		changed |= pruneFolderMembers(manager, folder, waypoint -> isHopliteFolderMemberAllowed(waypoint, hopliteWaypointMatcher));
		changed |= addMissingFolderMembers(manager, folder, hopliteWaypoints);
		return changed;
	}

	private static ArrayList<Waypoint> collectNormalWaypoints(WaypointManager manager, Predicate<Waypoint> matcher) {
		ArrayList<Waypoint> matches = new ArrayList<>();
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
				continue;
			}
			if (matcher.test(waypoint)) {
				matches.add(waypoint);
			}
		}
		return matches;
	}

	private static Waypoint findSystemFolder(WaypointManager manager, Predicate<Waypoint> folderMatcher) {
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (folderMatcher.test(waypoint)) {
				return waypoint;
			}
		}
		return null;
	}

	private static boolean pruneFolderMembers(WaypointManager manager, Waypoint folder, Predicate<Waypoint> memberMatcher) {
		boolean changed = false;
		FolderData data = manager.getFolderData(folder.getId());
		if (data != null) {
			for (String memberId : new ArrayList<>(data.getMemberIds())) {
				if (memberId == null) {
					continue;
				}
				Waypoint member = manager.getById(memberId);
				if (member == null || member.getType() != Waypoint.Type.NORMAL || !memberMatcher.test(member)) {
					manager.removeWaypointFromFolder(memberId);
					changed = true;
				}
			}
		}
		return changed;
	}

	private static boolean addMissingFolderMembers(WaypointManager manager, Waypoint folder, ArrayList<Waypoint> members) {
		boolean changed = false;
		for (Waypoint waypoint : members) {
			if (waypoint == null) {
				continue;
			}
			if (!folder.getId().equals(manager.getFolderIdForWaypoint(waypoint.getId()))) {
				manager.addMemberToFolder(folder, waypoint);
				changed = true;
			}
		}
		return changed;
	}
}
