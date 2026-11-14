package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import java.util.function.Consumer;

/** Gates linked native party actions before they can send a server command. */
final class PartySharingAvailability {
	private PartySharingAvailability() { }

	static boolean reject(Consumer<WaypointSharingService.Result<String>> callback) {
		if (!SharingAvailability.blocked()) return false;
		if (callback != null) Minecraft.getInstance().execute(() -> callback.accept(
			WaypointSharingService.Result.failure(SharingAvailability.hint())));
		return true;
	}
}
