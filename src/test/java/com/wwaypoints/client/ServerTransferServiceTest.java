package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerTransferServiceTest {
	@Test
	void transferredWorldIdIncludesBaseSanitizedRemoteAndHash() {
		String id = ServerTransferService.resolveTransferredWorldId("server_world", "play.example.net:25565");

		assertTrue(id.startsWith("server_world__transfer_play.example.net_25565_"));
		assertTrue(id.length() > "server_world__transfer_play.example.net_25565_".length());
	}

	@Test
	void transferredWorldIdTruncatesLongRemoteNameBeforeHash() {
		String id = ServerTransferService.resolveTransferredWorldId("base", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.example.net");

		String marker = "base__transfer_";
		int markerIndex = id.indexOf(marker);
		int hashSeparator = id.lastIndexOf('_');
		String remotePart = id.substring(markerIndex + marker.length(), hashSeparator);

		assertTrue(remotePart.length() <= 48);
	}
}
