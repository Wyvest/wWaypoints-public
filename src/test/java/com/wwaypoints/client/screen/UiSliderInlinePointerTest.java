package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatSliderButton;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiSliderInlinePointerTest {
    private static MouseButtonEvent click(double x, double y) {
        //? if >=1.21.9 {
        return new MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(0, 0));
        //?} else {
        /*return new MouseButtonEvent(x, y, com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));
        *///?}
    }

    private List<CompatSliderButton> sliders(AtomicReference<Float> saved) {
        return List.of(
            new PercentSlider(0, 0, 200, 20, () -> saved.get().intValue(), v -> saved.set((float)v), v -> Component.empty(), 50),
            new RangedIntSlider(0, 0, 200, 20, () -> saved.get().intValue(), v -> saved.set((float)v), 0, 100, 1, v -> Component.empty(), 50),
            new RangedFloatSlider(0, 0, 200, 20, saved::get, saved::set, 0, 100, 1, v -> Component.empty(), 50),
            new DefaultPercentSlider(0, 0, 200, 20, () -> saved.get().intValue(), () -> 50, v -> saved.set((float)v), v -> Component.empty()),
            new DefaultRangedFloatSlider(0, 0, 200, 20, saved::get, saved::set, 0, 100, 1, v -> Component.empty(), 50),
            new WaypointRangedFloatSlider(0, 0, 200, 20, saved::get, saved::set, 0, 100, 1, v -> Component.empty(), 50)
        );
    }

    @Test void trackAndOutsideClicksCommitWithoutSlidingDuringTheSameGesture() throws Exception {
        AtomicReference<Float> saved = new AtomicReference<>(50f);
        for (var slider : sliders(saved)) {
            for (double[] position : new double[][]{{180, 17}, {250, 30}}) {
                set(slider, "inlineEditing", true);
                set(slider, "inlineText", "62");
                assertTrue(slider.mouseClicked(click(position[0], position[1]), false));
                assertFalse(editing(slider), slider.getClass().getSimpleName());
                assertEquals(62f, saved.get());
                assertTrue(slider.mouseDragged(click(190, 17), 10, 0));
                assertEquals(62f, saved.get(), "Dismissal drag must not move the slider");
            }
        }
    }

    @Test void clicksInTheValueRowKeepEditingAndCannotDragTheRail() throws Exception {
        AtomicReference<Float> saved = new AtomicReference<>(50f);
        for (var slider : sliders(saved)) {
            set(slider, "inlineEditing", true);
            set(slider, "inlineText", "62");
            assertTrue(slider.mouseClicked(click(100, 5), true));
            assertTrue(editing(slider));
            assertTrue(slider.mouseDragged(click(180, 17), 80, 12));
            assertEquals(50f, saved.get());
        }
    }

    @Test void aNewPressReleasesTheDismissalGestureGuard() {
        var slider = sliders(new AtomicReference<>(50f)).get(0);
        var pointer = new UiSliderInlinePointer();
        assertTrue(pointer.mouseClicked(slider, click(180, 17), true, () -> {}));
        assertTrue(pointer.blocksDrag());
        assertFalse(pointer.mouseClicked(slider, click(180, 17), false, () -> fail("Not editing")));
        assertFalse(pointer.blocksDrag());
    }

    private static void set(Object slider, String name, Object value) throws Exception {
        var field = slider.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(slider, value);
    }

    private static boolean editing(Object slider) throws Exception {
        var field = slider.getClass().getDeclaredField("inlineEditing");
        field.setAccessible(true);
        return field.getBoolean(slider);
    }
}
