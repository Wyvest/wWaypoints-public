package com.wwaypoints.client.util;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class LocalPlayerIdentityTest {
	@Test void recognizesOnlyOwnUuidProfileAndPlainNames() {
		UUID self = UUID.randomUUID();
		Set<String> names = new HashSet<>(Set.of("Account"));
		LocalPlayerIdentity.addProfile(names, self, UUID.randomUUID(), "Stranger", "OtherName");
		assertEquals(Set.of("Account"), names);
		LocalPlayerIdentity.addProfile(names, self, self, "ServerNick", "§bServerNick");
		assertEquals(Set.of("Account", "ServerNick"), names);
		assertEquals("Account", LocalPlayerIdentity.canonicalSelf("servernick", "Account", names));
		assertEquals("Stranger", LocalPlayerIdentity.canonicalSelf("Stranger", "Account", names));
	}
}
