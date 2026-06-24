package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChatCoordinateServiceTest {
	@Test
	void parsesSupportedCoordinateForms() {
		assertCoordinates("10 20 30", 10, 20, 30);
		assertCoordinates("x: -10 y=64 z: 30", -10, 64, 30);
		assertCoordinates("<player> 10, 20, 30", 10, 20, 30);
		assertCoordinates("meet at -10 / 30", -10, null, 30);
	}

	@Test
	void rejectsInvalidAndOverflowingCoordinates() {
		assertNull(ChatCoordinateService.find(null));
		assertNull(ChatCoordinateService.find("no coordinates here"));
		assertNull(ChatCoordinateService.find("2147483648 64 0"));
	}

	private static void assertCoordinates(String input, int x, Integer y, int z) {
		ChatCoordinateService.Coordinates coordinates = ChatCoordinateService.find(input);
		assertEquals(x, coordinates.x());
		assertEquals(y, coordinates.y());
		assertEquals(z, coordinates.z());
	}
}
