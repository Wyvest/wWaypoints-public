package com.wwaypoints.client.hoplite;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;

/** Correlates suppressed paged list commands with their exact Hoplite chat response. */
final class HopliteChatListScan {
	private static HopliteChatListParser parser;
	private static final HopliteChatCommandErrors COMMAND_ERRORS = new HopliteChatCommandErrors();
	private static Runnable done;
	private static long deadline;
	private static boolean resumePartyAfterFriends;

	private HopliteChatListScan() { }

	static boolean startFriends(Runnable callback) {
		if (parser != null && parser.kind() == HopliteChatListParser.Kind.PARTY) {
			finish(false, false);
			resumePartyAfterFriends = true;
		}
		return start(HopliteChatListParser.Kind.FRIENDS, callback);
	}

	static boolean startParty() {
		return start(HopliteChatListParser.Kind.PARTY, null);
	}

	private static boolean start(HopliteChatListParser.Kind kind, Runnable callback) {
		Minecraft mc = Minecraft.getInstance();
		if (parser != null || !HoplitePartyIntegration.active() || mc.getConnection() == null) return false;
		parser = new HopliteChatListParser(kind);
		done = callback;
		deadline = System.currentTimeMillis() + 5_000;
		sendCurrentPage(mc);
		return true;
	}

	static void outgoingCommand() {
		// A player's intervening command owns any subsequent generic error heading.
		COMMAND_ERRORS.cancel();
	}

	static boolean system(Component message) {
		HopliteChatListParser current = parser;
		if (current == null) return false;
		String text = HoplitePartyState.normalize(message.getString());
		if (COMMAND_ERRORS.accept(text, hasTranslation(message, "command.unknown.command"),
			hasTranslation(message, "command.context.here"))) {
			if (COMMAND_ERRORS.failed()) finish(false, true);
			return true;
		}
		if (current.kind() == HopliteChatListParser.Kind.PARTY && text.equals("You are not in a party!")) {
			HoplitePartyIntegration.roster(List.of());
			finish(true, true);
			return true;
		}
		if (!current.accept(text)) return false;
		if (!current.pageFinished()) return true;
		if (current.complete()) {
			if (current.kind() == HopliteChatListParser.Kind.FRIENDS) {
				HoplitePartyIntegration.observeFriends(current.onlineFriends(), true);
			} else {
				HoplitePartyIntegration.roster(current.partyMembers());
			}
			finish(true, true);
			return true;
		}
		if (!current.hasNextPage()) {
			finish(false, true);
			return true;
		}
		current.nextPage();
		deadline = System.currentTimeMillis() + 5_000;
		sendCurrentPage(Minecraft.getInstance());
		return true;
	}

	static void tick(Minecraft mc) {
		if (parser != null && !HoplitePartyIntegration.active()) finish(false, false);
		else if (parser != null && System.currentTimeMillis() >= deadline) finish(false, true);
	}

	static void cancel() { finish(false, false); }
	static void cancelParty() {
		resumePartyAfterFriends = false;
		if (parser != null && parser.kind() == HopliteChatListParser.Kind.PARTY) finish(false, false);
	}

	private static void sendCurrentPage(Minecraft mc) {
		if (parser == null || mc.getConnection() == null) return;
		String command = (parser.kind() == HopliteChatListParser.Kind.FRIENDS ? "fl " : "pl ") + parser.requestedPage();
		mc.getConnection().sendCommand(command);
		// The outgoing packet observer runs synchronously, so arm after it observes our command.
		COMMAND_ERRORS.expect(command);
	}

	private static boolean hasTranslation(Component message, String key) {
		if (message.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key)) return true;
		return message.getSiblings().stream().anyMatch(sibling -> hasTranslation(sibling, key));
	}

	private static void finish(boolean successful, boolean notifyParty) {
		if (parser == null) return;
		boolean party = parser.kind() == HopliteChatListParser.Kind.PARTY;
		boolean restartParty = resumePartyAfterFriends && parser.kind() == HopliteChatListParser.Kind.FRIENDS;
		Runnable callback = done;
		parser = null;
		COMMAND_ERRORS.cancel();
		done = null;
		if (restartParty) resumePartyAfterFriends = false;
		if (callback != null) Minecraft.getInstance().execute(callback);
		if (party && notifyParty) HoplitePartyIntegration.partyScanFinished(successful);
		if (restartParty) startParty();
	}
}
