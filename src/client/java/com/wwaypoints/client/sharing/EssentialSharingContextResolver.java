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

	private EssentialSharingContextResolver() {
	}

	static Identity resolve(Minecraft client) {
		if (client == null) return null;
		try {
			Class<?> essentialClass = Class.forName("gg.essential.Essential", false,
				EssentialSharingContextResolver.class.getClassLoader());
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
		} catch (ClassNotFoundException ignored) {
			return null;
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
