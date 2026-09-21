package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.wwaypoints.client.AtomicJsonFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Crash recovery for send identity only. Contains no session tokens or authoritative credit balances. */
final class OneTimeSendJournal {
	private static final Gson GSON = new Gson();
	private final Path path;
	private boolean readable = true;

	OneTimeSendJournal(Path path) { this.path = path; }

	Map<String, OneTimeSendAttempt> load() {
		Map<String, OneTimeSendAttempt> attempts = new LinkedHashMap<>();
		if (!Files.exists(path)) return attempts;
		try (var reader = Files.newBufferedReader(path)) {
			Stored[] stored = GSON.fromJson(reader, Stored[].class);
			if (stored == null || stored.length > 256) throw new IllegalArgumentException("Invalid send journal");
			for (Stored value : stored) {
				if (value.key == null || value.account == null || value.context == null || !value.context.valid()
					|| value.username == null || value.body == null || value.maximumCost < 0
					|| value.attemptCount < 0) throw new IllegalArgumentException("Invalid send entry");
				OneTimeSendAttempt attempt = new OneTimeSendAttempt(value.requestId, value.account, value.context, value.username, value.body);
				attempt.authorize(new SharingApiClient.CreditQuote(value.maximumCost, 0, false));
				attempt.restoreAttempts(value.attemptCount);
				if (attempts.put(value.key, attempt) != null) throw new IllegalArgumentException("Duplicate send entry");
			}
		} catch (Exception error) {
			// Silently discarding corrupt recovery data could debit an already-delivered request again.
			readable = false;
			attempts.clear();
		}
		return attempts;
	}

	boolean readable() { return readable; }

	boolean save(Map<String, OneTimeSendAttempt> attempts) {
		if (!readable) return false;
		List<Stored> stored = attempts.entrySet().stream().filter(entry -> entry.getValue().attempted()).map(entry -> {
			OneTimeSendAttempt value = entry.getValue();
			return new Stored(entry.getKey(), value.requestId, value.account, value.context, value.username, value.body,
				value.maximumCost(), value.attemptCount());
		}).toList();
		return AtomicJsonFile.write(path, GSON, stored);
	}

	private record Stored(String key, String requestId, String account, SharingWorldContext context,
		String username, JsonObject body, int maximumCost, int attemptCount) { }
}
