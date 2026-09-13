package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartyPowerPulseTest {
	@Test void decorativePulseIsBoundedAndRepeatsSlowly() {
		assertTrue(PartyPowerPulse.PERIOD_MILLIS >= 4000);
		for (long time = -4000; time <= 8000; time += 17) {
			var pulse = PartyPowerPulse.sample(time, true);
			assertTrue(pulse.position() >= 0 && pulse.position() <= 1);
			assertTrue(pulse.strength() >= 0 && pulse.strength() <= 1);
			assertTrue(pulse.arrival() >= 0 && pulse.arrival() <= 1);
			assertEquals(pulse, PartyPowerPulse.sample(time + PartyPowerPulse.PERIOD_MILLIS, true));
		}
	}

	@Test void energyTravelsFromPlayerToFolderThenFadesInsteadOfFlashing() {
		assertTrue(PartyPowerPulse.sample(800, true).position() < PartyPowerPulse.sample(1600, true).position());
		assertEquals(0, PartyPowerPulse.sample(0, true).strength());
		assertEquals(0, PartyPowerPulse.sample(3600, true).strength());
		assertTrue(PartyPowerPulse.sample(2800, true).arrival() > PartyPowerPulse.sample(1000, true).arrival());
	}

	@Test void reducedAndDisabledMotionKeepAStaticVisual() {
		assertEquals(PartyPowerPulse.sample(0, false), PartyPowerPulse.sample(1377, false));
		assertEquals(0, PartyPowerPulse.sample(1377, false).strength());
	}

	@Test void actionEmphasisIsSteadyOnHoverAndBoundedAtRest() {
		for (long time = 0; time < PartyPowerPulse.PERIOD_MILLIS; time += 17) {
			var pulse = PartyPowerPulse.sample(time, true);
			assertEquals(1.0F, pulse.actionIntensity(true));
			assertTrue(pulse.actionIntensity(false) >= 0.2F && pulse.actionIntensity(false) <= 0.65F);
		}
		assertEquals(PartyPowerPulse.sample(0, false).actionIntensity(false),
			PartyPowerPulse.sample(1500, false).actionIntensity(false));
	}
}
