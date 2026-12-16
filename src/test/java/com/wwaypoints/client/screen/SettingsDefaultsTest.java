package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsDefaultsTest {
    @Test void percentRevertsOnlyItsValueThroughTheSetter() {
        AtomicInteger value = new AtomicInteger(72);
        AtomicInteger unrelated = new AtomicInteger(91);
        PercentSlider slider = new PercentSlider(0, 0, 100, 20, value::get, value::set, n -> Component.literal(String.valueOf(n)), 50);
        assertTrue(slider.differsFromDefault());
        slider.revertToDefault();
        assertEquals(50, value.get());
        assertEquals(91, unrelated.get());
        assertFalse(slider.differsFromDefault());
    }

    @Test void integerAndInheritedFloatDefaultsAreExact() {
        AtomicInteger duration = new AtomicInteger(17);
        RangedIntSlider integer = new RangedIntSlider(0, 0, 100, 20, duration::get, duration::set,
            1, 30, 1, n -> Component.literal(String.valueOf(n)), 3);
        integer.revertToDefault();
        assertEquals(3, duration.get());
        assertFalse(integer.differsFromDefault());
        AtomicReference<Float> scale = new AtomicReference<>(2f);
        RangedFloatSlider floating = new RangedFloatSlider(0, 0, 100, 20, scale::get, scale::set,
            0, 5, .1f, n -> Component.literal(String.valueOf(n)), Float.NaN);
        assertTrue(floating.differsFromDefault());
        floating.revertToDefault();
        assertTrue(Float.isNaN(scale.get()));
        assertFalse(floating.differsFromDefault());
    }

    @Test void dropdownCallsItsNormalChangeHandler() {
        AtomicReference<String> saved = new AtomicReference<>("Changed");
        UiDropdown<String> dropdown = new UiDropdown<>(0, 0, 100, 20, List.of("Default", "Changed"),
            saved.get(), n -> n, saved::set).withDefault("Default");
        assertTrue(dropdown.differsFromDefault());
        dropdown.revertToDefault();
        assertEquals("Default", saved.get());
        assertEquals("Default", dropdown.getValue());
        assertFalse(dropdown.differsFromDefault());
    }

    @Test void restrictedToggleComparesSavedPreferenceAndKeepsEffectiveDisplay() {
        boolean[] saved = {true};
        var getter = SettingsDefaults.toggle(() -> false, () -> saved[0], false);
        UiToggle toggle = new UiToggle(0, 0, 42, 18, getter, v -> saved[0] = v);
        assertFalse(getter.getAsBoolean());
        assertTrue(toggle.differsFromDefault());
        toggle.revertToDefault();
        assertFalse(saved[0]);
        assertFalse(toggle.differsFromDefault());
    }
    @Test void revertHitTargetTracksDefaultStateAndOwnerVisibility() {
        AtomicInteger value = new AtomicInteger(50);
        PercentSlider slider = new PercentSlider(0, 0, 100, 20, value::get, value::set,
            n -> Component.literal(String.valueOf(n)), 50);
        SettingsRevertButton revert = SettingsRowReverts.besideLabel(slider, slider, "Opacity", 12, 24, 40);
        assertEquals(52, revert.getX());
        assertEquals(19, revert.getY());
        assertEquals(0, slider.getX());
        assertEquals(100, slider.getWidth());
        assertFalse(SettingsScreenChromeRenderer.drawsSharedFocusOutline(revert));
        assertTrue(SettingsScreenChromeRenderer.drawsSharedFocusOutline(
            new UiButton(0, 0, 20, 20, Component.literal("Configure"), () -> {})));
        assertFalse(revert.isMouseOver(60, 24));
        value.set(72);
        assertTrue(revert.isMouseOver(60, 24));
        WidgetVisibility.set(slider, false);
        assertFalse(revert.isMouseOver(60, 24));
        WidgetVisibility.set(slider, true);
        slider.revertToDefault();
        assertFalse(revert.isMouseOver(60, 24));
    }

    @Test void rangeRevertsBothEndpointsTogether() {
        AtomicReference<Float> start = new AtomicReference<>(2f);
        AtomicReference<Float> end = new AtomicReference<>(8f);
        UiRangeSlider range = new UiRangeSlider(0, 0, 100, 20, 0, 10, 1, 1,
            start::get, end::get, (a, b) -> { start.set(a); end.set(b); },
            () -> Component.empty(), () -> 0f, () -> 10f);
        assertTrue(range.differsFromDefault());
        range.revertToDefault();
        assertEquals(0f, start.get());
        assertEquals(10f, end.get());
        assertFalse(range.differsFromDefault());
    }
    @Test void labelSpaceDoesNotMoveOrShrinkControls() {
        var row = SettingsContentLayout.rowLayout(false, 0, 600, 600, 140, true);
        var reserved = SettingsRowReverts.reserveLabelSpace(row, true);
        assertEquals(row.controlX(), reserved.controlX());
        assertEquals(row.controlW(), reserved.controlW());
        assertEquals(row.labelW() - SettingsRowReverts.LABEL_SPACE, reserved.labelW());
        assertSame(row, SettingsRowReverts.reserveLabelSpace(row, false));
    }
}
