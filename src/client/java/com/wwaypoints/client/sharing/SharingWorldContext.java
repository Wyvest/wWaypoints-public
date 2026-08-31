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
}
