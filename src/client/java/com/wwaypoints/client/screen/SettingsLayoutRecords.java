package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class ComposerDisclosureClip {
	final int startY;
	final int fullBottom;
	final int animatedBottom;

	ComposerDisclosureClip(int startY, int fullBottom, int animatedBottom) {
		this.startY = startY;
		this.fullBottom = fullBottom;
		this.animatedBottom = animatedBottom;
	}
}

final class RowActionTarget {
	final int x;
	final int y;
	final int w;
	final int h;
	final Runnable action;

	RowActionTarget(int x, int y, int w, int h, Runnable action) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.action = action;
	}

	Runnable action() {
		return action;
	}

	int x() {
		return x;
	}

	int y() {
		return y;
	}

	int w() {
		return w;
	}

	int h() {
		return h;
	}
}

final class RowText {
	final int y;
	final String label;
	final String description;
	final Component labelComponent;
	final Component descriptionComponent;
	final int boxHeight;
	final int x;
	final int w;
	final int labelColor;
	final int descColor;
	final Runnable action;
	final BooleanSupplier enabledSupplier;

	RowText(int y, String label, String description, int boxHeight, int x, int w, int labelColor, int descColor, Runnable action) {
		this(y, label, description, null, null, boxHeight, x, w, labelColor, descColor, action, null);
	}

	RowText(
		int y,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		int boxHeight,
		int x,
		int w,
		int labelColor,
		int descColor,
		Runnable action
	) {
		this(y, label, description, labelComponent, descriptionComponent, boxHeight, x, w, labelColor, descColor, action, null);
	}

	RowText(
		int y,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		int boxHeight,
		int x,
		int w,
		int labelColor,
		int descColor,
		Runnable action,
		BooleanSupplier enabledSupplier
	) {
		this.y = y;
		this.label = label;
		this.description = description;
		this.labelComponent = labelComponent;
		this.descriptionComponent = descriptionComponent;
		this.boxHeight = boxHeight;
		this.x = x;
		this.w = w;
		this.labelColor = labelColor;
		this.descColor = descColor;
		this.action = action;
		this.enabledSupplier = enabledSupplier;
	}

	boolean enabled() {
		return enabledSupplier == null || enabledSupplier.getAsBoolean();
	}
}

final class DynamicActiveBinding {
	final AbstractWidget widget;
	final BooleanSupplier activeSupplier;

	DynamicActiveBinding(AbstractWidget widget, BooleanSupplier activeSupplier) {
		this.widget = widget;
		this.activeSupplier = activeSupplier;
	}

	boolean active() {
		return activeSupplier == null || activeSupplier.getAsBoolean();
	}
}
