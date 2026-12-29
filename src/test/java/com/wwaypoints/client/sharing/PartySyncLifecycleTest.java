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

	@Test void unsentEditsAreSentAndKeptBeforeTheResetAndRetiredByADeparture() throws Exception {
		String source = source();
		String disconnect = source.substring(source.indexOf("void onWorldDisconnect()"), source.indexOf("void onAuthUnavailable()"));
		assertTrue(disconnect.indexOf("unsentEdits.keep(") > 0);
		assertTrue(disconnect.indexOf("unsentEdits.keep(") < disconnect.indexOf("onWorldJoin();"));
		String native_ = source.substring(source.indexOf("void confirmNativePartyEnded"), source.indexOf("boolean nativePartyCleanupPending"));
		assertTrue(native_.contains("unsentEdits.clear();"));
		String action = source.substring(source.indexOf("private void partyAction"), source.indexOf("private void reconcile("));
		assertTrue(action.contains("unsentEdits.clear();"));
		String service = Files.readString(Path.of("src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java"));
		assertTrue(service.contains("if (ServerFeaturePolicy.allowsMod()) PartySyncService.get().beforeWorldDisconnect("));
		assertTrue(service.indexOf(".beforeWorldDisconnect(") < service.indexOf("worldPresence.left("),
			"The upload goes out before the backend hears that the player left");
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
