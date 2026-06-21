package com.wwaypoints.api.settings;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

public interface WwSettingsPageContext {
	void header(String text);

	void text(String label, String description);

	void toggle(String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, boolean enabled);

	void intSlider(
		String label,
		String description,
		IntSupplier getter,
		IntConsumer setter,
		int min,
		int max,
		int step,
		IntFunction<Component> valueLabel,
		int defaultValue
	);

	void button(String label, String description, Component buttonLabel, Runnable action, boolean enabled);
}
