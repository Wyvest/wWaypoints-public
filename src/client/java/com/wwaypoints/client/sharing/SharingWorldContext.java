package com.wwaypoints.client.sharing;

import java.util.List;

record SharingWorldContext(
	String serverKey,
	String worldKey,
	String dimensionKey,
	String instanceKey,
	List<String> visiblePlayers
) {
	SharingWorldContext {
		visiblePlayers = visiblePlayers != null ? List.copyOf(visiblePlayers) : List.of();
	}

	boolean valid() {
		return serverKey != null && !serverKey.isBlank()
			&& worldKey != null && !worldKey.isBlank()
			&& dimensionKey != null && !dimensionKey.isBlank()
			&& instanceKey != null && !instanceKey.isBlank();
	}

	boolean sameLocation(SharingWorldContext other) {
		return other != null && serverKey.equals(other.serverKey) && worldKey.equals(other.worldKey)
			&& dimensionKey.equals(other.dimensionKey) && instanceKey.equals(other.instanceKey);
	}

	boolean sameServerNetwork(SharingWorldContext other) {
		return other != null && serverKey.equals(other.serverKey);
	}

	String presenceKey() {
		return serverKey + "\u0000" + worldKey + "\u0000" + dimensionKey + "\u0000" + instanceKey
			+ "\u0000" + String.join("\u0000", visiblePlayers);
	}
}
