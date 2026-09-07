package com.wwaypoints.client.hoplite;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the paged plain-chat lists provided by Hoplite. */
final class HopliteChatListParser {
	private static final Pattern FRIEND_HEADER = Pattern.compile("^Friend List \\((\\d+)/(\\d+) Online\\)$");
	private static final Pattern PARTY_HEADER = Pattern.compile("^Party Members \\((\\d+)/(\\d+) Online\\)$");
	private static final Pattern ENTRY = Pattern.compile("^(.+?)((?: \\([^()]+\\))+)$");
	private static final Pattern PAGE = Pattern.compile("(?:^|\\| )Page(?: \\(|: )(\\d+)/(\\d+)\\)?(?: \\||$)");

	enum Kind { FRIENDS, PARTY }

	private final Kind kind;
	private final Set<String> onlineFriends = new LinkedHashSet<>();
	private final Map<String, HoplitePartyState.Member> partyMembers = new LinkedHashMap<>();
	private int requestedPage = 1;
	private int onlineCount = -1;
	private int totalCount = -1;
	private int totalPages = -1;
	private boolean readingPage;
	private boolean pageFinished;

	HopliteChatListParser(Kind kind) {
		this.kind = kind;
	}

	Kind kind() { return kind; }
	int requestedPage() { return requestedPage; }
	boolean pageFinished() { return pageFinished; }

	boolean accept(String raw) {
		String text = HoplitePartyState.normalize(raw);
		Matcher header = (kind == Kind.FRIENDS ? FRIEND_HEADER : PARTY_HEADER).matcher(text);
		if (header.matches()) {
			onlineCount = Integer.parseInt(header.group(1));
			totalCount = Integer.parseInt(header.group(2));
			readingPage = true;
			pageFinished = false;
			return true;
		}
		if (!readingPage) return false;
		Matcher page = PAGE.matcher(text);
		if (page.find() && Integer.parseInt(page.group(1)) == requestedPage) {
			totalPages = Integer.parseInt(page.group(2));
			readingPage = false;
			pageFinished = true;
			return true;
		}

		Matcher entry = ENTRY.matcher(text);
		if (entry.matches()) {
			String username = HoplitePartyState.username(entry.group(1));
			if (username.isEmpty()) return false;
			String statuses = entry.group(2);
			String key = username.toLowerCase(Locale.ROOT);
			if (kind == Kind.FRIENDS) {
				// Hoplite uses activity text such as "In a Duels Lobby" for online friends.
				if (!statuses.contains("(Offline)")) onlineFriends.add(key);
			} else {
				// Hoplite privacy can label a connected player Offline. Membership and leadership
				// remain authoritative here; wWaypoints backend presence owns live availability.
				partyMembers.put(key, new HoplitePartyState.Member(username, statuses.contains("(Leader)"),
					!statuses.contains("(Offline)")));
			}
			return true;
		}
		if (kind == Kind.PARTY) {
			// Hoplite omits status markers from an online member's own row. Keep that
			// bare username in the authoritative roster instead of replacing the live
			// join event with an owner-only snapshot.
			String username = HoplitePartyState.username(text);
			if (!username.isEmpty()) {
				String key = username.toLowerCase(Locale.ROOT);
				partyMembers.put(key, new HoplitePartyState.Member(username, false));
				return true;
			}
		}

		return false;
	}

	boolean complete() {
		if (!pageFinished || totalPages < 1) return false;
		int collected = kind == Kind.FRIENDS ? onlineFriends.size() : partyMembers.size();
		int expected = kind == Kind.FRIENDS ? onlineCount : totalCount;
		return collected >= Math.max(0, expected);
	}

	boolean hasNextPage() { return pageFinished && requestedPage < totalPages; }

	void nextPage() {
		requestedPage++;
		pageFinished = false;
		readingPage = false;
	}

	Set<String> onlineFriends() { return Set.copyOf(onlineFriends); }
	List<HoplitePartyState.Member> partyMembers() { return new ArrayList<>(partyMembers.values()); }
}
