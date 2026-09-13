package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MembershipPathCelebrationRendererTest {
	@Test void bothTrajectoriesPassThroughTwoValleysAndARaisedCenter() {
		for (boolean smooth : new boolean[]{false, true}) {
			assertEquals(-0.55, MembershipPathCelebrationRenderer.pathY(0, smooth), 1e-9);
			assertEquals(0.30, MembershipPathCelebrationRenderer.pathY(0.25, smooth), 1e-9);
			assertEquals(-0.35, MembershipPathCelebrationRenderer.pathY(0.5, smooth), 1e-9);
			assertEquals(0.30, MembershipPathCelebrationRenderer.pathY(0.75, smooth), 1e-9);
			assertEquals(-0.55, MembershipPathCelebrationRenderer.pathY(1, smooth), 1e-9);
			for (int i = 0; i <= 100; i++) {
				double u = i / 100.0;
				double y = MembershipPathCelebrationRenderer.pathY(u, smooth);
				assertTrue(y >= -0.550001 && y <= 0.300001);
				assertEquals(y, MembershipPathCelebrationRenderer.pathY(1 - u, smooth), 1e-9);
			}
		}
	}
}
