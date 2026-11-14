package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;

/** Copy for an authoritative hosting-loss event; never derives a reason from an absent folder. */
public record SharedFolderLocalNotice(String folderName, String ownerName, Reason reason, boolean owner, String administratorReason) {
	public enum Reason { MEMBER_ACCESS_ENDED, TRIAL_ENDED, ADMIN_DISABLED, UNKNOWN }

	public SharedFolderLocalNotice {
		folderName = text(folderName, "Shared folder", 100);
		ownerName = text(ownerName, "The owner", 40);
		reason = reason == null ? Reason.UNKNOWN : reason;
		administratorReason = text(administratorReason, "", 180);
	}

	private static String text(String value, String fallback, int limit) {
		if (value == null || value.isBlank()) return fallback;
		String clean = value.replaceAll("[\\p{Cntrl}\\p{Cf}]", " ").strip();
		return clean.isBlank() ? fallback : clean.substring(0, Math.min(clean.length(), limit));
	}

	public String title() { return "Shared folder is now local"; }

	public String reasonTitle() {
		return switch (reason) {
			case MEMBER_ACCESS_ENDED -> "Sharing membership ended";
			case TRIAL_ENDED -> "Free trial expired";
			case ADMIN_DISABLED -> "Shared-folder hosting was turned off";
			case UNKNOWN -> "Shared-folder hosting is unavailable";
		};
	}

	public List<String> paragraphs() {
		List<String> paragraphs = new ArrayList<>();
		paragraphs.add(switch (reason) {
			case MEMBER_ACCESS_ENDED -> owner ? "Your paid Patreon Sharing access has ended."
				: ownerName + " no longer has paid Patreon Sharing access to host this folder.";
			case TRIAL_ENDED -> "The free trial for shared folders has expired.";
			case ADMIN_DISABLED -> "The administrator has stopped shared-folder hosting.";
			case UNKNOWN -> "The hosting service did not provide a reason. This is not a confirmed membership or trial expiry.";
		});
		if (reason == Reason.ADMIN_DISABLED && !administratorReason.isBlank()) paragraphs.add("Reason: " + administratorReason);
		paragraphs.add("This device keeps the last synced copy of \"" + folderName + "\". You can edit it locally; changes no longer sync with other players.");
		paragraphs.add(switch (reason) {
			case MEMBER_ACCESS_ENDED, TRIAL_ENDED -> owner
				? "To host again, connect an active Patreon Sharing membership, then share this local folder again when hosting is available and you have a free slot."
				: "The owner can host it again after restoring Sharing access. You will need a new invitation; this local copy will not reconnect automatically.";
			case ADMIN_DISABLED -> "Patreon sign-in does not override this restriction. This copy will not reconnect automatically when hosting is allowed again.";
			case UNKNOWN -> "Check sharing access before hosting this local copy again. It will not reconnect automatically.";
		});
		return List.copyOf(paragraphs);
	}

	public boolean showAccessAction() {
		return owner && (reason == Reason.MEMBER_ACCESS_ENDED || reason == Reason.TRIAL_ENDED);
	}
}
