package com.wwaypoints.client.screen;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SharePlayerRowButtonTest {
    @Test
    void onlyAnAvailableFocusedRecipientRespondsToActivationKeys() {
        var presses = new AtomicInteger();
        var row = new SharePlayerRowButton(0, 0, 160, 38, "QAPlayer", () -> false, presses::incrementAndGet);
        var enter = new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0);

        assertFalse(row.keyPressed(enter));
        row.setFocused(true);
        assertTrue(row.keyPressed(enter));
        assertTrue(row.keyPressed(new KeyEvent(GLFW.GLFW_KEY_SPACE, 0, 0)));
        row.active = false;
        assertFalse(row.keyPressed(enter));
        row.active = true;
        row.visible = false;
        assertFalse(row.keyPressed(enter));
        assertEquals(2, presses.get());
    }
}

