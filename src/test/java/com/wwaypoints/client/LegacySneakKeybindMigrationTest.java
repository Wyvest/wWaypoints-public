package com.wwaypoints.client;

//? if ornithe {
/*import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 1.8.9 saves an unbound key as code 0; turning sneak extras off must still hand vanilla sneak the toggle key.
class LegacySneakKeybindMigrationTest {
	@Test
	void unboundSneakGetsTheToggleKey() {
		assertEquals(new SneakKeybindMigration.Bindings("42", "42"), SneakKeybindMigration.planHoldRestore("0", "42"));
	}

	@Test
	void boundSneakIsLeftAlone() {
		assertEquals(new SneakKeybindMigration.Bindings("29", "42"), SneakKeybindMigration.planHoldRestore("29", "42"));
		assertEquals(new SneakKeybindMigration.Bindings("0", "0"), SneakKeybindMigration.planHoldRestore("0", "0"));
	}
}
*///?}
