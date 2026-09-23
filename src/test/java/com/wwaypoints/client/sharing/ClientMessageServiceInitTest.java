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
		// Constructing the singleton is the part that exercises the ordering:
		// its transport is built from a static URI declared in the same class.
		// Methods that reach SharingAuthService are not exercised here, because
		// that needs a Minecraft loader to resolve the config folder.
		assertDoesNotThrow(ClientMessageService::get, "singleton must initialise");
		assertNotNull(ClientMessageService.get(), "singleton must initialise");
	}

	/** A null base is a wiring mistake and must be rejected where it is made. */
	@Test
	void transportRefusesANullBase() {
		assertThrows(NullPointerException.class,
			() -> new SharingHttpTransport(null, SharingRetryBackoff.SHARED));
	}
}
