package com.wwaypoints.client.hoplite;

import java.util.Locale;
import java.util.regex.Pattern;

/** Known network aliases; never infer shared ownership from similar addresses or IPs. */
public final class HopliteNetwork {
	private static final Pattern HOST = Pattern.compile("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)*hoplite\\.gg");

	private HopliteNetwork() { }

	public static boolean isAddress(String address) {
		return port(address) > 0;
	}

	public static boolean sameNetwork(String first, String second) {
		if (first == null || second == null || first.isBlank() || second.isBlank()) return false;
		if (first.equals(second)) return true;
		// Only the standard Minecraft endpoint is a known network alias. Other ports keep exact identity.
		return port(first) == 25565 && port(second) == 25565;
	}

	private static int port(String address) {
		if (address == null) return -1;
		String host = address.trim().toLowerCase(Locale.ROOT);
		int port = 25565;
		int colon = host.indexOf(':');
		if (colon >= 0) {
			String value = host.substring(colon + 1);
			if (!value.matches("[0-9]{1,5}")) return -1;
			port = Integer.parseInt(value);
			if (port < 1 || port > 65535) return -1;
			host = host.substring(0, colon);
		}
		if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
		return host.length() <= 253 && HOST.matcher(host).matches() ? port : -1;
	}
}
