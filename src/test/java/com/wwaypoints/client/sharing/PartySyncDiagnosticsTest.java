package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartySyncDiagnosticsTest {
	@Test
	void eventBufferIsBoundedDrainableAndDisabledForInstalledRuns() {
		var enabled = new PartySyncDiagnostics(true);
		for (int index = 0; index < 150; index++) {
			enabled.event("read_completed", index, index, true, false, 200, 5);
		}
		var events = enabled.drainEvents();
		assertEquals(128, events.size());
		assertEquals(23, events.get(0).sequence());
		assertEquals(149, events.get(127).revision());
		assertTrue(enabled.drainEvents().isEmpty());
		var disabled = new PartySyncDiagnostics(false);
		disabled.event("read_started", 1, 2, false, true, 0, 0);
		assertTrue(disabled.drainEvents().isEmpty());
	}
	@Test
	void separatesReadWriteAndCallbackDelaysWithoutAddingNetworkTimesTogether() {
		var telemetry = new PartySyncDiagnostics(true);
		telemetry.observe(1000, true, false, true, false);
		telemetry.tick(1000);
		telemetry.observe(1150, true, true, false, false);
		telemetry.tick(1150);
		telemetry.observe(1350, true, false, false, false);
		telemetry.uploading(350);
		telemetry.completed(220, 18, 5);
		var result = telemetry.snapshot();
		assertEquals(350, result.queuedMs());
		assertEquals(150, result.uploadBlockedMs());
		assertEquals(200, result.refreshBlockedMs());
		assertEquals(220, result.requestMs());
		assertEquals(18, result.callbackQueueMs());
		assertEquals(5, result.revision());
	}

	@Test
	void disabledTelemetryDoesNotAccumulateAndNewUploadsResetWaits() {
		var disabled = new PartySyncDiagnostics(false);
		disabled.observe(1000, true, true, true, true);
		disabled.uploading(500);
		assertEquals(0, disabled.snapshot().uploads());
		var enabled = new PartySyncDiagnostics(true);
		enabled.observe(1000, true, true, false, false);
		enabled.observe(1200, true, false, false, false);
		enabled.uploading(200);
		enabled.observe(1300, true, false, false, false);
		enabled.observe(1400, true, false, false, false);
		enabled.uploading(100);
		enabled.completed(200, 0, 2);
		assertEquals(2, enabled.snapshot().uploads());
		assertEquals(0, enabled.snapshot().refreshBlockedMs());
		enabled.uploading(100);
		assertEquals(2, enabled.snapshot().uploads(), "Draining the next upload must not hide the previous completion");
	}
}
