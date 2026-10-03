package com.wwaypoints.client.hoplite;

/** Correlates vanilla command failures with the most recent internally sent list command. */
final class HopliteChatCommandErrors {
	private static final String UNKNOWN_COMMAND = "Unknown or incomplete command. See below for error";
	private static final String HERE = "<--[HERE]";
	private String command = "";
	private boolean failed;

	void expect(String command) {
		this.command = command;
		failed = false;
	}

	void cancel() {
		command = "";
		failed = false;
	}

	boolean failed() { return failed; }

	boolean accept(String raw, boolean unknownCommand, boolean commandContext) {
		if (command.isEmpty()) return false;
		String text = HoplitePartyState.normalize(raw);
		boolean heading = unknownCommand || text.equals(UNKNOWN_COMMAND);
		// Some servers send the heading and cursor context in one component.
		if (text.startsWith(UNKNOWN_COMMAND + " ")) text = text.substring(UNKNOWN_COMMAND.length()).trim();
		if (text.startsWith("/")) text = text.substring(1);
		boolean matchesContext = text.equals(command + HERE) || text.equals(command + " " + HERE)
			|| (commandContext && (text.startsWith(command + "<--") || text.startsWith(command + " <--")));
		if (!matchesContext) return heading;
		failed = true;
		return true;
	}
}
