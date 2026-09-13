package com.wwaypoints.client.screen;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartyPowerTextureTest {
	@Test void boltIsPackagedAtNativeSizeWithCrispWhitePixelsAndTransparentPadding() throws Exception {
		try (var stream = getClass().getResourceAsStream("/assets/wwaypoints/textures/gui/icons/membership_power.png")) {
			assertNotNull(stream);
			var image = ImageIO.read(stream);
			assertEquals(16, image.getWidth());
			assertEquals(16, image.getHeight());
			int opaque = 0;
			for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
				int pixel = image.getRGB(x, y);
				int alpha = pixel >>> 24;
				assertTrue(alpha == 0 || alpha == 255, "No filtered edges");
				if (x < 2 || x >= 14 || y < 2 || y >= 14) assertEquals(0, alpha);
				if (alpha == 255) {
					assertEquals(0xFFFFFF, pixel & 0xFFFFFF);
					opaque++;
				}
			}
			assertTrue(opaque >= 20 && opaque <= 100);
		}
	}
}
