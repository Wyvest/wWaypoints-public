package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class ComposerSquareToggle extends UiFillBox implements DefaultSetting {
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;
	private Boolean defaultValue;
	ComposerSquareToggle(int x, int y, int width, int height, BooleanSupplier getter, Consumer<Boolean> setter) {
		super(x, y, width, height, getter, setter);
		this.getter = getter;
		this.setter = setter;
	}
	ComposerSquareToggle withDefault(boolean value) {
		defaultValue = value;
		return this;
	}

	@Override public boolean hasDefault() { return defaultValue != null; }
	@Override public boolean differsFromDefault() {
		return hasDefault() && getter.getAsBoolean() != defaultValue;
	}
	@Override public void revertToDefault() {
		if (hasDefault() && setter != null) setter.accept(defaultValue);
	}
}
