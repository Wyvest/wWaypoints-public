package com.wwaypoints.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public final class ChatWaypointIntegration {
	public static final String ADD_COMMAND = "wwp_add";

	@FunctionalInterface
	public interface CreateFromCoordinates {
		void open(int x, Integer y, int z, boolean yAsHint);
	}

	@FunctionalInterface
	public interface SupplyDropCreator {
		void create(int x, int z);
	}

	private ChatWaypointIntegration() {
	}

	public static void register(Supplier<ModConfig> config, CreateFromCoordinates createFromCoordinates, SupplyDropCreator supplyDropCreator) {
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> true);

		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
			String raw = command != null ? command.trim() : "";
			if (raw.startsWith("/")) {
				raw = raw.substring(1);
			}
			if (!raw.startsWith(ADD_COMMAND)) {
				return true;
			}
			String args = raw.substring(ADD_COMMAND.length()).trim();
			ChatCoordinateService.Coordinates coords = ChatCoordinateService.find(args);
			if (coords == null) {
				return true;
			}
			createFromCoordinates.open(coords.x(), coords.y(), coords.z(), coords.y() == null);
			return false;
		});

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> handleIncomingMessage(message, false, config.get(), supplyDropCreator));
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> handleIncomingMessage(message, overlay, config.get(), supplyDropCreator));
	}

	public static boolean handleIncomingMessage(Component message, boolean overlayMessage, ModConfig config, SupplyDropCreator supplyDropCreator) {
		if (message == null || overlayMessage) {
			return true;
		}
		String plain = message.getString().trim();
		ChatCoordinateService.Coordinates coords = ChatCoordinateService.find(plain);
		boolean autoSupply = config != null && config.hopliteEnabled && config.hopliteAutoSupplyDropWaypoints;
		if (autoSupply && coords != null && !plain.isBlank() && plain.toLowerCase(java.util.Locale.ROOT).contains("supply drop")) {
			supplyDropCreator.create(coords.x(), coords.z());
		}
		return true;
	}

	public static Component withClickableCoords(Component message) {
		return ChatCoordinateService.withClickableCoordinates(message, ADD_COMMAND);
	}
}
