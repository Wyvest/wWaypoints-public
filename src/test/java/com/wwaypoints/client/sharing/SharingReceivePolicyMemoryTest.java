package com.wwaypoints.client.sharing;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SharingReceivePolicyMemoryTest {
    @TempDir Path directory;

    @Test void restartingRestoresOnlyTheMatchingAccountsList() {
        Path path = directory.resolve("prevention.json");
        String account = "00000000-0000-0000-0000-000000000001";
        var policy = new SharingReceivePolicy("blacklist", List.of(
            new SharingReceivePolicy.Player("0123456789abcdef0123456789abcdef", "Player")));
        assertTrue(new SharingReceivePolicyMemory(path).save(account, policy));
        var restarted = new SharingReceivePolicyMemory(path);
        assertEquals(policy, restarted.get(account));
        assertNull(restarted.get("00000000-0000-0000-0000-000000000002"));
    }

    @Test void corruptPrimaryRecoversThePreviousCompleteList() throws Exception {
        Path path = directory.resolve("prevention.json");
        String account = "00000000-0000-0000-0000-000000000001";
        var policy = new SharingReceivePolicy("whitelist", List.of());
        var store = new SharingReceivePolicyMemory(path);
        assertTrue(store.save(account, policy));
        assertTrue(store.save(account, policy.withMode(false)));
        java.nio.file.Files.writeString(path, "broken");
        assertEquals(policy, new SharingReceivePolicyMemory(path).get(account));
    }
}
