package com.wwaypoints.client.sharing;

import com.google.gson.*;
import com.wwaypoints.client.label.preset.SharedPresetSnapshot;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

/** Account-scoped, demand-only preset delivery. All writes use the existing bounded transport. */
public final class PresetSharingService {
    private static final AtomicLong REVISION = new AtomicLong();
    private final SharingHttpTransport transport = SharingHttpTransport.production(SharingBackend.endpoint("/api/v3/sharing/"));
    private final long restoreGeneration = com.wwaypoints.client.LiveBackupRestore.generation();
    private final String token = SharingAuthService.get().sessionToken();
    private final String account = SharingAuthService.get().snapshot().minecraftUsername();
    public static void invalidate() { REVISION.incrementAndGet(); }
    public static long revision() { return REVISION.get(); }
    public boolean currentAccount() { return !SharingAvailability.blocked() && restoreGeneration == com.wwaypoints.client.LiveBackupRestore.generation() && !token.isBlank() && token.equals(SharingAuthService.get().sessionToken()); }

    static void validateDeliveryId(String id) {
        if (id == null || !id.matches("[a-f0-9]{32}")) throw new IllegalArgumentException("Invalid preset request identity.");
    }

    public CompletableFuture<List<Request>> inbox() {
        return request("presets", "GET", null).thenApply(PresetSharingService::parseInbox);
    }

    static List<Request> parseInbox(JsonObject root) {
        List<Request> result = new ArrayList<>();
        JsonArray values = root.getAsJsonArray("requests");
        if (values == null || values.size() > 32) throw new IllegalStateException("Invalid preset inbox.");
        for (JsonElement entry : values) {
            JsonObject value = entry.getAsJsonObject();
            String id = value.get("id").getAsString();
            validateDeliveryId(id);
            JsonObject payload = value.has("payload") && value.get("payload").isJsonObject()
                ? value.getAsJsonObject("payload") : new JsonObject();
            // Keep an unsupported snapshot declineable instead of discarding the entire inbox.
            result.add(new Request(id, value.get("sender_username").getAsString(), value.get("preset_name").getAsString(), payload.deepCopy()));
        }
        return List.copyOf(result);
    }

    public CompletableFuture<String> send(String requestId, String target, String name, JsonObject snapshot) {
        if (target == null || !target.matches("[A-Za-z0-9_]{3,16}"))
            return CompletableFuture.failedFuture(new IllegalArgumentException("Enter the exact Minecraft username (3–16 letters, numbers or underscores)."));
        JsonObject references = SharedPresetSnapshot.forSend(snapshot);
        JsonObject body = new JsonObject();
        body.addProperty("request_id", requestId);
        body.addProperty("target_username", target);
        body.addProperty("preset_name", name);
        body.add("payload", references);
        return request("presets", "POST", body).thenApply(value -> "Preset sent. They have 2 minutes to accept the invitation in Settings.");
    }

    public CompletableFuture<String> respond(Request item, boolean accept) {
        validateDeliveryId(item.id());
        String route = "presets/" + item.id();
        if (!accept) return request(route + "/reject", "POST", new JsonObject()).thenApply(value -> { invalidate(); return "Preset declined."; });
        return request(route + "/accept", "POST", new JsonObject()).thenCompose(value -> {
            CompletableFuture<String> installed = new CompletableFuture<>();
            net.minecraft.client.Minecraft.getInstance().execute(() -> {
                try {
                    if (!currentAccount()) throw new IllegalStateException("Client data changed. Reopen the invitation.");
                    var preset = SharedPresetSnapshot.install(value.getAsJsonObject("payload"), account, item.id());
                    request(route + "/ack", "POST", new JsonObject()).whenComplete((ignored, error) -> {
                        if (error != null) installed.completeExceptionally(error);
                        else { invalidate(); installed.complete("Added to My presets: " + preset.name); }
                    });
                } catch (Exception error) { installed.completeExceptionally(error); }
            });
            return installed;
        });
    }

    private CompletableFuture<JsonObject> request(String path, String method, JsonObject body) {
        if (!currentAccount()) return CompletableFuture.failedFuture(new IllegalStateException("Verify your Minecraft account in Sharing settings, then reopen this menu."));
        return transport.request(token, path, method, body == null ? null : body.toString()).thenApply(response -> {
            if (!currentAccount()) throw new IllegalStateException("Minecraft account changed. Reopen this menu.");
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(switch (response.statusCode()) {
                    case 401 -> "Verify your Minecraft account, then reopen this menu.";
                    case 402, 403 -> "Preset sharing requires membership for you or the recipient, or an active free sharing trial. The recipient must allow requests from you.";
                    case 404 -> "Player or request not found. Check the exact Minecraft username or refresh requests.";
                    case 409 -> "This request changed or expired. Refresh your requests.";
                    case 413 -> "Preset is too large to share.";
                    case 429 -> "Sharing is cooling down or the inbox is full. Wait before retrying.";
                    default -> "Preset sharing failed. Please try again.";
                });
            }
            return response.body() == null || response.body().isBlank() ? new JsonObject() : JsonParser.parseString(response.body()).getAsJsonObject();
        });
    }
    public static String errorMessage(Throwable error) { return SharingReceivePolicyService.errorMessage(error); }
    public record Request(String id, String sender, String name, JsonObject payload) {}
}
