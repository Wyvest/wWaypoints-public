//? if >=26.3 {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLScancode;

// Preserves shared input call sites while Minecraft uses SDL instead of GLFW.
public final class GLFW26 {
	private GLFW26() {}

	public static final int GLFW_KEY_UNKNOWN = 0;
	public static final int GLFW_PRESS = InputConstants.PRESS;
	public static final int GLFW_KEY_0 = InputConstants.KEY_0;
	public static final int GLFW_KEY_1 = InputConstants.KEY_1;
	public static final int GLFW_KEY_5 = InputConstants.KEY_5;
	public static final int GLFW_KEY_6 = InputConstants.KEY_6;
	public static final int GLFW_KEY_9 = InputConstants.KEY_9;
	public static final int GLFW_KEY_A = InputConstants.KEY_A;
	public static final int GLFW_KEY_C = InputConstants.KEY_C;
	public static final int GLFW_KEY_F = InputConstants.KEY_F;
	public static final int GLFW_KEY_J = InputConstants.KEY_J;
	public static final int GLFW_KEY_K = InputConstants.KEY_K;
	public static final int GLFW_KEY_M = InputConstants.KEY_M;
	public static final int GLFW_KEY_N = InputConstants.KEY_N;
	public static final int GLFW_KEY_R = InputConstants.KEY_R;
	public static final int GLFW_KEY_V = InputConstants.KEY_V;
	public static final int GLFW_KEY_X = InputConstants.KEY_X;
	public static final int GLFW_KEY_Y = InputConstants.KEY_Y;
	public static final int GLFW_KEY_Z = InputConstants.KEY_Z;
	public static final int GLFW_KEY_BACKSPACE = InputConstants.KEY_BACKSPACE;
	public static final int GLFW_KEY_DELETE = InputConstants.KEY_DELETE;
	public static final int GLFW_KEY_DOWN = InputConstants.KEY_DOWN;
	public static final int GLFW_KEY_END = InputConstants.KEY_END;
	public static final int GLFW_KEY_ENTER = InputConstants.KEY_RETURN;
	public static final int GLFW_KEY_ESCAPE = InputConstants.KEY_ESCAPE;
	public static final int GLFW_KEY_HOME = InputConstants.KEY_HOME;
	public static final int GLFW_KEY_KP_0 = InputConstants.KEY_NUMPAD0;
	public static final int GLFW_KEY_KP_7 = InputConstants.KEY_NUMPAD7;
	public static final int GLFW_KEY_KP_9 = InputConstants.KEY_NUMPAD9;
	public static final int GLFW_KEY_KP_DECIMAL = SDLScancode.SDL_SCANCODE_KP_PERIOD;
	public static final int GLFW_KEY_KP_ENTER = InputConstants.KEY_NUMPADENTER;
	public static final int GLFW_KEY_KP_SUBTRACT = SDLScancode.SDL_SCANCODE_KP_MINUS;
	public static final int GLFW_KEY_LEFT = InputConstants.KEY_LEFT;
	public static final int GLFW_KEY_LEFT_BRACKET = InputConstants.KEY_LBRACKET;
	public static final int GLFW_KEY_RIGHT_BRACKET = InputConstants.KEY_RBRACKET;
	public static final int GLFW_KEY_TAB = InputConstants.KEY_TAB;
	public static final int GLFW_KEY_LEFT_CONTROL = InputConstants.KEY_LCONTROL;
	public static final int GLFW_KEY_MINUS = InputConstants.KEY_MINUS;
	public static final int GLFW_KEY_PERIOD = InputConstants.KEY_PERIOD;
	public static final int GLFW_KEY_RIGHT = InputConstants.KEY_RIGHT;
	public static final int GLFW_KEY_RIGHT_CONTROL = InputConstants.KEY_RCONTROL;
	public static final int GLFW_KEY_SPACE = InputConstants.KEY_SPACE;
	public static final int GLFW_KEY_UP = InputConstants.KEY_UP;

	// Screen controllers use the established zero-based mouse numbering. Native
	// events are converted at their read boundary, and keybinding keys remain native.
	public static final int GLFW_MOUSE_BUTTON_LEFT = 0;
	public static final int GLFW_MOUSE_BUTTON_RIGHT = 1;
	public static final int GLFW_MOUSE_BUTTON_4 = 3;
	public static final int GLFW_MOUSE_BUTTON_5 = 4;
	public static final int GLFW_PLATFORM_WAYLAND = 393219;

	public static int glfwGetKey(long window, int key) {
		return InputConstants.isKeyDown(key) ? GLFW_PRESS : 0;
	}

	// The caller supplies a native keybinding value, not a screen button index.
	public static int glfwGetMouseButton(long window, int button) {
		if (button < 1 || button > 31) return 0;
		return (SDLMouse.nSDL_GetMouseState(0, 0) & (1 << (button - 1))) != 0 ? GLFW_PRESS : 0;
	}

	public static int glfwGetPlatform() {
		return "wayland".equalsIgnoreCase(Window.getPlatform()) ? GLFW_PLATFORM_WAYLAND : 0;
	}

	public static long glfwCreateStandardCursor(int shape) {
		return SDLMouse.SDL_CreateSystemCursor(shape == 221188
			? SDLMouse.SDL_SYSTEM_CURSOR_POINTER : SDLMouse.SDL_SYSTEM_CURSOR_DEFAULT);
	}

	public static void glfwSetCursor(long window, long cursor) {
		SDLMouse.SDL_SetCursor(cursor);
	}
}
*///?}
