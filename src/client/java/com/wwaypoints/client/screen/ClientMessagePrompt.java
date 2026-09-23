package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.ClientMessage;
import com.wwaypoints.client.sharing.ClientMessageService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Decides when an operator message is put in front of the player.
 *
 * Only on the title screen. That covers both cases the feature is for: a player
 * launching the game sees it immediately, and a player who was already in a
 * world when the message was sent sees it when they next return to the menu.
 * Interrupting active play was deliberately not chosen; a popup over a world is
 * intrusive and a message that can wait for the menu is not urgent enough to
 * earn that.
 */
public final class ClientMessagePrompt {
	/**
	 * Spacing between attempts to open the popup, so a message that cannot be
	 * shown right now is retried calmly rather than every tick.
	 */
	private static final long RETRY_MS = 1_000L;

	private static long nextAttemptAt;
	private static boolean showing;

	private ClientMessagePrompt() { }

	public static void tick(Minecraft client) {
		if (client == null) return;
		ClientMessageService service = ClientMessageService.get();
		service.menuTick(client);
		if (showing || client.level != null) return;
		long now = System.currentTimeMillis();
		if (now < nextAttemptAt) return;
		nextAttemptAt = now + RETRY_MS;
		// Only over the title screen itself. Opening over an options or realms
		// screen would steal a click from somebody who is part-way through
		// something, and the message will still be waiting when they come back.
		if (!(com.wwaypoints.client.compat.ClientScreenCompat.screen(client) instanceof TitleScreen parent)) return;
		ClientMessage message = service.next();
		if (message == null) return;
		showing = true;
		ScreenPopupHost.open(parent, new ClientMessageScreen(parent, message, () -> showing = false));
	}

	/** Forget any in-flight prompt, so a disconnect cannot leave this latched. */
	public static void reset() {
		showing = false;
		nextAttemptAt = 0L;
	}
}
