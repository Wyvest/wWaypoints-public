package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.http.HttpResponse;

/** Only an explicit backend block uses these reasons; ordinary outages remain retryable. */
enum SharingBlockReason {
	UPDATE_REQUIRED, SERVICE_UNAVAILABLE;

	static SharingBlockReason parse(JsonObject payload) {
		if (payload == null) return UPDATE_REQUIRED;
		var update = payload.get("update_available");
		if (update != null && update.isJsonPrimitive() && update.getAsJsonPrimitive().isBoolean()
			&& !update.getAsBoolean()) return SERVICE_UNAVAILABLE;
		var reason = payload.get("reason");
		if (reason != null && reason.isJsonPrimitive() && reason.getAsJsonPrimitive().isString()
			&& "service_unavailable".equals(reason.getAsString())) return SERVICE_UNAVAILABLE;
		return UPDATE_REQUIRED;
	}

	static SharingBlockReason parse(String body) {
		if ("service_unavailable".equals(body)) return SERVICE_UNAVAILABLE;
		try { return parse(JsonParser.parseString(body).getAsJsonObject()); }
		catch (RuntimeException malformed) { return UPDATE_REQUIRED; }
	}

	/** A refused WebSocket upgrade may expose only headers, without a response body. */
	static SharingBlockReason fromResponse(HttpResponse<?> response) {
		String reason = response.headers().firstValue("X-WWaypoints-Block-Reason").orElse("");
		String update = response.headers().firstValue("X-WWaypoints-Update-Available").orElse("");
		if ("service_unavailable".equals(reason) || "false".equalsIgnoreCase(update)) return SERVICE_UNAVAILABLE;
		if ("update_required".equals(reason) || "true".equalsIgnoreCase(update)) return UPDATE_REQUIRED;
		return parse(response.body() instanceof String body ? body : "");
	}
}
