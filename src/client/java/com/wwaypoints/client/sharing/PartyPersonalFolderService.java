package com.wwaypoints.client.sharing;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;

import java.util.List;
import java.util.regex.Pattern;

/** Owns the per-player folder nested directly inside the transient Party Folder. */
public final class PartyPersonalFolderService {
	public static final String READ_ONLY_MESSAGE = "Only this Party Folder member can change their personal folder.";
	private static final Pattern MINECRAFT_USERNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

	private PartyPersonalFolderService() {
	}

	static Waypoint findOrCreate(
		WaypointManager manager,
		ModConfig config,
		Waypoint partyFolder,
		String username
	) {
		String normalizedUsername = normalizeUsername(username);
		if (manager == null || config == null || partyFolder == null
			|| partyFolder.getType() != Waypoint.Type.FOLDER || normalizedUsername.isEmpty()) {
			return null;
		}
		Waypoint existing = find(manager, partyFolder.getId(), normalizedUsername);
		if (existing != null) {
			return existing;
		}
		Waypoint created = manager.createEmptyFolder(normalizedUsername, config.hoplitePartyPersonalFolderColor);
		if (created == null || !manager.addMemberToFolder(partyFolder, created)) {
			if (created != null) manager.removeWaypoint(created);
			return null;
		}
		return created;
	}

	public static boolean rememberEditedColor(
		WaypointManager manager,
		ModConfig config,
		List<Waypoint> editedWaypoints
	) {
		PartySyncService service = PartySyncService.get();
		PartySyncService.Info party = service.snapshot();
		if (!service.onCurrentNetwork() || !party.active()) {
			return false;
		}
		return rememberEditedColor(
			manager, config, editedWaypoints, party.localFolderId(),
			SharingAuthService.get().snapshot().minecraftUsername()
		);
	}

	public static boolean isPersonalFolder(WaypointManager manager, Waypoint waypoint, String partyFolderId) {
		PartySyncService.Info party = PartySyncService.get().snapshot();
		if (!party.present() || partyFolderId == null || !partyFolderId.equals(party.localFolderId())) return false;
		return isPersonalFolder(manager, waypoint, partyFolderId, party.owner(), party.members());
	}

	static boolean isPersonalFolder(
		WaypointManager manager,
		Waypoint waypoint,
		String partyFolderId,
		String owner,
		List<String> members
	) {
		return manager != null && waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER
			&& partyFolderId != null && partyFolderId.equals(manager.getFolderIdForWaypoint(waypoint.getId()))
			&& rosterContains(owner, members, waypoint.getName());
	}

	public static boolean isCurrentPartyPersonalFolder(WaypointManager manager, Waypoint waypoint) {
		PartySyncService service = PartySyncService.get();
		PartySyncService.Info party = service.snapshot();
		return party.present()
			&& isPersonalFolder(manager, waypoint, party.localFolderId());
	}

	public static boolean canEditCurrentFolderMetadata(WaypointManager manager, Waypoint waypoint) {
		PartySyncService service = PartySyncService.get();
		PartySyncService.Info party = service.snapshot();
		if (!party.present()) return true;
		return canEditFolderMetadata(manager, waypoint, party.localFolderId(),
			SharingAuthService.get().snapshot().minecraftUsername(), party.owner(), party.members());
	}

	static boolean canEditFolderMetadata(
		WaypointManager manager,
		Waypoint waypoint,
		String partyFolderId,
		String localUsername,
		String owner,
		List<String> members
	) {
		if (!isPersonalFolder(manager, waypoint, partyFolderId, owner, members)) return true;
		String normalizedUsername = normalizeUsername(localUsername);
		return !normalizedUsername.isEmpty() && normalizedUsername.equalsIgnoreCase(waypoint.getName());
	}

	static boolean rememberEditedColor(
		WaypointManager manager,
		ModConfig config,
		List<Waypoint> editedWaypoints,
		String partyFolderId,
		String username
	) {
		String normalizedUsername = normalizeUsername(username);
		if (manager == null || config == null || editedWaypoints == null || partyFolderId == null
			|| normalizedUsername.isEmpty()) {
			return false;
		}
		for (Waypoint waypoint : editedWaypoints) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER
				|| !normalizedUsername.equalsIgnoreCase(waypoint.getName())
				|| !partyFolderId.equals(manager.getFolderIdForWaypoint(waypoint.getId()))) {
				continue;
			}
			int color = waypoint.getColor() & 0xFFFFFF;
			if (config.hoplitePartyPersonalFolderColor == color) {
				return false;
			}
			config.hoplitePartyPersonalFolderColor = color;
			return true;
		}
		return false;
	}

	private static Waypoint find(WaypointManager manager, String partyFolderId, String username) {
		for (Waypoint member : manager.getFolderMembers(partyFolderId)) {
			if (member != null && member.getType() == Waypoint.Type.FOLDER
				&& username.equalsIgnoreCase(member.getName())) {
				return member;
			}
		}
		return null;
	}

	private static String normalizeUsername(String username) {
		String value = username != null ? username.trim() : "";
		return MINECRAFT_USERNAME.matcher(value).matches() ? value : "";
	}

	private static boolean rosterContains(String owner, List<String> members, String username) {
		String normalized = normalizeUsername(username);
		if (normalized.isEmpty()) return false;
		if (owner != null && normalized.equalsIgnoreCase(owner.trim())) return true;
		return members != null && members.stream()
			.anyMatch(member -> member != null && normalized.equalsIgnoreCase(member.trim()));
	}
}
