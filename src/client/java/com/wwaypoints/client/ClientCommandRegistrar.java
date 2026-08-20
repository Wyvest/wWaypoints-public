package com.wwaypoints.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
//? if >=1.20.4
import dev.architectury.event.events.client.ClientCommandRegistrationEvent;
//? if <1.20.4 && fabric
//import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
//? if >=1.20.4
import static dev.architectury.event.events.client.ClientCommandRegistrationEvent.argument;
//? if >=1.20.4
import static dev.architectury.event.events.client.ClientCommandRegistrationEvent.literal;
//? if <1.20.4 && fabric
//import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
//? if <1.20.4 && fabric
//import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public final class ClientCommandRegistrar {
	@FunctionalInterface
	public interface ChatWaypointOpener {
		void open(int x, Integer y, int z, boolean yAsHint);
	}

	@FunctionalInterface
	public interface AutoPickTestCreator {
		boolean create(Minecraft client);
	}

	private ClientCommandRegistrar() {
	}

	public static void register(ChatWaypointOpener chatWaypointOpener, AutoPickTestCreator autoPickTestCreator) {
		//? if <1.20.4 && neoforge
		//if (true) return;
		//? if >=1.20.4 || fabric {
		//? if >=1.20.4 {
		ClientCommandRegistrationEvent.EVENT.register((dispatcher, registryAccess) -> {
		//?} else {
		/*ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
		*///?}
			var addRoot = literal(ChatWaypointIntegration.ADD_COMMAND);

			addRoot = addRoot.then(literal("autopick")
				.executes(ctx -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null || mc.player == null) {
						return 0;
					}
					if (!autoPickTestCreator.create(mc)) {
						return 0;
					}
					com.wwaypoints.client.compat.ClientMessageCompat.overlay(mc, Component.literal("wWaypoints: Created AutoPick test waypoint."));
					return 1;
				})
			);

			addRoot = addRoot.then(argument("x", IntegerArgumentType.integer())
				.then(argument("z", IntegerArgumentType.integer())
					.executes(ctx -> {
						int x = IntegerArgumentType.getInteger(ctx, "x");
						int z = IntegerArgumentType.getInteger(ctx, "z");
						Minecraft mc = Minecraft.getInstance();
						if (mc.level == null || mc.player == null) {
							return 0;
						}
						chatWaypointOpener.open(x, null, z, true);
						return 1;
					})
				)
				.then(argument("y", IntegerArgumentType.integer())
					.then(argument("z", IntegerArgumentType.integer())
						.executes(ctx -> {
							int x = IntegerArgumentType.getInteger(ctx, "x");
							int y = IntegerArgumentType.getInteger(ctx, "y");
							int z = IntegerArgumentType.getInteger(ctx, "z");
							chatWaypointOpener.open(x, y, z, false);
							return 1;
						})
					)
				)
			);

			var addNode = dispatcher.register(addRoot);
			dispatcher.register(literal("add_add").redirect(addNode));

			dispatcher.register(literal("coords")
				.executes(ctx -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null || mc.player == null) {
						return 0;
					}
					BlockPos pos = mc.player.blockPosition();
					mc.player.connection.sendChat(pos.getX() + " " + pos.getY() + " " + pos.getZ());
					return 1;
				})
				.then(argument("player", StringArgumentType.word())
					.suggests((ctx, builder) -> {
						Minecraft mc = Minecraft.getInstance();
						if (mc != null && mc.getConnection() != null) {
							java.util.ArrayList<String> names = new java.util.ArrayList<>();
							for (var info : mc.getConnection().getOnlinePlayers()) {
								if (info == null || info.getProfile() == null) continue;
								String name = info.getProfile().getName();
								if (name != null && !name.isBlank()) {
									names.add(name);
								}
							}
							names.sort(String.CASE_INSENSITIVE_ORDER);
							return SharedSuggestionProvider.suggest(names, builder);
						}
						return builder.buildFuture();
					})
					.executes(ctx -> {
						Minecraft mc = Minecraft.getInstance();
						if (mc.level == null || mc.player == null) {
							return 0;
						}
						String player = StringArgumentType.getString(ctx, "player");
						BlockPos pos = mc.player.blockPosition();
						mc.player.connection.sendCommand("msg " + player + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
						return 1;
					})
					.then(argument("rest", StringArgumentType.greedyString())
						.executes(ctx -> {
							if (Minecraft.getInstance().gui != null && Minecraft.getInstance().gui.getChat() != null) {
								com.wwaypoints.client.compat.ClientMessageCompat.chat(Minecraft.getInstance(), Component.literal("Usage: /coords or /coords <player>"));
							}
							return 0;
						})
					)
				)
			);
		});
		//?}
	}
}
