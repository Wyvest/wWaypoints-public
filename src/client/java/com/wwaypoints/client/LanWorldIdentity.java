package com.wwaypoints.client;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;

/** LAN discovery metadata identifies the host; the biome seed distinguishes their worlds. */
public final class LanWorldIdentity {
	private LanWorldIdentity() { }

	public record Description(String host, String world) { }
	public record Identity(String key, String label, boolean automatic) { }

	public static Description description(String text) {
		if (text == null || text.length() > 1024) return null;
		int separator = text.indexOf(" - ");
		if (separator < 0) return null;
		String host = text.substring(0, separator).trim();
		String world = text.substring(separator + 3).trim();
		return host.matches("[A-Za-z0-9_]{3,16}") && !world.isEmpty()
			? new Description(host, world) : null;
	}

	public static Identity resolve(boolean listedLan, String name, String motd, String address, long seed) {
		return resolve(listedLan, name, motd, address, Long.toUnsignedString(seed, 16));
	}

	// 26.4 removed the biome seed from the login packet. Avoid folding every
	// world on a host into one profile when the advertisement names the world.
	public static Identity withoutSeed(boolean listedLan, String name, String motd, String address) {
		return resolve(listedLan, name, motd, address, null);
	}

	private static Identity resolve(boolean listedLan, String name, String motd, String address, String fingerprint) {
		String localHost = localHost(address);
		if (!listedLan && localHost == null) return null;
		Description description = description(motd);
		// Vanilla's LAN browser passes the advertisement as ServerData.name, not motd.
		if (description == null && listedLan) description = description(name);
		if (description != null) {
			if (fingerprint == null) fingerprint = "name:" + description.world();
			return new Identity("lan-host:" + description.host().toLowerCase(Locale.ROOT) + "\n" + fingerprint,
				description.host() + " - " + description.world(), true);
		}
		String host = localHost != null ? localHost : host(address);
		if (host == null) return null;
		// Direct connections have no reliable LAN flag: only opt in after an explicit selection.
		return new Identity("lan-address:" + host + "\n" + (fingerprint != null ? fingerprint : "unidentified"), host, listedLan && fingerprint != null);
	}

	/** Returns only a validated private/loopback literal, never resolving a hostname through DNS. */
	public static String localHost(String address) {
		String host = host(address);
		if (host == null) return null;
		if (host.equals("localhost")) return host;
		if (host.indexOf(':') >= 0) {
			if (!host.matches("[0-9a-f:]+")) return null;
			try {
				InetAddress parsed = InetAddress.getByName(host);
				byte[] bytes = parsed.getAddress();
				return parsed.isLoopbackAddress() || parsed.isLinkLocalAddress() || parsed.isSiteLocalAddress()
					|| bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc ? parsed.getHostAddress() : null;
			} catch (UnknownHostException ignored) {
				return null;
			}
		}
		String[] parts = host.split("\\.", -1);
		if (parts.length != 4) return null;
		int[] octets = new int[4];
		for (int i = 0; i < 4; i++) {
			if (!parts[i].matches("[0-9]{1,3}")) return null;
			octets[i] = Integer.parseInt(parts[i]);
			if (octets[i] > 255) return null;
		}
		boolean local = octets[0] == 10 || octets[0] == 127
			|| octets[0] == 192 && octets[1] == 168
			|| octets[0] == 172 && octets[1] >= 16 && octets[1] <= 31
			|| octets[0] == 169 && octets[1] == 254
			|| octets[0] == 100 && octets[1] >= 64 && octets[1] <= 127;
		return local ? octets[0] + "." + octets[1] + "." + octets[2] + "." + octets[3] : null;
	}

	private static String host(String address) {
		if (address == null || address.isBlank()) return null;
		String value = address.trim().toLowerCase(Locale.ROOT);
		if (value.startsWith("[")) {
			int end = value.indexOf(']');
			if (end < 0 || end + 1 < value.length() && !validPort(value.substring(end + 1))) return null;
			return value.substring(1, end);
		}
		int colon = value.indexOf(':');
		if (colon >= 0 && colon == value.lastIndexOf(':')) {
			if (!validPort(value.substring(colon))) return null;
			value = value.substring(0, colon);
		}
		return value.isBlank() ? null : value;
	}

	private static boolean validPort(String value) {
		if (!value.matches(":[0-9]{1,5}")) return false;
		int port = Integer.parseInt(value.substring(1));
		return port > 0 && port <= 65535;
	}
}
