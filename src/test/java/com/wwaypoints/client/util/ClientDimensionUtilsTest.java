package com.wwaypoints.client.util;

import com.wwaypoints.client.compat.CompatId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ClientDimensionUtilsTest {
	@Test
	void reusesAnUnchangedDimensionAndResolvesNewIds() {
		var custom = CompatId.of("test", "custom");
		var netherAlias = CompatId.of("test", "game_nether");

		String first = ClientDimensionUtils.resolveId(custom);
		assertEquals("test:custom", first);
		assertSame(first, ClientDimensionUtils.resolveId(CompatId.of("test", "custom")));
		assertEquals("minecraft:the_nether", ClientDimensionUtils.resolveId(netherAlias));
		assertEquals("minecraft:overworld", ClientDimensionUtils.resolveId(null));
		assertEquals("test:custom", ClientDimensionUtils.resolveId(custom));
	}
}
