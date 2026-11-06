package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Lifecycle contracts checked without initializing the native loader/auth singleton. */
class PartySyncLifecycleTest {
	private static String source() throws Exception {
		return Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/PartySyncService.java"));
	}

	@Test void worldJoinDiscardsPreviousPartyAndInvalidatesCallbacks() throws Exception {
		String source = source();
		String reset = source.substring(source.indexOf("void onWorldJoin()"), source.indexOf("void onWorldDisconnect()"));
		assertTrue(reset.contains("info = Info.none();"));
		assertTrue(reset.contains("knownPartyServerKey = \"\";"));
		assertTrue(reset.contains("latestParty = null;"));
		assertTrue(reset.contains("localFolderId = null;"));
		assertTrue(reset.contains("lifecycleGeneration++;"));
		String disconnect = source.substring(source.indexOf("void onWorldDisconnect()"), source.indexOf("void onAuthUnavailable()"));
		assertTrue(disconnect.contains("onWorldJoin();"));
	}

	@Test void stalePartyCannotBypassTheHopliteSyncGate() throws Exception {
		String source = source();
		String tick = source.substring(source.indexOf("void tick(Minecraft"), source.indexOf("api.party(token, context)"));
		String gate = "if (!com.wwaypoints.client.hoplite.HoplitePartyIntegration.active())";
		assertTrue(tick.contains(gate), "Hoplite gate must be unconditional, even with an existing party");
		assertTrue(tick.indexOf(gate) < tick.indexOf("localPresence.tick("));
		assertTrue(tick.indexOf(gate) < tick.indexOf("publishQueued("));
		assertTrue(tick.contains("clearLocalFolder(); onWorldJoin();"));
	}
}
