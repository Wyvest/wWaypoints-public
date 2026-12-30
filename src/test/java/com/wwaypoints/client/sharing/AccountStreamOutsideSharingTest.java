package com.wwaypoints.client.sharing;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountStreamOutsideSharingTest {
    @Test
    void worldsWithoutSharingKeepTheAccountChannelForPresetInvitations() throws Exception {
        String source = Files.readString(Path.of(
            "src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
        int start = source.indexOf("if (context == null || !context.valid())");
        assertTrue(start > 0);
        String branch = source.substring(start, source.indexOf("return;", start));
        // Singleplayer has no sharing context; resetting the socket here starved invitations.
        assertTrue(branch.contains("stream.tickAccount()"));
        assertFalse(branch.contains("stream.reset()"));
    }

    /** Source text only: both callers need a running game. */
    @Test
    void invitationsAndMessagesWaitForTheVerifiedPlayerWhileTheSocketDoesNot() throws Exception {
        String stream = Files.readString(Path.of(
            "src/client/java/com/wwaypoints/client/sharing/SharingAccountStream.java"));
        assertTrue(stream.contains("PresetInvitations.get().tick(auth.verifiedSessionToken())"));
        assertTrue(stream.contains("live.tick(token);"));
        String prompt = Files.readString(Path.of(
            "src/client/java/com/wwaypoints/client/screen/ClientMessagePrompt.java"));
        assertTrue(prompt.contains("service.nextForPlayer()"));
        assertFalse(prompt.contains("service.next()"));
    }
}
