package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.screens.Screen;
import java.util.List;

/** Quiet refresh cadence shared by the world and party recipient pickers. */
final class ShareRecipientRefresh {
	private final Schedule schedule = new Schedule();
	private List<WaypointSharingService.Player> players;
	private Boolean successful;
	private boolean background;
	boolean background() { return background; }

	void tick(Screen screen, boolean visible, boolean busy, Runnable load) {
		if (schedule.ready(now(), visible && ScreenPopupHost.isActive(screen), busy)) {
			background = true;
			load.run();
		}
	}

	boolean finished(WaypointSharingService.Result<List<WaypointSharingService.Player>> result) {
		schedule.finished(now(), result.successful());
		List<WaypointSharingService.Player> next = result.successful() ? List.copyOf(result.value()) : players;
		boolean changed = successful == null || successful != result.successful() || !java.util.Objects.equals(players, next);
		players = next;
		successful = result.successful();
		boolean rebuild = !background || changed;
		background = false;
		return rebuild;
	}

	private static long now() { return System.nanoTime() / 1_000_000L; }

	static final class Schedule {
		private long next = Long.MAX_VALUE;
		// Leave the shared discovery cache's three-second freshness window intact.
		void finished(long now, boolean successful) { next = now + (successful ? 4_000 : 5_000); }
		boolean ready(long now, boolean visible, boolean busy) {
			return visible && !busy && now >= next;
		}
	}
}
