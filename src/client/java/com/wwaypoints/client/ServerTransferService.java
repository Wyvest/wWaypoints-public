package com.wwaypoints.client;

import net.minecraft.client.Minecraft;

public final class ServerTransferService {
	private String initialRemoteAddress;
	private String activeRemoteAddress;

	public void onWorldJoin(Minecraft client) {
		initialRemoteAddress = WorldContextResolver.remoteAddressKey(client);
		activeRemoteAddress = initialRemoteAddress;
	}

	public void onWorldDisconnect() {
		initialRemoteAddress = null;
		activeRemoteAddress = null;
	}

	public String detectTransferredWorldId(Minecraft client, String currentWorldId) {
		if (client == null || client.player == null || client.level == null || client.getCurrentServer() == null) {
			return null;
		}
		if (WorldContextResolver.isRealmServer(client.getCurrentServer())) {
			return null;
		}
		if (initialRemoteAddress == null || initialRemoteAddress.isBlank()) {
			return null;
		}
		String liveRemote = WorldContextResolver.remoteAddressKey(client);
		if (liveRemote == null || liveRemote.isBlank()) {
			return null;
		}
		if (liveRemote.equals(activeRemoteAddress)) {
			return null;
		}

		activeRemoteAddress = liveRemote;
		if (liveRemote.equals(initialRemoteAddress)) {
			return null;
		}

		String transferWorldId = resolveTransferredWorldId(WorldContextResolver.worldId(client), liveRemote);
		if (transferWorldId == null || transferWorldId.isBlank() || transferWorldId.equals(currentWorldId)) {
			return null;
		}
		return transferWorldId;
	}

	public static String resolveTransferredWorldId(String baseWorldId, String liveRemote) {
		String base = baseWorldId != null && !baseWorldId.isBlank() ? baseWorldId : "default";
		String remoteRaw = liveRemote != null ? liveRemote : "";
		String hash = ModPaths.shortHash(remoteRaw);
		String remote = ModPaths.sanitizeForFilename(remoteRaw);
		if (remote.length() > 48) {
			remote = remote.substring(0, 48);
		}
		return ModPaths.sanitizeForFilename(base + "__transfer_" + remote + "_" + hash);
	}
}
