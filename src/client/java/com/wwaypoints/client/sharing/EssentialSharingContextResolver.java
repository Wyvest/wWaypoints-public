package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolves the same sharing identity on both sides of an Essential-hosted world. */
final class EssentialSharingContextResolver {
	private static final Pattern SPS_ADDRESS = Pattern.compile(
		"^([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})\\.essential-sps(?::\\d{1,5})?$"
	);

	/**
	 * The Essential entry point, resolved once.
	 *
	 * Absent is the common case and was the expensive one. This ran Class.forName
	 * on every client tick, so on an installation without Essential every tick
	 * threw ClassNotFoundException, and the loader searched all 183 mod jars
	 * before deciding. A profile attributed 2.86% of client CPU to this mod, and
	 * effectively all of it was this failed lookup.
	 *
	 * Caching is safe in both directions because mods cannot appear or disappear
	 * mid-session: the answer is fixed for the lifetime of the process. Held as a
	 * class rather than a boolean so the success path stops re-resolving too.
	 */
	private static volatile boolean essentialResolved;
	private static volatile Class<?> essentialClass;
	/** Counts actual loader lookups, so a test can prove there is only ever one. */
	private static final java.util.concurrent.atomic.AtomicInteger LOOKUPS =
		new java.util.concurrent.atomic.AtomicInteger();

	private EssentialSharingContextResolver() {
	}

	/** Null when Essential is not installed. Looks it up at most once. */
	private static Class<?> essential() {
		if (!essentialResolved) {
			LOOKUPS.incrementAndGet();
			try {
				essentialClass = Class.forName("gg.essential.Essential", false,
					EssentialSharingContextResolver.class.getClassLoader());
			} catch (ClassNotFoundException | LinkageError absent) {
				essentialClass = null;
			}
			essentialResolved = true;
		}
		return essentialClass;
	}

	/** Test seam: forget the cached answer. */
	static void forgetEssentialForTesting() {
		essentialResolved = false;
		essentialClass = null;
		LOOKUPS.set(0);
	}

	static int lookupsForTesting() { return LOOKUPS.get(); }

	static Class<?> essentialForTesting() { return essential(); }

	static Identity resolve(Minecraft client) {
		if (client == null) return null;
		Class<?> essentialClass = essential();
		if (essentialClass == null) return null;
		try {
			Object essential = essentialClass.getMethod("getInstance").invoke(null);
			Object connectionManager = essentialClass.getMethod("getConnectionManager").invoke(essential);
			Object spsManager = connectionManager.getClass().getMethod("getSpsManager").invoke(connectionManager);
			Object session;
			if (client.getSingleplayerServer() != null) {
				session = spsManager.getClass().getMethod("getLocalSession").invoke(spsManager);
			} else {
				UUID host = hostFromAddress(client.getCurrentServer() != null ? client.getCurrentServer().ip : null);
				if (host == null) return null;
				Method remoteSession = spsManager.getClass().getMethod("getRemoteSession", UUID.class);
				session = remoteSession.invoke(spsManager, host);
			}
			return identityFromSession(session);
		} catch (ReflectiveOperationException | LinkageError ignored) {
			return null;
		}
	}

	static Identity identity(UUID host, String worldName) {
		if (host == null || worldName == null || worldName.isBlank()) return null;
		String normalizedWorld = worldName.trim();
		String digest = sha256(host + "\n" + normalizedWorld);
		return new Identity("essential-sps:" + host, "essential-world:" + digest);
	}

	static UUID hostFromAddress(String address) {
		if (address == null) return null;
		Matcher matcher = SPS_ADDRESS.matcher(address.trim());
		if (!matcher.matches()) return null;
		try {
			return UUID.fromString(matcher.group(1));
		} catch (IllegalArgumentException ignored) {
			return null;
		}
	}

	private static Identity identityFromSession(Object session) throws ReflectiveOperationException {
		if (session == null) return null;
		UUID host = (UUID)session.getClass().getMethod("getHostUUID").invoke(session);
		String worldName = (String)session.getClass().getMethod("getWorldName").invoke(session);
		return identity(host, worldName);
	}

	private static String sha256(String value) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 is unavailable", impossible);
		}
	}

	record Identity(String serverKey, String worldKey) {
	}
}
