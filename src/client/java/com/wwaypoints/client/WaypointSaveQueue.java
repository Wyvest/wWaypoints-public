package com.wwaypoints.client;

import com.wwaypoints.WaypointsMod;
import com.wwaypoints.client.screen.UiToast;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class WaypointSaveQueue {
	private static final Object LOCK = new Object();
	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "wWaypoints Save");
		thread.setDaemon(true);
		return thread;
	});
	private static CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);
	/** Saves of the open world that did not reach the disk. Guarded by the writer's lock. */
	private static final Map<Path, FailedSave> FAILED = new HashMap<>();

	/** @param diskId what the file held after the failure, or null when it could not be read */
	private record FailedSave(WaypointStorage.PreparedSave save, String diskId) {}

	private WaypointSaveQueue() {
	}

	static void enqueue(WaypointStorage.PreparedSave save) {
		if (save != null) {
			enqueueTask(() -> write(save));
		}
	}

	private static void write(WaypointStorage.PreparedSave save) {
		boolean firstFailure;
		synchronized (WaypointStorageWriter.class) {
			if (tryWrite(save)) return;
			firstFailure = FAILED.put(key(save.path()), new FailedSave(save, diskId(save.path()))) == null;
		}
		// A full disk fails every autosave. Say it once per dimension, not after every edit.
		if (firstFailure) notifyNotSaved("Your latest waypoint changes are not saved yet. They will be tried again when you leave this world.");
	}

	/**
	 * Drains the queue when a world is left, then tries each failed save once more. Failed saves are
	 * forgotten afterwards, so they never reach another world.
	 */
	static boolean finish() {
		flush();
		boolean saved = true;
		synchronized (WaypointStorageWriter.class) {
			List<FailedSave> retries = List.copyOf(FAILED.values());
			FAILED.clear();
			for (FailedSave failed : retries) {
				Path path = failed.save().path();
				// Someone else replaced the file since. Never put older waypoints over it.
				if (failed.diskId() != null && !failed.diskId().equals(diskId(path))) {
					saved = false;
					WaypointsMod.LOGGER.warn("Waypoint changes in {} were not saved because the file changed", path.getFileName());
					continue;
				}
				if (tryWrite(failed.save())) continue;
				saved = false;
				WaypointsMod.LOGGER.error("Waypoint changes in {} were not saved", path.getFileName());
			}
		}
		if (!saved) notifyNotSaved("Your latest waypoint changes could not be saved. Check that the disk is not full and the wwaypoints folder is writable.");
		return saved;
	}

	/** Called by the writer: this file now holds something newer than any failed save. */
	static void written(Path path) {
		synchronized (WaypointStorageWriter.class) {
			FAILED.remove(key(path));
		}
	}

	/** A restored backup or a factory reset replaces the files these saves belonged to. */
	static void forgetFailedSaves() {
		synchronized (WaypointStorageWriter.class) {
			FAILED.clear();
		}
	}

	private static boolean tryWrite(WaypointStorage.PreparedSave save) {
		try {
			return WaypointStorage.writePrepared(save);
		} catch (RuntimeException error) {
			WaypointsMod.LOGGER.error("Cannot save waypoint dimension {}", save.path().getFileName(), error);
			return false;
		}
	}

	private static Path key(Path path) {
		return path.toAbsolutePath().normalize();
	}

	private static String diskId(Path path) {
		try {
			return WaypointSaveValidation.contentId(path);
		} catch (IOException unreadable) {
			return null;
		}
	}

	private static void notifyNotSaved(String message) {
		UiToast.post("waypoint-save", "Waypoints not saved", message, UiToast.Level.BAD, UiToast.Icon.WAYPOINT, System.currentTimeMillis());
	}

	static void enqueueTask(Runnable task) {
		if (task == null) {
			return;
		}
		synchronized (LOCK) {
			tail = tail.handle((ignored, error) -> null).thenRunAsync(() -> runSafely(task), EXECUTOR);
		}
	}

	static void flush() {
		while (true) {
			CompletableFuture<Void> pending;
			synchronized (LOCK) {
				pending = tail;
			}
			pending.join();
			synchronized (LOCK) {
				if (pending == tail) {
					return;
				}
			}
		}
	}

	private static void runSafely(Runnable task) {
		try {
			task.run();
		} catch (Throwable ignored) {
		}
	}
}
