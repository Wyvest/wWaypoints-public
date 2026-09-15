package com.wwaypoints.client.compat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class LegacyGuiTooltipCompatibilityTest {
	//? if <1.21.6 {
	/*@Test
	void screenCoordinatesSurviveScaledHoverCoordinatesAndVanillaEdgePlacement() {
		for (float scale : new float[] {0.65F, 1.0F, 1.5F, 2.0F}) {
			for (int[] mouse : new int[][] {{300, 220}, {795, 595}}) {
				var actual = LegacyGuiTooltip.positioner(mouse[0], mouse[1]).positionTooltip(
					800, 600, Math.round(mouse[0] / scale), Math.round(mouse[1] / scale), 150, 40);
				var expected = net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE
					.positionTooltip(800, 600, mouse[0], mouse[1], 150, 40);
				assertEquals(expected, actual);
				assertTrue(actual.x() >= 0 && actual.x() + 150 <= 800);
				assertTrue(actual.y() >= 0 && actual.y() + 40 <= 600);
			}
		}
	}

	@Test
	void vanillaFlushesDeferredTooltipsAfterScreenRendering() throws Exception {
		try (var input = getClass().getClassLoader().getResourceAsStream("net/minecraft/client/gui/screens/Screen.class")) {
			assertNotNull(input);
			var owner = new org.objectweb.asm.tree.ClassNode();
			new org.objectweb.asm.ClassReader(input).accept(owner, 0);
			var render = owner.methods.stream().filter(method -> method.name.equals("renderWithTooltip")).findFirst().orElseThrow();
			boolean renderedScreen = false;
			boolean renderedTooltip = false;
			for (var instruction : render.instructions) {
				if (!(instruction instanceof org.objectweb.asm.tree.MethodInsnNode call)) continue;
				if (call.name.equals("render")) renderedScreen = true;
				if (call.name.equals("renderTooltip")) {
					assertTrue(renderedScreen, "Vanilla must finish screen transforms before drawing the tooltip");
					renderedTooltip = true;
				}
			}
			assertTrue(renderedTooltip);
		}
	}
	*///?}
}
