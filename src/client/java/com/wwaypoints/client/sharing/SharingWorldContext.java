package com.wwaypoints.client.sharing;

record SharingWorldContext(String serverKey, String worldKey, String dimensionKey) {
	boolean valid() {
		return serverKey != null && !serverKey.isBlank()
			&& worldKey != null && !worldKey.isBlank()
			&& dimensionKey != null && !dimensionKey.isBlank();
	}
}
