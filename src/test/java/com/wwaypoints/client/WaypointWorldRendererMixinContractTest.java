package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

final class WaypointWorldRendererMixinContractTest {
	@Test
	void keepsRenderMethodUnambiguousForOptionalModMixins() {
		long renderMethods = Arrays.stream(WaypointWorldRenderer.class.getDeclaredMethods())
			.filter(method -> method.getName().equals("render"))
			.count();

		assertEquals(1L, renderMethods,
			"WaypointWorldRenderer.render must remain unambiguous for optional integration mixins");
	}
}
