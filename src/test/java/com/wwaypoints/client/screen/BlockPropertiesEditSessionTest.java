package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockPropertiesEditSessionTest {
	@Test void dragUpdatesStayLiveButWriteOnlyOnceOnRelease() {
		var writes = new AtomicInteger();
		var edits = new BlockPropertiesEditSession(writes::incrementAndGet);
		var preset = new LabelPreset();
		edits.begin();
		for (int value = 0; value <= 100; value++) {
			preset.fillOpacityPercent = value;
			edits.save(preset);
		}
		assertEquals(100, preset.fillOpacityPercent);
		assertEquals(0, writes.get());
		edits.finish();
		assertEquals(1, writes.get());
		edits.finish();
		assertEquals(1, writes.get());
		edits.save(preset);
		assertEquals(2, writes.get(), "Keyboard and reset changes persist immediately");
	}
}
