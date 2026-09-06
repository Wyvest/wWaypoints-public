package com.wwaypoints.client.diagnostics;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=1.20.5
import net.minecraft.core.component.DataComponents;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ArrayBlockingQueue;

/** Opt-in, local protocol discovery. Never sends commands or suppresses server messages. */
public final class HopliteCapture {
	private static final boolean ENABLED = Boolean.getBoolean("wwaypoints.hopliteCapture");
	private static final Gson JSON = new Gson();
	private static final ArrayBlockingQueue<String> QUEUE = new ArrayBlockingQueue<>(4096);
	private static final Map<String, String> LAST = new HashMap<>();
	private static boolean started;
	private static long nextSnapshot;
	private static long dropped;
	private HopliteCapture() { }

	private static boolean active() {
		if (!ENABLED) return false;
		var server = Minecraft.getInstance().getCurrentServer();
		if (server == null) return false;
		String host = server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
		return host.equals("hoplite.gg") || host.endsWith(".hoplite.gg");
	}

	public static void command(String command) {
		if (!active() || command == null) return;
		String root = command.split(" ", 2)[0].toLowerCase(Locale.ROOT);
		boolean relevant = java.util.Set.of("party", "p", "friends", "friend", "f").contains(root);
		record("command", relevant ? command : root + " [arguments omitted]");
	}

	public static void chat(Component message) {
		if (!active() || message == null) return;
		JsonObject data = new JsonObject();
		data.addProperty("text", message.getString());
		data.addProperty("component", message.toString());
		record("chat", data);
	}

	public static void tick(Minecraft client) {
		if (!active()) { LAST.clear(); return; }
		long now = System.currentTimeMillis();
		if (now < nextSnapshot) return;
		nextSnapshot = now + 250;
		JsonObject context = new JsonObject();
		context.addProperty("server", client.getCurrentServer().ip);
		context.addProperty("account", client.getUser().getName());
		context.addProperty("dimension", client.level == null ? "" : client.level.dimension().toString());
		changed("context", context);
		JsonObject screen = new JsonObject();
		screen.addProperty("class", com.wwaypoints.client.compat.ClientScreenCompat.screen(client) == null ? "" : com.wwaypoints.client.compat.ClientScreenCompat.screen(client).getClass().getName());
		screen.addProperty("title", com.wwaypoints.client.compat.ClientScreenCompat.screen(client) == null ? "" : com.wwaypoints.client.compat.ClientScreenCompat.screen(client).getTitle().getString());
		if (com.wwaypoints.client.compat.ClientScreenCompat.screen(client) instanceof AbstractContainerScreen<?> container) {
			JsonArray slots = new JsonArray();
			for (var slot : container.getMenu().slots) {
				var item = slot.getItem();
				if (item.isEmpty()) continue;
				JsonObject entry = new JsonObject();
				entry.addProperty("slot", slot.index);
				entry.addProperty("item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
				entry.addProperty("name", item.getHoverName().getString());
				entry.addProperty("count", item.getCount());
				//? if >=1.20.5 {
				var lore = item.get(DataComponents.LORE);
				if (lore != null) {
					JsonArray lines = new JsonArray();
					for (Component line : lore.lines()) lines.add(line.getString());
					entry.add("lore", lines);
				}
				//?} else {
				/*if (item.getTag() != null) entry.addProperty("tag", item.getTag().toString());
				*///?}
				slots.add(entry);
			}
			screen.add("slots", slots);
		}
		changed("screen", screen);
		if (client.getConnection() != null) {
			JsonArray players = new JsonArray();
			for (var player : client.getConnection().getOnlinePlayers()) {
				JsonObject entry = new JsonObject();
				entry.addProperty("profile", player.getProfile().toString());
				entry.addProperty("display", player.getTabListDisplayName() == null ? "" : player.getTabListDisplayName().getString());
				players.add(entry);
			}
			changed("tab_list", players);
		}
	}

	private static void changed(String kind, Object data) {
		String value = JSON.toJson(data);
		if (!value.equals(LAST.put(kind, value))) record(kind, data);
	}

	private static synchronized void record(String kind, Object data) {
		if (!started) {
			started = true;
			Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("logs/hoplite-capture-" + System.currentTimeMillis() + ".jsonl");
			Thread writer = new Thread(() -> write(file), "wwaypoints-hoplite-capture");
			writer.setDaemon(true);
			writer.start();
		}
		JsonObject event = new JsonObject();
		event.addProperty("time", Instant.now().toString());
		event.addProperty("type", kind);
		event.addProperty("droppedEvents", dropped);
		event.add("data", JSON.toJsonTree(data));
		if (!QUEUE.offer(JSON.toJson(event))) dropped++;
	}

	private static void write(Path file) {
		try {
			Files.createDirectories(file.getParent());
			try (var out = Files.newBufferedWriter(file, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW)) {
				while (true) {
					out.write(QUEUE.take());
					out.newLine();
					out.flush();
				}
			}
		} catch (Exception error) {
			com.wwaypoints.WaypointsMod.LOGGER.warn("Hoplite capture stopped: {}", error.toString());
		}
	}
}
