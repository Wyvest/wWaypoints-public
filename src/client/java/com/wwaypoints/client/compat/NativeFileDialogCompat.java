package com.wwaypoints.client.compat;

import org.lwjgl.PointerBuffer;
//? if >=26.3 {
/*import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import java.util.concurrent.CompletableFuture;
*///?} else {
import org.lwjgl.util.tinyfd.TinyFileDialogs;
//?}

/** Native chooser compatibility; callers retain their existing worker and fallback flows. */
public final class NativeFileDialogCompat {
	private NativeFileDialogCompat() {}

	public static String open(String title, String initialPath, PointerBuffer patterns, String description, boolean multiple) {
		//? if >=26.3 {
		/*return show(false, title, initialPath, patterns, description, multiple);
		*///?} else {
		return TinyFileDialogs.tinyfd_openFileDialog(title, initialPath, patterns, description, multiple);
		//?}
	}

	public static String save(String title, String initialPath, PointerBuffer patterns, String description) {
		//? if >=26.3 {
		/*return show(true, title, initialPath, patterns, description, false);
		*///?} else {
		return TinyFileDialogs.tinyfd_saveFileDialog(title, initialPath, patterns, description);
		//?}
	}

	//? if >=26.3 {
	/*private static String show(boolean save, String title, String initialPath, PointerBuffer patterns,
			String description, boolean multiple) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.isSameThread()) {
			throw new IllegalStateException("File chooser must be awaited from a worker thread");
		}
		CompletableFuture<String> chosen = new CompletableFuture<>();
		// Keep the native filters and callback alive while SDL's asynchronous chooser is open.
		try (MemoryStack stack = MemoryStack.stackPush();
			 SDL_DialogFileCallback callback = SDL_DialogFileCallback.create((userdata, files, filter) -> {
				try {
					if (files == MemoryUtil.NULL) {
						chosen.completeExceptionally(new IllegalStateException(SDLError.SDL_GetError()));
					} else {
						long first = MemoryUtil.memGetAddress(files);
						chosen.complete(first == MemoryUtil.NULL ? null : MemoryUtil.memUTF8(first));
					}
				} catch (Throwable error) {
					chosen.completeExceptionally(error);
				}
			 })) {
			StringBuilder extensions = new StringBuilder();
			for (int i = patterns.position(); i < patterns.limit(); i++) {
				if (!extensions.isEmpty()) extensions.append(';');
				String pattern = MemoryUtil.memUTF8(patterns.get(i));
				extensions.append(pattern.startsWith("*.") ? pattern.substring(2) : pattern);
			}
			SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1, stack);
			filters.get(0).name(stack.UTF8(description)).pattern(stack.UTF8(extensions.toString()));
			minecraft.execute(() -> {
				int properties = SDLProperties.SDL_CreateProperties();
				try {
					if (properties == 0) throw new IllegalStateException(SDLError.SDL_GetError());
					SDLProperties.SDL_SetPointerProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_FILTERS_POINTER, filters.address());
					SDLProperties.SDL_SetNumberProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER, 1);
					SDLProperties.SDL_SetPointerProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_WINDOW_POINTER, minecraft.getWindow().handle());
					SDLProperties.SDL_SetStringProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_TITLE_STRING, title);
					SDLProperties.SDL_SetBooleanProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_MANY_BOOLEAN, multiple);
					if (initialPath != null) {
						SDLProperties.SDL_SetStringProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_LOCATION_STRING, initialPath);
					}
					SDLDialog.SDL_ShowFileDialogWithProperties(save ? SDLDialog.SDL_FILEDIALOG_SAVEFILE : SDLDialog.SDL_FILEDIALOG_OPENFILE,
						callback, MemoryUtil.NULL, properties);
				} catch (Throwable error) {
					chosen.completeExceptionally(error);
				} finally {
					if (properties != 0) SDLProperties.SDL_DestroyProperties(properties);
				}
			});
			return chosen.join();
		}
	}
	*///?}
}
