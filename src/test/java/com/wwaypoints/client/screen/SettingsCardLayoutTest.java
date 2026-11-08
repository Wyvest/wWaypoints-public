package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

final class SettingsCardLayoutTest {
    @Test void finalHideWaypointsCardIncludesItsEnabledOrDisabledCycleEditor() {
        for (boolean extrasVisible : List.of(false, true)) {
            for (boolean editorEnabled : List.of(false, true)) {
                var editor = new HideWaypointCycleEditor(20, 170, 300, 58, new ModConfig());
                editor.active = editorEnabled;
                var positions = new IdentityHashMap<AbstractWidget, Integer>();
                SettingsContentLayout.captureBaseY(List.of(editor), List.of(), positions,
                    new IdentityHashMap<>(), 100);
                var headers = new ArrayList<>(List.of(new SettingsHeader(100, "Hide Waypoints", null, 0)));
                var rows = new ArrayList<>(List.of(row(124, "Cycle Options")));
                if (extrasVisible) {
                    headers.add(new SettingsHeader(260, "Extras", null, 0));
                    rows.add(row(284, "Toggle Sneak"));
                }
                var cards = new ArrayList<ContentCard>();
                SettingsShellRenderer.buildCards(cards, true, headers, positions, rows, 100);
                assertEquals(extrasVisible ? 2 : 1, cards.size());
                assertTrue(cards.get(0).bottom() >= editor.getY() + editor.getHeight() + 8);
            }
        }
    }

    @Test void cardMeasurementRunsAfterCurrentWidgetBoundsAreCaptured() throws Exception {
        var node = new ClassNode();
        try (var input = getClass().getClassLoader().getResourceAsStream(
            "com/wwaypoints/client/screen/SettingsInitCoordinator.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(node, 0);
        }
        int measurements = 0;
        for (var method : node.methods) {
            boolean captured = false;
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call)) continue;
                if (call.name.equals("captureContentBaseY")) captured = true;
                if (call.owner.endsWith("/SettingsShellRenderer") && call.name.equals("buildCards")) {
                    assertTrue(captured, "Card measurement must follow widget capture in " + method.name);
                    measurements++;
                }
            }
        }
        assertEquals(1, measurements);
    }

    private static RowText row(int y, String label) {
        return new RowText(y, label, "Description", null, 30, 20, 300, 0, 0, null);
    }
}
