package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The list of nearby players, kept current by the backend's roster frames.
 *
 * The backend works out who each player can see and pushes only the changes, so this class
 * replaces the request that used to answer "who is near me" after every presence hint. It
 * holds the list as of a revision, applies each frame in order, and reports a gap, since
 * a frame that skipped a revision means a change was missed and only a reconnect, which
 * starts from the full list again, can be trusted.
 */
final class SharingRoster {
	private record Member(long id, String name, String uuid, boolean paid) { }

	private final Map<Long, Member> members = new LinkedHashMap<>();
	private long revision;
	/** The revision the last presence report produced; the list is not read before it is reached. */
	private long required;
	private boolean active;
	/** Set on a world change; cleared by the next acknowledged presence report. */
	private boolean awaitingReport;

	synchronized void reset() {
		members.clear();
		revision = 0L;
		required = 0L;
		active = false;
		awaitingReport = false;
	}

	/** Starts from the list in a ready frame. A frame without one leaves the roster inactive. */
	synchronized void install(JsonElement snapshot) {
		reset();
		if (snapshot == null || !snapshot.isJsonObject()) return;
		JsonObject object = snapshot.getAsJsonObject();
		revision = number(object, "rev");
		add(object.get("players"));
		active = true;
	}

	/**
	 * Applies one roster frame. A frame at or below the held revision is a duplicate and is
	 * ignored; one that skips ahead is a gap and is refused.
	 */
	synchronized boolean apply(JsonObject frame) {
		if (!active) return true;
		long next = number(frame, "rev");
		if (next <= revision) return true;
		if (next != revision + 1) return false;
		JsonElement removed = frame.get("removed");
		if (removed != null && removed.isJsonArray()) {
			for (JsonElement id : removed.getAsJsonArray()) {
				if (id.isJsonPrimitive()) members.remove(id.getAsLong());
			}
		}
		add(frame.get("added"));
		revision = next;
		return true;
	}

	synchronized void require(long reportRevision) { require(reportRevision, true); }

	/** {@code current} is false for an answer to a report sent before the last world change. */
	synchronized void require(long reportRevision, boolean current) {
		required = Math.max(required, reportRevision);
		if (current) awaitingReport = false;
	}

	/** The player moved to another world: answer nothing until a report for it is acknowledged. */
	synchronized void awaitReport() {
		if (active) awaitingReport = true;
	}

	/**
	 * The list as player records, or empty when it cannot stand in for the backend's answer:
	 * not active, or not yet at the revision of the last report. Empty means ask.
	 *
	 * Whether a free sender may send to a free player depends on credits the client does not
	 * hold. No screen decides from that flag, and the quote taken before any send is
	 * authoritative, so nobody is withheld from the list and a send without credits is refused
	 * there rather than hidden here.
	 */
	synchronized Optional<List<SharingApiClient.Player>> players() {
		if (!active || awaitingReport || revision < required) return Optional.empty();
		List<SharingApiClient.Player> result = new ArrayList<>(members.size());
		for (Member member : members.values()) {
			result.add(new SharingApiClient.Player(member.name(), member.uuid(), member.paid(), true));
		}
		result.sort(Comparator.comparing(player -> player.username().toLowerCase(Locale.ROOT)));
		return Optional.of(List.copyOf(result));
	}

	synchronized long revision() { return revision; }

	private void add(JsonElement players) {
		if (players == null || !players.isJsonArray()) return;
		JsonArray array = players.getAsJsonArray();
		for (JsonElement value : array) {
			if (!value.isJsonObject()) continue;
			JsonObject player = value.getAsJsonObject();
			long id = number(player, "u");
			String name = text(player, "n");
			if (id == 0L || name.isEmpty()) continue;
			boolean paid = player.has("p") && player.get("p").isJsonPrimitive() && player.get("p").getAsBoolean();
			members.put(id, new Member(id, name, text(player, "id"), paid));
		}
	}

	private static long number(JsonObject object, String field) {
		JsonElement value = object.get(field);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : 0L;
	}

	private static String text(JsonObject object, String field) {
		JsonElement value = object.get(field);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
	}
}
