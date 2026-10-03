package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.screens.Screen;
import java.util.List;

/** Quiet backend-change refresh shared by the world and party recipient pickers. */
final class ShareRecipientRefresh {
	private final Schedule schedule = new Schedule();
	private List<WaypointSharingService.Player> players;
	private Boolean successful;
	private boolean background;
	private String error = "";
	boolean background() { return background; }
	String error() { return error; }

	void started() { schedule.started(WaypointSharingService.get().discoveryRevision()); }

	void tick(Screen screen, boolean visible, boolean busy, Runnable load) {
		if (schedule.ready(WaypointSharingService.get().discoveryRevision(), visible && ScreenPopupHost.isActive(screen), busy)) {
			background = true;
			started();
			load.run();
		}
	}

	boolean finished(WaypointSharingService.Result<List<WaypointSharingService.Player>> result) {
		if (ShareRecipientDiscovery.superseded(result)) {
			background = false;
			return false;
		}
		error = result.successful() ? "" : result.error();
		List<WaypointSharingService.Player> next = result.successful() ? List.copyOf(result.value()) : players;
		boolean changed = successful == null || successful != result.successful() || !java.util.Objects.equals(players, next);
		players = next;
		successful = result.successful();
		boolean rebuild = !background || changed;
		background = false;
		return rebuild;
	}
	static final class Schedule {
		private boolean loaded;
		private long revision;
		// Capture at request start so a change during the read is still observed.
		void started(long revision) { this.revision = revision; loaded = true; }
		boolean ready(long revision, boolean visible, boolean busy) {
			return loaded && visible && !busy && this.revision != revision;
		}
	}
}
