package com.wwaypoints.client.skin;

import java.nio.ByteBuffer;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerSkinPreviewTest {
    @Test void bodyModelUsesProfileMetadataRatherThanGuessingFromTheDefaultSkin() {
        assertEquals("slim", SkinPreviewModel.decode(encoded("{\"textures\":{\"SKIN\":{\"url\":\"texture\",\"metadata\":{\"model\":\"slim\"}}}}")));
        assertEquals("default", SkinPreviewModel.decode(encoded("{\"textures\":{\"SKIN\":{\"url\":\"texture\"}}}")));
        assertNull(SkinPreviewModel.decode(encoded("{\"textures\":{}}")));
        assertNull(SkinPreviewModel.decode("invalid"));
        assertNull(SkinPreviewModel.fromProfile(null));
    }

    private static String encoded(String json) {
        return java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void onlyPublicAccountIdsOrStrictMinecraftNamesReachTheProvider() {
        UUID account = UUID.randomUUID();
        UUID offline = UUID.nameUUIDFromBytes("OfflinePlayer:Example".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(account.toString(), PlayerSkinPreview.key("Nick", account));
        assertEquals("example", PlayerSkinPreview.key("Example", offline));
        assertEquals("example", PlayerSkinPreview.key("EXAMPLE", null));
        for (String name : new String[]{"ab", "A/B", "../Example", "Example?x=1", " Example ", "LongerThanSixteenChars", "例子名字"})
            assertNull(PlayerSkinPreview.key(name, null), name);
        assertNull(PlayerSkinPreview.key(null, null));
    }

    @Test void rejectsUnexpectedImageDimensionsAndOversizedResponsesBeforeNativeDecode() {
        assertDoesNotThrow(() -> PlayerSkinPreview.validatePng(header(64, 64)));
        assertDoesNotThrow(() -> PlayerSkinPreview.validatePng(header(64, 32)));
        assertThrows(IllegalArgumentException.class, () -> PlayerSkinPreview.validatePng(header(4096, 4096)));
        assertThrows(IllegalArgumentException.class, () -> PlayerSkinPreview.validatePng(header(32, 32)));
        assertThrows(IllegalArgumentException.class, () -> PlayerSkinPreview.validatePng(new byte[65_537]));
        assertThrows(IllegalArgumentException.class, () -> PlayerSkinPreview.validatePng("<html>offline</html>".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> PlayerSkinPreview.validatePng(null));
    }

    private static byte[] header(int width, int height) {
        return ByteBuffer.allocate(33).putLong(0x89504E470D0A1A0AL).putLong(0x0000000D49484452L)
            .putInt(width).putInt(height).array();
    }
}
