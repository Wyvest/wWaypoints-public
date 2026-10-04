package com.wwaypoints.client;

import com.wwaypoints.client.compat.ClientScreenCompat;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Preloads this mod's own client classes so the first screen open does not pay for
 * several hundred of them at once.
 *
 * <p>Opening the waypoint menu or settings for the first time in a session touches most of
 * {@code com.wwaypoints.client}: the jar entry has to be read and inflated, the loader's
 * transformers have to run over it, the class has to be defined, verified, and its static
 * initializer has to run. None of that work depends on anything the player does, so it is
 * moved off the open.
 *
 * <p>The work is split in two deliberately:
 *
 * <ul>
 *   <li>loading runs on a background daemon thread with initialization <em>disabled</em>.
 *       A static initializer run from the wrong thread can touch Minecraft or GPU state that
 *       only the client thread may touch, and an initializer that throws poisons its class for
 *       the rest of the session. Defining the class is the expensive part and is thread-safe;</li>
 *   <li>initialization runs on the client thread, in small per-tick slices, and only once a
 *       world is loaded. That is the same thread and the same game state a real screen open
 *       would have, so a static initializer cannot observe anything it would not observe
 *       normally.</li>
 * </ul>
 *
 * <p>The class list is generated at build time by {@code build.mixin-resources.gradle.kts} from
 * the client sources, so new classes are covered without anyone maintaining a list. Entries that
 * this build does not ship (version- or loader-gated files) are skipped silently; the list is a
 * hint, never a requirement. Names before the {@value #LOAD_ONLY_MARKER} line are UI classes that
 * are also initialized; names after it are only loaded, because initializing a service would
 * start work the session may never need.
 *
 * <p>Set {@code -Dwwaypoints.guiWarmup=false} to switch the whole thing off.
 */
public final class GuiWarmup {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final String CLASS_LIST_RESOURCE = "/assets/wwaypoints/gui-warmup-classes.txt";
	private static final String DISABLE_PROPERTY = "wwaypoints.guiWarmup";
	static final String LOAD_ONLY_MARKER = "#load-only";

	/** Lets the title screen finish its own startup burst before competing for disk and CPU. */
	private static final int LOAD_START_DELAY_TICKS = 40;
	/** Keeps the background thread from monopolising a core on single- and dual-core machines. */
	private static final int LOAD_YIELD_EVERY = 32;
	/**
	 * Below normal rather than minimum. At minimum priority Windows starves the thread for as
	 * long as the game is loading a world, which turned a third of a second of work into
	 * seventeen; below normal still yields to every game thread but gets scheduled.
	 */
	private static final int LOAD_THREAD_PRIORITY = Thread.MIN_PRIORITY + 2;
	/** Small enough to stay inside one tick's slack at 20 TPS even on a slow machine. */
	private static final long INIT_BUDGET_NANOS = 750_000L;

	private GuiWarmup() {
	}

	private static boolean loadStarted;
	private static int ticksBeforeLoad;

	private static volatile List<String> initNames = Collections.emptyList();
	private static volatile boolean initListReady;

	private static int initCursor;
	private static boolean initFinished;
	private static long initElapsedNanos;

	/** Called every client tick from the loader-neutral tick entry point. Cheap once finished. */
	public static void tick(Minecraft client) {
		if (initFinished) return;
		if (!loadStarted) {
			if (++ticksBeforeLoad < LOAD_START_DELAY_TICKS) return;
			loadStarted = true;
			if (!enabled()) {
				initFinished = true;
				return;
			}
			startLoadThread();
			return;
		}
		if (!initListReady) return;
		initialiseSlice(client);
	}

	public static boolean finished() {
		return initFinished;
	}

	private static boolean enabled() {
		return !"false".equalsIgnoreCase(System.getProperty(DISABLE_PROPERTY));
	}

	private static void startLoadThread() {
		Thread thread = new Thread(GuiWarmup::loadAll, "wwaypoints-gui-warmup");
		thread.setDaemon(true);
		thread.setPriority(LOAD_THREAD_PRIORITY);
		thread.start();
	}

	private static void loadAll() {
		long startedAt = System.nanoTime();
		ClassList list = readClassList();
		ClassLoader loader = GuiWarmup.class.getClassLoader();
		List<String> initable = new ArrayList<>(list.initNames.size());
		Tally tally = new Tally();
		boolean uninterrupted = loadGroup(list.initNames, loader, tally, initable);
		// Published before the rest is loaded: the client thread can start initialising the UI
		// classes while this thread is still working through the services behind them. Under a
		// quick join, where every core is busy loading the world, that is the difference between
		// a warm UI and one still waiting on a background thread that barely gets scheduled.
		initNames = initable;
		initListReady = true;
		if (!uninterrupted || !loadGroup(list.loadOnlyNames, loader, tally, null)) return;
		LOGGER.info(
			"GUI warmup loaded {} classes in {} ms ({} not present in this build)",
			tally.loaded,
			(System.nanoTime() - startedAt) / 1_000_000L,
			tally.skipped
		);
	}

	/**
	 * Loads one group, collecting the names that resolved into {@code loadedInto} when given.
	 * Returns false when the thread was interrupted and the warmup should stop.
	 */
	private static boolean loadGroup(List<String> names, ClassLoader loader, Tally tally, List<String> loadedInto) {
		for (String name : names) {
			if (load(name, loader)) {
				tally.loaded++;
				if (loadedInto != null) loadedInto.add(name);
			} else {
				tally.skipped++;
			}
			if (++tally.sinceYield >= LOAD_YIELD_EVERY) {
				tally.sinceYield = 0;
				// Yield rather than sleep: Windows rounds a one millisecond sleep up to the
				// current timer resolution, which is the game's to decide, not this thread's.
				Thread.yield();
				if (Thread.currentThread().isInterrupted()) return false;
			}
		}
		return true;
	}

	private static boolean load(String name, ClassLoader loader) {
		try {
			warmNestedTypes(Class.forName(name, false, loader));
			return true;
		} catch (Throwable ignored) {
			// Version- or loader-gated source file that this build does not contain.
			return false;
		}
	}

	/**
	 * Nested types are separate class files that loading the outer class does not pull in.
	 * Reading the member list is what defines them; the returned array is not needed.
	 */
	private static void warmNestedTypes(Class<?> type) {
		try {
			type.getDeclaredClasses();
		} catch (Throwable ignored) {
			// A member type whose signature references an absent optional dependency.
		}
	}

	/**
	 * Runs static initializers in small slices. Waiting for a world keeps this on the same game
	 * state a real screen open has, and skipping while a screen is open keeps the budget away
	 * from the frames the player is actually looking at.
	 */
	private static void initialiseSlice(Minecraft client) {
		List<String> names = initNames;
		if (initCursor >= names.size()) {
			finishInit(names.size());
			return;
		}
		if (client == null || client.level == null || client.player == null) return;
		if (ClientScreenCompat.screen(client) != null) return;
		ClassLoader loader = GuiWarmup.class.getClassLoader();
		long deadline = System.nanoTime() + INIT_BUDGET_NANOS;
		while (initCursor < names.size()) {
			String name = names.get(initCursor++);
			long startedAt = System.nanoTime();
			try {
				Class.forName(name, true, loader);
			} catch (Throwable ignored) {
				// A class that cannot initialise here would not have initialised on open either.
			}
			initElapsedNanos += System.nanoTime() - startedAt;
			if (System.nanoTime() >= deadline) return;
		}
		finishInit(names.size());
	}

	private static void finishInit(int count) {
		initFinished = true;
		LOGGER.info(
			"GUI warmup initialised {} classes using {} ms of tick time",
			count,
			initElapsedNanos / 1_000_000L
		);
	}

	private static ClassList readClassList() {
		List<String> initNames = new ArrayList<>();
		List<String> loadOnlyNames = new ArrayList<>();
		List<String> target = initNames;
		try (InputStream stream = GuiWarmup.class.getResourceAsStream(CLASS_LIST_RESOURCE)) {
			if (stream == null) return new ClassList(initNames, loadOnlyNames);
			BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) {
				String name = line.trim();
				if (name.isEmpty()) continue;
				if (LOAD_ONLY_MARKER.equals(name)) {
					target = loadOnlyNames;
				} else if (name.charAt(0) != '#') {
					target.add(name);
				}
			}
		} catch (Throwable ignored) {
			// Without the generated list the mod simply loads its classes on demand as before.
		}
		return new ClassList(initNames, loadOnlyNames);
	}

	private static final class ClassList {
		final List<String> initNames;
		final List<String> loadOnlyNames;

		ClassList(List<String> initNames, List<String> loadOnlyNames) {
			this.initNames = initNames;
			this.loadOnlyNames = loadOnlyNames;
		}
	}

	private static final class Tally {
		int loaded;
		int skipped;
		int sinceYield;
	}
}
