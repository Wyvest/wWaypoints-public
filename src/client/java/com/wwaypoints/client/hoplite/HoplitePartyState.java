package com.wwaypoints.client.hoplite;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Confirmed Hoplite system messages and complete party rosters, never ordinary player chat. */
public final class HoplitePartyState {
	private static final long OFFLINE_GRACE_MS = 5 * 60_000L;
	private static final String NAME = "([A-Za-z0-9_]{1,16})";
	private static final Pattern JOIN = Pattern.compile("^" + NAME + " has joined the party!$");
	private static final Pattern INVITED = Pattern.compile("^(?:You invited " + NAME
		+ " to the party!|" + NAME + " has been invited to your party!)$");
	private static final Pattern REMOVE = Pattern.compile("^" + NAME
		+ " (?:(?:was kicked from|has left) the party!"
		// Hoplite sends the timeout reason separately; the first line already confirms the removal.
		+ "|has been kicked from the party(?:!| for(?: being offline for too long!)?))$");
	private static final Pattern ACCEPT = Pattern.compile("^You accepted " + NAME + "'s party invite!$");
	private static final Pattern PROMOTE = Pattern.compile("^" + NAME
		// Hoplite may send "leader!" as a separate system message for long names.
		+ " has been promoted to the party(?: leader!)?$");
	private static final Pattern DISBAND = Pattern.compile("^" + NAME + " has disbanded the party!$");
	// Long nicknames can make Hoplite send "network!" as a separate system message.
	private static final Pattern DISCONNECT = Pattern.compile("^" + NAME + " has disconnected from the(?: network!.*)?$");
	private static final Pattern RECONNECT = Pattern.compile("^" + NAME + " has (?:reconnected|rejoined) (?:to )?(?:the )?network!.*$");
	private static final Pattern FRIEND_ONLINE = Pattern.compile("^Your friend " + NAME + " is now Online\\.$");
	private static final Pattern ALL_INVITE_ON = Pattern.compile(
		"^Party members (?:can now|are now allowed to) invite(?: players(?: to the party)?)?!?$");
	private static final Pattern ALL_INVITE_OFF = Pattern.compile(
		"^Party members (?:can no longer|are no longer allowed to) invite(?: players(?: to the party)?)?!?$");
	private final Set<String> members = new LinkedHashSet<>();
	private final Map<String, String> memberNames = new LinkedHashMap<>();
	private final Map<String, Long> offlineUntil = new LinkedHashMap<>();
	private final Set<String> confirmedDisconnected = new LinkedHashSet<>();
	private String leader = "";
	private String acceptedInviter = "";
	private boolean known;
	private boolean allInviteEnabled;
	private long offlineRevision;

	public record Member(String username, boolean leader, Boolean online) {
		public Member(String username, boolean leader) { this(username, leader, null); }
	}

	public void acceptSystemMessage(String raw, String self) {
		acceptSystemMessage(raw, self, System.currentTimeMillis());
	}

