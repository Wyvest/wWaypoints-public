package com.wwaypoints.client;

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

	private WaypointSaveQueue() {
	}

	static void enqueue(WaypointStorage.PreparedSave save) {
		if (save != null) {
			enqueueTask(() -> WaypointStorage.writePrepared(save));
		}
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
