package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FolderNavigationKeybindService;
import com.wwaypoints.client.Waypoint;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class WaypointFolderKeybindCaptureController {
	private WaypointFolderKeybindCaptureController() {
	}

	static boolean active(WaypointListScreen screen) {
		return screen != null && screen.folderKeybindCaptureId != null;
	}

	static void begin(WaypointListScreen screen) {
		if (screen == null || screen.selected == null || screen.selected.getType() != Waypoint.Type.FOLDER || screen.isSelectedLockedIncludingContainers()) {
			return;
		}
		screen.clearTextInputFocus();
		screen.folderKeybindCaptureId = screen.selected.getId();
		refresh(screen);
	}

	static void cancel(WaypointListScreen screen) {
		if (screen == null) {
			return;
		}
		screen.folderKeybindCaptureId = null;
		refresh(screen);
	}

	/** The next key belongs to the folder whose shortcut was being changed, never to another selection. */
	static void cancelIfTargetChanged(WaypointListScreen screen) {
		if (active(screen) && !stillEditing(screen.folderKeybindCaptureId, screen.selected, screen.multiSelectedIds.size(),
			screen.isSelectedLockedIncludingContainers())) cancel(screen);
	}

	static boolean stillEditing(String folderId, Waypoint selected, int markedRows, boolean locked) {
		return selected != null && selected.getId().equals(folderId) && markedRows <= 1 && !locked;
	}

	static boolean handleKey(WaypointListScreen screen, net.minecraft.client.input.KeyEvent event) {
		if (!active(screen)) {
			return false;
		}
		if (event == null) {
			cancel(screen);
			return true;
		}
		int keyCode = event.key();
		if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
			complete(screen, null);
			return true;
		}
		InputConstants.Key key = WaypointsClient.resolveInputKey(event);
		if (!FolderNavigationKeybindService.isKeyboardBindable(key)) {
			screen.showStatusToast("Use a keyboard key for folder navigation.");
			return true;
		}
		complete(screen, key);
		return true;
	}

	static boolean handleChar(WaypointListScreen screen) {
		return active(screen);
	}

	private static void complete(WaypointListScreen screen, InputConstants.Key key) {
		if (screen == null || screen.selected == null || screen.selected.getType() != Waypoint.Type.FOLDER) {
			cancel(screen);
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			cancel(screen);
			return;
		}
		screen.pushUndoState();
		boolean changed = FolderNavigationKeybindService.bindFolder(WaypointsClient.waypointManager, screen.selected, key);
		screen.folderKeybindCaptureId = null;
		if (changed) {
			WaypointsClient.saveWaypoints();
			screen.showStatusToast(key == null ? "Folder keybind cleared." : "Folder keybind set to " + FolderNavigationKeybindService.displayLabel(screen.selected.getFolderNavigationKeybind()).getString() + ".");
		}
		screen.updateActionButtons();
		refresh(screen);
	}

	private static void refresh(WaypointListScreen screen) {
		if (screen != null && screen.folderKeybindRow != null) {
			screen.folderKeybindRow.setMessage(Component.empty());
		}
	}
}
