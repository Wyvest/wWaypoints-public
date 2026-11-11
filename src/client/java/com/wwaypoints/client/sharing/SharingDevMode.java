package com.wwaypoints.client.sharing;

import java.util.function.BooleanSupplier;

/**
 * A development-only shortcut that lets a test client present a backend session token directly,
 * instead of signing in through the Minecraft challenge handshake.
 *
 * This exists so two offline developer clients can exercise sharing against the real backend
 * without two paid Microsoft accounts. It never weakens the backend: the token it supplies must
 * already be a valid session the operator created out of band, and the backend verifies it exactly
 * as it verifies any other session. It only skips the client's own Mojang step.
 *
 * It is gated on the development environment, not merely on a system property. A shipped jar runs
 * outside a development environment, so {@link #sessionToken()} returns empty there no matter what
 * properties are set, and the mod behaves exactly as it always has for real players. Keep that gate:
 * it is what stops this from becoming a way to attach to a session in a released build.
 */
final class SharingDevMode {
	private static final String TOKEN_PROPERTY = "wwaypoints.devSessionToken";

	private SharingDevMode() { }

	/** The operator-provided dev session token, or "" when not in a development launch. */
	static String sessionToken() { return sessionToken(SharingDevMode::development); }

	/**
	 * The gate is taken as an argument so a test can state what a shipped jar is -- an environment
	 * that reports false -- rather than relying on the test JVM happening to be one. It does not:
	 * Loom reports a development environment on some targets and not others, which is why the
	 * guarantee has to be pinned explicitly instead of observed.
	 */
	static String sessionToken(BooleanSupplier environment) {
		if (!environment.getAsBoolean()) return "";
		String token = System.getProperty(TOKEN_PROPERTY, "");
		return token == null ? "" : token.trim();
	}

	static boolean active() { return !sessionToken().isEmpty(); }

	static boolean active(BooleanSupplier environment) { return !sessionToken(environment).isEmpty(); }

	private static boolean development() {
		//? if fabric {
		try {
			return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
		} catch (RuntimeException | LinkageError unavailable) {
			return false;
		}
		//?} else
		//return false;
	}
}
