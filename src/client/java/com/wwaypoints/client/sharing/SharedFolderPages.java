package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** A failed or incomplete enumeration must never become an authoritative absence snapshot. */
final class SharedFolderPages {
	private final Function<String, CompletableFuture<JsonObject>> fetch;
	private final List<SharingApiClient.SharedFolder> folders = new ArrayList<>();
	private final Set<String> ids = new HashSet<>();
	private final long maxBytes;
	private long bytes;

	SharedFolderPages(Function<String, CompletableFuture<JsonObject>> fetch) { this(fetch, 256L * 1024 * 1024); }
	SharedFolderPages(Function<String, CompletableFuture<JsonObject>> fetch, long maxBytes) {
		this.fetch = fetch;
		this.maxBytes = maxBytes;
	}

	CompletableFuture<List<SharingApiClient.SharedFolder>> load() { return page(""); }

	private CompletableFuture<List<SharingApiClient.SharedFolder>> page(String cursor) {
		return fetch.apply(cursor).thenCompose(body -> {
			if (body == null || !body.has("folders")) throw invalid();
			bytes += (long) body.toString().length() * 2;
			if (bytes > maxBytes) throw new IllegalStateException("Shared-folder enumeration exceeds memory limit");
			var raw = body.get("folders");
			if (!raw.isJsonNull() && !raw.isJsonArray()) throw invalid();
			int count = raw.isJsonNull() ? 0 : raw.getAsJsonArray().size();
			boolean paged = body.has("next_cursor") || body.has("complete");
			String next = "";
			if (paged) {
				if (!body.has("next_cursor") || !body.get("next_cursor").isJsonPrimitive()
					|| !body.getAsJsonPrimitive("next_cursor").isString() || !body.has("complete")
					|| !body.get("complete").isJsonPrimitive() || !body.getAsJsonPrimitive("complete").isBoolean()) throw invalid();
				next = body.get("next_cursor").getAsString();
				if (body.get("complete").getAsBoolean() != next.isEmpty()) throw invalid();
				if (!next.isEmpty() && (count == 0 || !next.matches("[1-9][0-9]{0,19}")
					|| !cursor.isEmpty() && new BigInteger(next).compareTo(new BigInteger(cursor)) <= 0)) throw invalid();
			} else if (!cursor.isEmpty() || count >= 200) {
				// An older server may ignore the paging opt-in and silently truncate at 200.
				throw new IllegalStateException("The sharing server must support complete folder listings");
			}
			if (!raw.isJsonNull()) for (var value : raw.getAsJsonArray()) {
				if (!value.isJsonObject()) throw invalid();
				var folder = SharingApiClient.parseFolder(value.getAsJsonObject());
				if (folder.folderId().isBlank() || !ids.add(folder.folderId()) || folder.folder() == null) throw invalid();
				folders.add(folder);
			}
			return next.isEmpty() ? CompletableFuture.completedFuture(List.copyOf(folders)) : page(next);
		});
	}

	private static IllegalStateException invalid() { return new IllegalStateException("Incomplete shared-folder listing"); }
}