	void acceptSystemMessage(String raw, String self, long now) {
		String message = normalize(raw);
		String localName = username(self).toLowerCase(Locale.ROOT);
		if (confirmsLocalIdentityChange(message)) {
			// The old nickname must not become a different leader when its self alias disappears.
			// Retain membership until a fresh roster confirms it; this is not a departure.
			leader = "";
			acceptedInviter = "";
			known = false;
			return;
		}
		if (ALL_INVITE_ON.matcher(message).matches()) {
			allInviteEnabled = true;
			return;
		}
		if (ALL_INVITE_OFF.matcher(message).matches()) {
			allInviteEnabled = false;
			return;
		}
		if (message.equals("You have left the party!") || message.equals("You are not in a party!")) {
			reset();
			known = true;
			return;
		}
		if (message.equals("You are not the leader of this party!")) {
			// A command rejection disproves local leadership, but does not remove confirmed members.
			leader = "";
			return;
		}
		Matcher presence = DISCONNECT.matcher(message);
		if (presence.matches()) {
			markOffline(presence.group(1), now);
			return;
		}
		presence = RECONNECT.matcher(message);
		if (presence.matches()) {
			markOnline(presence.group(1));
			return;
		}
		presence = FRIEND_ONLINE.matcher(message);
		if (presence.matches()) {
			markOnline(presence.group(1));
			return;
		}
		Matcher match = ACCEPT.matcher(message);
		if (match.matches()) {
			reset();
			acceptedInviter = key(match.group(1));
			rememberMember(match.group(1));
			if (!localName.isEmpty()) rememberMember(self);
			// Members can invite too; acceptance does not establish who leads the party.
			known = true;
			return;
		}
		match = JOIN.matcher(message);
		if (match.matches()) {
			rememberMember(match.group(1));
			markOnline(match.group(1));
			known = true;
			return;
		}
		match = REMOVE.matcher(message);
		if (match.matches()) {
			String removed = key(match.group(1));
			if (removed.equals(localName)) {
				reset();
				known = true;
			} else {
				members.remove(removed);
				memberNames.remove(removed);
				boolean hadDeadline = offlineUntil.remove(removed) != null;
				boolean wasConfirmed = confirmedDisconnected.remove(removed);
				if (hadDeadline || wasConfirmed) offlineRevision++;
				if (leader.equals(removed)) leader = "";
			}
			return;
		}
		match = PROMOTE.matcher(message);
		if (match.matches()) {
			leader = key(match.group(1));
			rememberMember(match.group(1));
			if (!localName.isEmpty()) rememberMember(self);
			known = true;
			return;
		}
		match = DISBAND.matcher(message);
		if (match.matches()) {
			reset();
			known = true;
		}
	}

	/** Only supply a complete, authoritative party menu; partial slot updates are not rosters. */
	public void acceptPartyRoster(List<Member> roster) {
		if (roster == null) return;
		members.clear();
		memberNames.clear();
		leader = "";
		int leaders = 0;
		for (Member member : roster) {
			if (member == null) continue;
			String name = key(username(member.username()));
			if (name.isEmpty()) continue;
			members.add(name);
			memberNames.put(name, username(member.username()));
			if (Boolean.TRUE.equals(member.online())) markOnline(member.username());
			// Hoplite's Offline marker can be a privacy setting. Only a disconnect notice
			// establishes the five-minute removal deadline; a roster cannot invent one.
			if (member.leader()) {
				leader = name;
				leaders++;
			}
		}
		boolean removedOffline = offlineUntil.keySet().removeIf(name -> !members.contains(name));
		boolean removedConfirmed = confirmedDisconnected.removeIf(name -> !members.contains(name));
		if (removedOffline || removedConfirmed) offlineRevision++;
		// Ambiguous menus must never grant permission to run destructive party commands.
		if (leaders != 1) leader = "";
		if (members.isEmpty()) allInviteEnabled = false;
		known = true;
	}

	public String leader() { return leader; }
	/** Identity keys are lowercase; names sent to the backend or shown to players retain server casing. */
	public String displayName(String name) {
		String display = username(name);
		return memberNames.getOrDefault(key(display), display);
	}
	public String acceptedInviter() { return acceptedInviter; }
	public Set<String> members() { return Collections.unmodifiableSet(new LinkedHashSet<>(members)); }
	public List<String> memberNames() { return List.copyOf(memberNames.values()); }
	public boolean known() { return known; }
	public boolean allInviteEnabled() { return allInviteEnabled; }
	public long offlineUntil(String username) { return offlineUntil.getOrDefault(key(username), 0L); }
	public boolean disconnectConfirmed(String username) { return confirmedDisconnected.contains(key(username)); }

	/** A heartbeat after the disconnect repairs missed reconnect chat, without changing the roster. */
	public void observeConnected(String username, long observedAt) {
		String name = key(username);
		Long deadline = offlineUntil.get(name);
		if (deadline != null && observedAt > 0L && observedAt > deadline - OFFLINE_GRACE_MS) markOnline(name);
	}
	long offlineRevision() { return offlineRevision; }

	public boolean canInvite(Set<String> localAliases) {
		if (!known || localAliases == null || Collections.disjoint(members, localAliases)) return false;
		return localAliases.contains(leader) || allInviteEnabled;
	}

	void confirmLocalLeadership(String joinedUsername, Set<String> localAliases, String authenticatedUsername) {
		String joined = key(username(joinedUsername));
		if (!leader.isEmpty() || !acceptedInviter.isEmpty() || joined.isEmpty()
			|| localAliases == null || !localAliases.contains(joined)) return;
		leader = joined;
		rememberMember(joinedUsername);
		String authenticated = key(username(authenticatedUsername));
		if (!authenticated.isEmpty()) rememberMember(authenticatedUsername);
		known = true;
	}

