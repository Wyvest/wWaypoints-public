package com.wwaypoints.client.screen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComposerControlDefaultsTest {
    @Test void squareToggleResetUsesTheNormalChangeHandler() {
        boolean[] value = {false};
        AtomicInteger changes = new AtomicInteger();
        ComposerSquareToggle toggle = new ComposerSquareToggle(0, 0, 14, 14,
            () -> value[0], next -> { value[0] = next; changes.incrementAndGet(); }).withDefault(true);
        assertTrue(SettingsRowReverts.supports(toggle));
        assertTrue(toggle.differsFromDefault());
        toggle.revertToDefault();
        assertTrue(value[0]);
        assertEquals(1, changes.get());
        assertFalse(toggle.differsFromDefault());
    }

    @Test void unspecifiedToggleDoesNotOfferAReset() {
        ComposerSquareToggle toggle = new ComposerSquareToggle(0, 0, 14, 14, () -> true,
            next -> fail("No default was supplied"));
        assertFalse(SettingsRowReverts.supports(toggle));
        assertFalse(toggle.differsFromDefault());
        toggle.revertToDefault();
    }

    @Test void fadeResetKeepsDescendingEndpointsAndSavesOnce() {
        AtomicReference<Float> start = new AtomicReference<>(8f);
        AtomicReference<Float> end = new AtomicReference<>(3f);
        AtomicInteger saves = new AtomicInteger();
        UiRangeSlider fade = new UiRangeSlider(0, 0, 100, 20, 0, 10, .1f, 2,
            start::get, end::get, (a, b) -> { start.set(a); end.set(b); saves.incrementAndGet(); },
            Component::empty, () -> SettingsDefaults.CONFIG.labelFadeStartBlocks,
            () -> SettingsDefaults.CONFIG.labelFadeEndBlocks);
        assertTrue(SettingsRowReverts.supports(fade));
        assertTrue(fade.differsFromDefault());
        fade.revertToDefault();
        assertEquals(2f, start.get());
        assertEquals(1f, end.get());
        assertEquals(1, saves.get());
        assertFalse(fade.differsFromDefault());
    }
}
