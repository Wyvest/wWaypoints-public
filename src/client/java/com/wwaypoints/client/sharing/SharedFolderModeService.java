package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Changes the sharing lifecycle without replacing folder IDs or the local waypoint tree. */
public final class SharedFolderModeService {
	public enum Mode { NORMAL, PARTY }
	private static volatile boolean changing;
	private static volatile long generation;

	private SharedFolderModeService() { }

	public static Mode mode(Waypoint folder) {
		return folder != null && folder.getId().equals(PartySyncService.get().snapshot().localFolderId())
			? Mode.PARTY : Mode.NORMAL;
	}

	public static boolean canChange(Waypoint folder) {
		if (changing || folder == null || folder.getType() != Waypoint.Type.FOLDER) return false;
		if (!SharingAuthService.get().snapshot().paid()) return false;
		if (mode(folder) == Mode.PARTY) return PartySyncService.get().snapshot().owned();
		var shared = WaypointSharingService.get().sharedFolderFor(folder);
		return shared != null ? shared.owned() : SharedFolderDraftService.isDraft(folder);
	}

	public static void change(Waypoint folder, Mode target, Consumer<WaypointSharingService.Result<String>> callback) {
		if (target == Mode.PARTY) {
			callback.accept(WaypointSharingService.Result.failure(
				"Party Folders are generated automatically by Hoplite Party Management."));
			return;
		}
		if (target == null || !canChange(folder)) {
			callback.accept(WaypointSharingService.Result.failure("Only the paid folder owner can change its sharing mode."));
			return;
		}
		if (mode(folder) == target) {
			callback.accept(WaypointSharingService.Result.success("Sharing mode is unchanged."));
			return;
		}
		var party = PartySyncService.get();
		if (target == Mode.PARTY && party.snapshot().present()) {
			callback.accept(WaypointSharingService.Result.failure("Leave or disband your current party before switching this folder."));
			return;
		}
		Minecraft client = Minecraft.getInstance();
		var context = SharingContextResolver.resolve(client);
		if (context == null || !context.valid()) {
			callback.accept(WaypointSharingService.Result.failure(SharingContextResolver.unavailableMessage(client)));
			return;
		}
		var manager = WaypointsClient.waypointManager;
		var sharing = WaypointSharingService.get();
		var shared = sharing.sharedFolderFor(folder);
		var currentParty = party.snapshot();
		if ((target == Mode.PARTY && shared != null) || (target == Mode.NORMAL && currentParty.present())) {
			convertExisting(folder, target, shared, currentParty, callback);
			return;
		}
		Waypoint recovery = target == Mode.NORMAL ? SharedFolderModeRecovery.copy(manager, folder) : null;
		if (target == Mode.NORMAL) {
			if (recovery == null) {
				callback.accept(WaypointSharingService.Result.failure("Could not preserve this party folder; sharing mode is unchanged."));
				return;
			}
			WaypointsClient.saveWaypoints();
			WaypointStorage.flushPendingSaves();
			boolean saved = WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), WaypointsClient.getActiveDimensionId())
				.waypoints().stream().anyMatch(item -> item.getId().equals(recovery.getId()));
			if (!saved) {
				callback.accept(WaypointSharingService.Result.failure("Could not save the recovery folder; sharing mode is unchanged."));
				return;
			}
		}
		changing = true;
		generation++;
		runTransition(checked -> {
			if (target == Mode.PARTY) party.checkCanCreate(checked);
			else checked.accept(WaypointSharingService.Result.success(""));
		}, stopped -> {
			if (manager != WaypointsClient.waypointManager || manager.getById(folder.getId()) != folder
				|| !sameContext(context, SharingContextResolver.resolve(client))) {
				stopped.accept(WaypointSharingService.Result.failure("The world changed. Sharing mode is unchanged."));
				return;
			}
			if (target == Mode.NORMAL) party.disbandKeepingFolder(stopped);
			else if (shared != null) sharing.stopSharing(shared, stopped);
			else stopped.accept(WaypointSharingService.Result.success(""));
		}, started -> {
			// The previous roster has ended. Keep a durable local draft even if starting the new mode fails.
			var currentContext = SharingContextResolver.resolve(client);
			if (manager != WaypointsClient.waypointManager || manager.getById(folder.getId()) != folder
				|| !sameContext(context, currentContext)) {
				started.accept(WaypointSharingService.Result.failure("The world changed before the new sharing mode could start."));
				return;
			}
			SharedFolderDraftService.mark(folder);
			if (target == Mode.NORMAL) applyNormalFolderAppearance(folder);
			else applyPartyFolderAppearance(folder);
			folder.setLocked(false);
			WaypointsClient.saveWaypoints();
			if (target == Mode.PARTY) party.create(folder, List.of(), started);
			else sharing.createSharedFolder(folder, List.of(), WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE, started);
		}, result -> {
			generation++;
			changing = false;
			if (result.successful() && recovery != null && manager == WaypointsClient.waypointManager
				&& manager.getById(folder.getId()) == folder && manager.getById(recovery.getId()) == recovery) {
				WaypointSharingCodec.removeFolderTree(manager, recovery.getId());
			}
			WaypointsClient.saveWaypoints();
			callback.accept(!result.successful() && recovery != null
				? WaypointSharingService.Result.failure(result.error() + " A recovery copy is saved in the original world.") : result);
		});
	}

	static void applyNormalFolderAppearance(Waypoint folder) {
		if (PartySyncService.DEFAULT_FOLDER_NAME.equals(folder.getName())) folder.setName("Shared Folder");
		// The existing shared-folder renderer blends this aqua palette color into blue.
		if (folder.getColor() == PartySyncService.PARTY_COLOR) folder.setColor(SharedFolderDraftService.defaultColor());
	}

	private static void convertExisting(Waypoint folder, Mode target,
		WaypointSharingService.SharedFolderInfo shared, PartySyncService.Info party,
		Consumer<WaypointSharingService.Result<String>> callback) {
		String previousName = folder.getName();
		int previousColor = folder.getColor();
		if (target == Mode.PARTY) applyPartyFolderAppearance(folder);
		else applyNormalFolderAppearance(folder);
		folder.setLocked(false);
		WaypointsClient.saveWaypoints();
		changing = true;
		generation++;
		Consumer<WaypointSharingService.Result<String>> finished = result -> {
			if (!result.successful() && WaypointsClient.waypointManager.getById(folder.getId()) == folder) {
				folder.setName(previousName);
				folder.setColor(previousColor);
				folder.setLocked(false);
			}
			generation++;
			changing = false;
			WaypointsClient.saveWaypoints();
			callback.accept(result);
		};
		if (target == Mode.PARTY) PartySyncService.get().convertFromSharedFolder(folder, shared, finished);
		else WaypointSharingService.get().convertFromParty(folder, party, finished);
	}

	static void applyPartyFolderAppearance(Waypoint folder) {
		if ("Shared Folder".equals(folder.getName()) || "Shared folder".equals(folder.getName())) {
			folder.setName(PartySyncService.DEFAULT_FOLDER_NAME);
		}
		if (folder.getColor() == SharedFolderDraftService.defaultColor()) folder.setColor(PartySyncService.PARTY_COLOR);
	}

	static void runTransition(
		Consumer<Consumer<WaypointSharingService.Result<String>>> stop,
		Consumer<Consumer<WaypointSharingService.Result<String>>> start,
		Consumer<WaypointSharingService.Result<String>> callback
	) {
		runTransition(checked -> checked.accept(WaypointSharingService.Result.success("")), stop, start, callback);
	}

	static void runTransition(
		Consumer<Consumer<WaypointSharingService.Result<String>>> preflight,
		Consumer<Consumer<WaypointSharingService.Result<String>>> stop,
		Consumer<Consumer<WaypointSharingService.Result<String>>> start,
		Consumer<WaypointSharingService.Result<String>> callback
	) {
		preflight.accept(checked -> {
			if (!checked.successful()) {
				callback.accept(checked);
				return;
			}
			stop.accept(stopped -> {
				if (!stopped.successful()) {
					callback.accept(stopped);
					return;
				}
				start.accept(started -> callback.accept(started.successful() ? started
					: WaypointSharingService.Result.failure(started.error()
						+ " Previous sharing has ended; invite players again after restarting sharing.")));
			});
		});
	}

	private static boolean sameContext(SharingWorldContext expected, SharingWorldContext current) {
		return current != null && Objects.equals(expected.instanceKey(), current.instanceKey())
			&& Objects.equals(expected.worldKey(), current.worldKey())
			&& Objects.equals(expected.dimensionKey(), current.dimensionKey())
			&& Objects.equals(expected.serverKey(), current.serverKey());
	}

	static boolean changing() { return changing; }
	static long generation() { return generation; }
}