	public void reset() {
		members.clear();
		memberNames.clear();
		offlineUntil.clear();
		confirmedDisconnected.clear();
		offlineRevision++;
		leader = "";
		acceptedInviter = "";
		known = false;
		allInviteEnabled = false;
	}

	public static String normalize(String raw) {
		if (raw == null) return "";
		StringBuilder result = new StringBuilder();
		boolean formatting = false;
		for (int point : raw.codePoints().toArray()) {
			if (formatting) {
				formatting = false;
				continue;
			}
			if (point == '\u00a7') {
				formatting = true;
				continue;
			}
			if (Character.getType(point) != Character.PRIVATE_USE) result.appendCodePoint(point);
		}
		return result.toString().replaceAll("(?U)\\s+", " ").trim();
	}

	static boolean confirmsPartyEnded(String raw) {
		String message = normalize(raw);
		return message.equals("You have left the party!") || message.equals("You are not in a party!")
			|| DISBAND.matcher(message).matches();
	}

	static boolean confirmsDisband(String raw) {
		return DISBAND.matcher(normalize(raw)).matches();
	}

	static boolean confirmsLeaderPromotion(String raw) {
		return PROMOTE.matcher(normalize(raw)).matches();
	}

	static boolean confirmsLocalIdentityChange(String raw) {
		String message = normalize(raw);
		return message.equals("You are now nicked. Hover over this message for details.")
			|| message.equals("You are no longer nicked.");
	}

	static String promotedLeader(String raw) {
		Matcher match = PROMOTE.matcher(normalize(raw));
		return match.matches() ? key(match.group(1)) : "";
	}

	static String joinedMember(String raw) {
		Matcher match = JOIN.matcher(normalize(raw));
		return match.matches() ? key(match.group(1)) : "";
	}

	static String invitedPlayer(String raw) {
		Matcher match = INVITED.matcher(normalize(raw));
		if (!match.matches()) return "";
		return key(match.group(1) != null ? match.group(1) : match.group(2));
	}

	static String removedMember(String raw) {
		Matcher match = REMOVE.matcher(normalize(raw));
		return match.matches() ? key(match.group(1)) : "";
	}

	/** Commands whose success can change party membership or ownership without a reliable chat acknowledgement. */
	static boolean requiresRosterVerification(String rawCommand) {
		String command = rawCommand == null ? "" : rawCommand.trim().toLowerCase(Locale.ROOT);
		if (command.startsWith("/")) command = command.substring(1);
		String[] parts = command.split("\\s+");
		if (parts.length < 2 || !(parts[0].equals("party") || parts[0].equals("p"))) return false;
		return switch (parts[1]) {
			case "accept", "join", "kick", "remove", "leave", "disband", "promote", "transfer" -> true;
			default -> false;
		};
	}

	public static String username(String headName) {
		String name = normalize(headName).replaceFirst("(?i)\\s*\\(Nicked\\)$", "").trim();
		name = name.replaceFirst("^(?:\\[[^\\]]+\\]\\s*)+", "");
		return name.matches("[A-Za-z0-9_]{1,16}") ? name : "";
	}

	private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

	private void rememberMember(String rawName) {
		String display = username(rawName);
		String name = key(display);
		if (name.isEmpty()) return;
		members.add(name);
		memberNames.put(name, display);
	}

	private void markOffline(String rawName, long now) {
		String name = key(username(rawName));
		if (name.isEmpty()) return;
		rememberMember(rawName);
		boolean changed = confirmedDisconnected.add(name);
		long deadline = now + OFFLINE_GRACE_MS;
		Long previous = offlineUntil.put(name, deadline);
		changed |= previous == null || previous != deadline;
		if (changed) offlineRevision++;
	}

	private void markOnline(String rawName) {
		String name = key(username(rawName));
		if (name.isEmpty()) return;
		boolean hadDeadline = offlineUntil.remove(name) != null;
		boolean wasConfirmed = confirmedDisconnected.remove(name);
		if (hadDeadline || wasConfirmed) offlineRevision++;
	}
}
