package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

final class WaypointIconAlphaScopeTest {
    @Test
    void nestedItemDrawsRestoreOpacityAndNeverAffectUnrelatedItems() {
        Object outer = new Object(), inner = new Object(), restored = new Object(), unrelated = new Object();
        WaypointIconAlphaRegistry.renderWithAlpha(80, () -> {
            WaypointIconAlphaRegistry.capture(outer);
            WaypointIconAlphaRegistry.renderWithAlpha(20, () -> WaypointIconAlphaRegistry.capture(inner));
            WaypointIconAlphaRegistry.capture(restored);
        });
        WaypointIconAlphaRegistry.capture(unrelated);
        assertEquals(80, WaypointIconAlphaRegistry.alphaFor(outer));
        assertEquals(20, WaypointIconAlphaRegistry.alphaFor(inner));
        assertEquals(80, WaypointIconAlphaRegistry.alphaFor(restored));
        assertEquals(-1, WaypointIconAlphaRegistry.alphaFor(unrelated));
    }

    @Test
    void failedNativeDrawClearsTheOpacityScope() {
        assertThrows(IllegalStateException.class, () -> WaypointIconAlphaRegistry.renderWithAlpha(50, () -> {
            throw new IllegalStateException("native draw failed");
        }));
        Object unrelated = new Object();
        WaypointIconAlphaRegistry.capture(unrelated);
        assertEquals(-1, WaypointIconAlphaRegistry.alphaFor(unrelated));
    }
}
