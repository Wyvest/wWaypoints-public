package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class FolderNavigationKeybindService {
	private static final Set<String> heldFolderIds = new HashSet<>();
	private static final Set<String> activeFolderIds = new HashSet<>();

	private FolderNavigationKeybindService() {
	}

	public static boolean isKeyboardBindable(InputConstants.Key key) {
		return key != null
			&& key.getType() == InputConstants.Type.KEYSYM
			&& !KeyInputService.isUnknown(key)
			&& key.getValue() > 0;
	}

	public static String normalizedKeyName(InputConstants.Key key) {
		return isKeyboardBindable(key) ? KeyInputService.keyName(key) : null;
	}

	public static Component displayLabel(String keyName) {
		return KeyInputService.displayLabel(keyName);
	}

	public static boolean bindFolder(WaypointManager manager, Waypoint folder, InputConstants.Key key) {
		if (manager == null || folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return false;
		}
		String next = normalizedKeyName(key);
		String previous = folder.getFolderNavigationKeybind();
		boolean changed = false;
		if (next == null) {
			if (folder.hasFolderNavigationKeybind()) {
				folder.clearFolderNavigationKeybind();
				changed = true;
			}
			heldFolderIds.remove(folder.getId());
			return changed;
		}
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null || waypoint == folder || waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			if (next.equals(waypoint.getFolderNavigationKeybind())) {
				waypoint.clearFolderNavigationKeybind();
				heldFolderIds.remove(waypoint.getId());
				changed = true;
			}
		}
		if (!next.equals(previous)) {
			folder.setFolderNavigationKeybind(next);
			heldFolderIds.remove(folder.getId());
			changed = true;
		}
		return changed;
	}

	public static void tick(Minecraft client, WaypointManager manager, WaypointMenuNavigation.State navigation, Runnable save, Runnable notifyChanged, Consumer<Component> feedback) {
		if (client == null || manager == null || navigation == null || client.player == null || client.level == null || client.getWindow() == null) {
			heldFolderIds.clear();
			return;
		}
		if (com.wwaypoints.client.compat.ClientScreenCompat.screen(client) != null) {
			heldFolderIds.clear();
			return;
		}
		activeFolderIds.clear();
		boolean changed = false;
		List<Waypoint> waypoints = manager.getInternal();
		for (int i = 0, n = waypoints.size(); i < n; i++) {
			Waypoint folder = waypoints.get(i);
			if (folder == null || folder.getType() != Waypoint.Type.FOLDER || !folder.hasFolderNavigationKeybind()) {
				continue;
			}
			String folderId = folder.getId();
			activeFolderIds.add(folderId);
			InputConstants.Key key = KeyInputService.keyFromName(folder.getFolderNavigationKeybind());
			// Folder keys are raw polls, so they need the same chord guard as the KeyMapping binds.
			if (freshPress(folderId, isDown(client, key), () -> KeybindModifierGuard.blockingModifierDown(key))) {
				if (ServerPolicyFeedback.rejectIfDisabled(client)) continue;
				ToggleResult result = toggleFolderScope(navigation, manager, folderId);
				if (!result.changed()) {
					continue;
				}
				changed = true;
				if (feedback != null && result.feedback() != null) {
					feedback.accept(result.feedback());
				}
			}
		}
		heldFolderIds.retainAll(activeFolderIds);
		if (changed) {
			if (save != null) {
				save.run();
			}
			if (notifyChanged != null) {
				notifyChanged.run();
			}
		}
	}

	/** A press that starts under a blocking modifier stays ineligible until the key is released. */
	static boolean freshPress(String folderId, boolean down, BooleanSupplier blocked) {
		if (!down) {
			heldFolderIds.remove(folderId);
			return false;
		}
		return heldFolderIds.add(folderId) && !blocked.getAsBoolean();
	}

	private static ToggleResult toggleFolderScope(WaypointMenuNavigation.State navigation, WaypointManager manager, String folderId) {
		if (navigation == null || manager == null || folderId == null || folderId.isBlank()) {
			return ToggleResult.UNCHANGED;
		}
		Waypoint folder = manager.getById(folderId);
		if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return ToggleResult.UNCHANGED;
		}
		List<WaypointMenuNavigation.Entry> before = List.copyOf(navigation.stack());
		boolean minimizing = navigation.activeType() == WaypointMenuNavigation.ScopeType.FOLDER && folderId.equals(navigation.activeId());
		if (minimizing) {
			if (navigation.canGoBack()) {
				navigation.goBack();
			} else {
				navigation.resetToRoot();
			}
		} else {
			navigation.enterFolder(folderId, manager);
		}
		if (before.equals(navigation.stack())) {
			return ToggleResult.UNCHANGED;
		}
		return new ToggleResult(true, Component.literal((minimizing ? "Minimizing " : "Maximizing ") + quote(folder.getName())));
	}

	private static String quote(String name) {
		String trimmed = name != null ? name.trim() : "";
		return "\"" + (trimmed.isBlank() ? "Folder" : trimmed) + "\"";
	}

	private static boolean isDown(Minecraft client, InputConstants.Key key) {
		if (!isKeyboardBindable(key)) {
			return false;
		}
		try {
			return InputConstants.isKeyDown(client.getWindow(), key.getValue());
		} catch (Throwable ignored) {
			try {
				return GLFW.glfwGetKey(client.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS;
			} catch (Throwable ignoredToo) {
				return false;
			}
		}
	}

	private record ToggleResult(boolean changed, Component feedback) {
		private static final ToggleResult UNCHANGED = new ToggleResult(false, null);
	}
}
