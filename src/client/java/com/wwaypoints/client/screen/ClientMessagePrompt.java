package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.ClientMessage;
import com.wwaypoints.client.sharing.ClientMessageService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;

/**
 * Decides when an operator message is put in front of the player.
 *
 * Shown on the between-sessions screens: the title screen, the server list and
 * the world list. Those cover both cases the feature is for, a player launching
 * the game and a player returning from a world, without interrupting active
 * play, which a popup over a world would.
 *
 * The server list matters as much as the title screen. Leaving a server lands on
 * it, not on the title screen, so restricting this to TitleScreen meant a player
 * who disconnected and looked for their message saw nothing until they pressed
 * Back twice.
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
		// The stream is how the backend reaches a client in a menu; without this
		// the socket would only exist while playing and nothing would arrive.
		ClientMessageService service = ClientMessageService.get();
		service.tickMenuStream(client);
		service.menuTick(client);
		if (showing || client.level != null) return;
		long now = System.currentTimeMillis();
		if (now < nextAttemptAt) return;
		nextAttemptAt = now + RETRY_MS;
		Screen parent = com.wwaypoints.client.compat.ClientScreenCompat.screen(client);
		// Not over options, realms or a settings screen: those steal a click from
		// somebody part-way through something, and the message keeps until they
		// return to a menu that is genuinely between sessions.
		if (!betweenSessions(parent)) return;
		ClientMessage message = service.next();
		if (message == null) return;
		showing = true;
		ScreenPopupHost.open(parent, new ClientMessageScreen(parent, message, () -> showing = false));
	}

	private static boolean betweenSessions(Screen screen) {
		return screen instanceof TitleScreen
			|| screen instanceof JoinMultiplayerScreen
			|| screen instanceof SelectWorldScreen;
	}

	/** Forget any in-flight prompt, so a disconnect cannot leave this latched. */
	public static void reset() {
		showing = false;
		nextAttemptAt = 0L;
	}
}
