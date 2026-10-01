package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.compat.ClientMessageCompat;
import com.wwaypoints.client.dev.DeveloperDiagnostics;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Optional development instrumentation; timestamps travel on the existing party upload. */
final class PartyTimingDiagnostics {
	static final String FIELD = "_party_timing";
	private final BooleanSupplier enabled;
	private final String origin = UUID.randomUUID().toString();
	private String lastReceived = "";

	PartyTimingDiagnostics() {
		this(DeveloperDiagnostics::showPartyTiming);
	}

	PartyTimingDiagnostics(boolean enabled) {
		this(() -> enabled);
	}

	PartyTimingDiagnostics(BooleanSupplier enabled) {
		this.enabled = enabled;
	}

	Upload begin(JsonObject folder) {
		return begin(folder, 0L);
	}

	Upload begin(JsonObject folder, long queuedMs) {
		if (!enabled.getAsBoolean()) return new Upload(folder, null, 0L);
		Stamp stamp = new Stamp(origin, UUID.randomUUID().toString(), System.currentTimeMillis(), queuedMs);
		JsonObject wire = folder.deepCopy();
		JsonObject metadata = new JsonObject();
		metadata.addProperty("origin", stamp.origin());
		metadata.addProperty("id", stamp.id());
		metadata.addProperty("sent_at_ms", stamp.sentAtMs());
		metadata.addProperty("queued_ms", stamp.queuedMs());
		wire.add(FIELD, metadata);
		return new Upload(wire, stamp, System.nanoTime());
	}

	void acknowledged(Minecraft client, Upload upload, long elapsedMs, long revision) {
		if (!enabled.getAsBoolean() || upload.stamp() == null) return;
		chat(client, "r" + revision + " queued: " + upload.stamp().queuedMs() + " ms; server acknowledged: "
			+ elapsedMs + " ms (round trip)");
	}

	void applied(Minecraft client, SharingApiClient.WaypointParty party) {
		String result = received(party.timing(), party.revision(), System.currentTimeMillis());
		if (result != null) chat(client, result);
	}

	String received(Stamp stamp, long revision, long nowMs) {
		if (!enabled.getAsBoolean() || stamp == null || origin.equals(stamp.origin()) || lastReceived.equals(stamp.id())) return null;
		lastReceived = stamp.id();
		long elapsed = nowMs - stamp.sentAtMs();
		// Old snapshots (e.g. joining later) are not delivery measurements.
		if (elapsed > 60_000L) return null;
		if (elapsed < 0L) return "r" + revision + " recipient applied: timing unavailable (clocks differ)";
		return "r" + revision + " recipient applied: ~" + (elapsed + stamp.queuedMs())
			+ " ms (change to apply: " + stamp.queuedMs() + " queued + ~" + elapsed + " delivery; clock-based)";
	}

	static Stamp extract(JsonObject folder) {
		if (folder == null) return null;
		// Strip even when disabled: diagnostics must never affect snapshots, hashes or imports.
		JsonElement element = folder.remove(FIELD);
		if (element == null || !element.isJsonObject()) return null;
		try {
			JsonObject metadata = element.getAsJsonObject();
			String origin = UUID.fromString(metadata.get("origin").getAsString()).toString();
			String id = UUID.fromString(metadata.get("id").getAsString()).toString();
			long sentAt = metadata.get("sent_at_ms").getAsLong();
			long queuedMs = metadata.has("queued_ms") ? metadata.get("queued_ms").getAsLong() : 0L;
			return sentAt > 0L && queuedMs >= 0L && queuedMs <= 86_400_000L ? new Stamp(origin, id, sentAt, queuedMs) : null;
		} catch (RuntimeException invalid) {
			return null;
		}
	}

	private static void chat(Minecraft client, String text) {
		ClientMessageCompat.chat(client, Component.literal("[Party timing] " + text));
	}

	record Stamp(String origin, String id, long sentAtMs, long queuedMs) { }

	record Upload(JsonObject folder, Stamp stamp, long startedNanos) {
		long elapsedMs() {
			return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
		}
	}
}
