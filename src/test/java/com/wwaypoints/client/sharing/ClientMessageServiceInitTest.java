package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClientMessageServiceInitTest {
	/**
	 * The singleton is built by a static initialiser that also builds its HTTP
	 * transport, and the transport's base URI is a separate static field. If the
	 * singleton is declared first, it is constructed while that URI is still
	 * null and every request fails with a NullPointerException before reaching
	 * the network, which produces no server log and no client error: the feature
	 * simply does nothing. This happened.
	 */
	@Test
	void serviceInitialisesWithAUsableTransport() {
		assertNotNull(ClientMessageService.get(), "singleton must initialise");
		assertDoesNotThrow(() -> ClientMessageService.get().request(),
			"a constructed service must accept a refresh request");
	}

	/** A null base is a wiring mistake and must be rejected where it is made. */
	@Test
	void transportRefusesANullBase() {
		assertThrows(NullPointerException.class,
			() -> new SharingHttpTransport(null, SharingRetryBackoff.SHARED));
	}
}
