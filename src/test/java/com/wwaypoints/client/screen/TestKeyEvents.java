package com.wwaypoints.client.screen;

import net.minecraft.client.input.KeyEvent;

final class TestKeyEvents {
	private TestKeyEvents() { }

	static KeyEvent press(int key) {
		//? if >=26.4
		//return new KeyEvent(key, 0, 0, false);
		//? if <26.4
		return new KeyEvent(key, 0, 0);
	}
}
