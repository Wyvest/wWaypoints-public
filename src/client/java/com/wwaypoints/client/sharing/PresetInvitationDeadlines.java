package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.wwaypoints.client.AtomicJsonFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Only account-scoped IDs and first-seen times; no token or preset content. */
final class PresetInvitationDeadlines {
    private static final Gson GSON = new Gson();
    private final Path path;
    private final Map<String, Map<String, Long>> accounts = new HashMap<>();

    PresetInvitationDeadlines(Path path) {
        this.path = path;
        if (!load(path)) load(path.resolveSibling(path.getFileName() + ".bak"));
    }

    Map<String, Long> forAccount(String account) {
        return Map.copyOf(accounts.getOrDefault(account, Map.of()));
    }

    void save(String account, Map<String, Long> deadlines) {
        if (account.isBlank() || deadlines.equals(accounts.get(account))) return;
        accounts.put(account, new HashMap<>(deadlines));
        AtomicJsonFile.write(path, GSON, accounts);
    }

    private boolean load(Path candidate) {
        if (!Files.isRegularFile(candidate)) return false;
        try (var reader = Files.newBufferedReader(candidate)) {
            Map<String, Map<String, Long>> values = GSON.fromJson(reader,
                new TypeToken<Map<String, Map<String, Long>>>() {}.getType());
            if (values == null) return false;
            for (var entry : values.entrySet()) {
                if (entry.getValue() == null) return false;
                for (var item : entry.getValue().entrySet()) {
                    PresetSharingService.validateDeliveryId(item.getKey());
                    if (item.getValue() == null || item.getValue() < 0) return false;
                }
            }
            accounts.putAll(values);
            return true;
        } catch (Exception ignored) { return false; }
    }
}
