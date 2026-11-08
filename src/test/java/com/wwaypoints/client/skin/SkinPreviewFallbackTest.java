package com.wwaypoints.client.skin;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkinPreviewFallbackTest {
    @Test void successfulHttpResponseContainingProviderSteveMustUseOfficialFallback() throws Exception {
        try (var stream = getClass().getResourceAsStream("/skin/mcheads-steve-fallback.png")) {
            assertNotNull(stream);
            var image = ImageIO.read(stream);
            int[] face = new int[128];
            int index = 0;
            for (int left : new int[]{8, 40})
                for (int y = 8; y < 16; y++)
                    for (int x = left; x < left + 8; x++) face[index++] = image.getRGB(x, y);
            assertTrue(SkinPreviewFallback.matches(face), "Observed CDN failure must not suppress the official skin");
            face[0] ^= 0x00FFFFFF;
            assertFalse(SkinPreviewFallback.matches(face), "A custom face must remain eligible for the fast path");
        }
    }
}
