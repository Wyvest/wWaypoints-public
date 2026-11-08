package com.wwaypoints.client.sharing;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PresetInvitationDeadlinesTest {
    @TempDir Path directory;

    @Test void deadlinesSurviveRestartAndStayAccountScoped() {
        Path path = directory.resolve("invitations.json");
        String id = "00112233445566778899aabbccddeeff";
        var original = new PresetInvitationDeadlines(path);
        original.save("account-a", Map.of(id, 1000L));
        original.save("account-b", Map.of(id, 2000L));
        var restored = new PresetInvitationDeadlines(path);
        assertEquals(Map.of(id, 1000L), restored.forAccount("account-a"));
        assertEquals(Map.of(id, 2000L), restored.forAccount("account-b"));
        assertTrue(restored.forAccount("unrelated").isEmpty());
    }
}
