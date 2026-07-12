package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class ComposerSquareToggle extends UiFillBox {
	ComposerSquareToggle(int x, int y, int width, int height, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, width, height, getter, setter);
	}
}
