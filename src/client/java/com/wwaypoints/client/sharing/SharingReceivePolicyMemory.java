package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.wwaypoints.client.AtomicJsonFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Device-local, UUID-scoped prevention lists suspended by the allow-everyone switch. */
final class SharingReceivePolicyMemory {
    private static final Gson GSON = new Gson();
    private final Path path;
    private final Map<String, SharingReceivePolicy> accounts = new HashMap<>();

    SharingReceivePolicyMemory(Path path) {
        this.path = path;
        if (!load(path)) load(path.resolveSibling(path.getFileName() + ".bak"));
    }

    SharingReceivePolicy get(String account) { return accounts.get(account); }

    boolean save(String account, SharingReceivePolicy policy) {
        var updated = new HashMap<>(accounts);
        updated.put(account, policy);
        if (!AtomicJsonFile.write(path, GSON, updated)) return false;
        accounts.put(account, policy);
        return true;
    }

    private boolean load(Path candidate) {
        if (!Files.isRegularFile(candidate)) return false;
        try (var reader = Files.newBufferedReader(candidate)) {
            Map<String, SharingReceivePolicy> loaded = GSON.fromJson(reader,
                new TypeToken<Map<String, SharingReceivePolicy>>() {}.getType());
            if (loaded == null) return false;
            for (var entry : loaded.entrySet()) {
                java.util.UUID.fromString(entry.getKey());
                SharingReceivePolicy policy = entry.getValue();
                if (policy == null || policy.players().size() > SharingReceivePolicy.MAX_PLAYERS) return false;
                new SharingReceivePolicy(policy.mode(), policy.players());
            }
            accounts.putAll(loaded);
            return true;
        } catch (Exception ignored) { return false; }
    }
}
