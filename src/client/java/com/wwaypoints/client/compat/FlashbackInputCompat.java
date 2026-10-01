package com.wwaypoints.client.compat;

import java.lang.reflect.Method;

/** Flashback uses ImGui text fields without opening a Minecraft Screen. */
public final class FlashbackInputCompat {
	private static final Hooks HOOKS = resolve();

	private FlashbackInputCompat() {}

	public static boolean keyboardCaptured() {
		return HOOKS != null && HOOKS.keyboardCaptured();
	}

	private static Hooks resolve() {
		try {
			ClassLoader loader = FlashbackInputCompat.class.getClassLoader();
			Class<?> replay = Class.forName("com.moulberry.flashback.editor.ui.ReplayUI", false, loader);
			return bind(replay);
		} catch (ReflectiveOperationException | LinkageError ignored) {
			// Flashback is optional; no Minecraft or ImGui classes are initialized during discovery.
		}
		return null;
	}

	static Hooks bind(Class<?> replay) throws ReflectiveOperationException {
		// Read its stored IO: the global ImGui context is restored after each draw call.
		// The return type also handles Flashback's relocated ImGui fork without a dependency.
		Method io = replay.getMethod("getIO");
		return new Hooks(replay.getMethod("isActive"), io,
			io.getReturnType().getMethod("getWantCaptureKeyboard"),
			io.getReturnType().getMethod("getWantTextInput"));
	}

	record Hooks(Method active, Method io, Method captureKeyboard, Method textInput) {
		boolean keyboardCaptured() {
			try {
				if (!Boolean.TRUE.equals(active.invoke(null))) return false;
				Object state = io.invoke(null);
				return state != null && (Boolean.TRUE.equals(captureKeyboard.invoke(state))
					|| Boolean.TRUE.equals(textInput.invoke(state)));
			} catch (ReflectiveOperationException | LinkageError ignored) {
				return false;
			}
		}
	}
}
