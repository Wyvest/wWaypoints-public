package com.wwaypoints.client.sharing;

import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;

/**
 * Accepting takes waypoints out of the inbox on the server before this client has saved them. If the answer
 * never arrives, for example because the player left the world, they are kept here for this session and added
 * once the same account is back in the same place.
 */
final class AcceptedWaypoints {
	static final String WAITING = "No answer yet. The waypoints will be added when you are connected here again.";
	private final Map<String, Accepted> accepted = new LinkedHashMap<>();

	void sending(String account, SharingWorldContext place, Invitation invitation) {
		if (place == null) return;
		Accepted earlier = accepted.get(invitation.id());
		accepted.put(invitation.id(), new Accepted(account == null ? "" : account, earlier != null ? earlier.place() : place, invitation, true, earlier != null));
	}

	/** The error to act on: null when the waypoints can be added now. */
	Throwable answered(String id, Throwable error) {
		Accepted item = accepted.get(id);
		if (item == null) return error;
		if (!item.retry() && refused(error)) {
			accepted.remove(id);
			return error;
		}
		accepted.put(id, new Accepted(item.account(), item.place(), item.invitation(), false, true));
		// Not found on a retry means the earlier attempt had gone through after all.
		return item.retry() && status(error) == 404 ? null : error;
	}

	void forget(String id) { accepted.remove(id); }

	/** False once the player looks at another list, for example after switching the dimension in the waypoint menu. */
	boolean belongsTo(String id, SharingWorldContext place) {
		Accepted item = accepted.get(id);
		return item == null || item.at(place);
	}

	boolean waiting(String id) { return accepted.containsKey(id); }

	List<Invitation> waitingAt(String account, SharingWorldContext place) {
		return accepted.values().stream().filter(item -> !item.sending() && item.account().equalsIgnoreCase(account) && item.at(place))
			.map(Accepted::invitation).toList();
	}

	/** Only a clear answer from the server proves that the waypoints were not taken out of the inbox. */
	private static boolean refused(Throwable error) {
		int status = status(error);
		return status >= 400 && status < 500 && status != 408 && status != 425;
	}

	private static int status(Throwable error) {
		while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
		return error instanceof SharingApiClient.SharingApiException api ? api.statusCode() : 0;
	}

	private record Accepted(String account, SharingWorldContext place, Invitation invitation, boolean sending, boolean retry) {
		boolean at(SharingWorldContext other) {
			// Every join gets a new instance key; the server, world and dimension identify the saved list.
			return other != null && place.serverKey().equals(other.serverKey()) && place.worldKey().equals(other.worldKey())
				&& place.dimensionKey().equals(other.dimensionKey());
		}
	}
}
