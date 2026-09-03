package com.wwaypoints.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
//? if fabric
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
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
		//? if fabric {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			registerCommands(dispatcher, chatWaypointOpener, autoPickTestCreator);
		});
		//?}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void registerCommands(
		CommandDispatcher<?> dispatcher,
		ChatWaypointOpener chatWaypointOpener,
		AutoPickTestCreator autoPickTestCreator
	) {
		CommandDispatcher<SharedSuggestionProvider> commands = (CommandDispatcher) dispatcher;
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

			var addNode = commands.register(addRoot);
			commands.register(literal("add_add").redirect(addNode));

			commands.register(literal("coords")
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

			commands.register(literal("wwp_glint")
				.executes(ctx -> {
					showGlintStrength();
					return 1;
				})
				.then(argument("strength", IntegerArgumentType.integer(0, 1000))
					.executes(ctx -> {
						int strength = IntegerArgumentType.getInteger(ctx, "strength");
						SharedFolderGlintTuning.setStrengthPercent(strength);
						showGlintStrength();
						return 1;
					})
				)
			);

			commands.register(literal("wwp_shared_style")
				.executes(ctx -> {
					showSharedFolderStyle();
					return 1;
				})
				.then(argument("style", StringArgumentType.word())
					.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(SharedFolderGlintTuning.styleNames(), builder))
					.executes(ctx -> {
						String styleName = StringArgumentType.getString(ctx, "style");
						var style = SharedFolderGlintTuning.parseStyle(styleName);
						if (style.isEmpty()) {
							showSharedFolderStyleUsage();
							return 0;
						}
						SharedFolderGlintTuning.setStyle(style.get());
						showSharedFolderStyle();
						return 1;
					})
				)
			);
	}

	private static void showGlintStrength() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			com.wwaypoints.client.compat.ClientMessageCompat.chat(
				mc,
				Component.literal("Shared folder glint strength: " + SharedFolderGlintTuning.strengthPercent() + "%")
			);
		}
	}

	private static void showSharedFolderStyle() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			com.wwaypoints.client.compat.ClientMessageCompat.chat(
				mc,
				Component.literal("Shared folder style: " + SharedFolderGlintTuning.style().commandName())
			);
		}
	}

	private static void showSharedFolderStyleUsage() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			com.wwaypoints.client.compat.ClientMessageCompat.chat(
				mc,
				Component.literal("Usage: /wwp_shared_style enchanted|aurora|sparkles")
			);
		}
	}

	private static LiteralArgumentBuilder<SharedSuggestionProvider> literal(String name) {
		return LiteralArgumentBuilder.literal(name);
	}

	private static <T> RequiredArgumentBuilder<SharedSuggestionProvider, T> argument(
		String name,
		ArgumentType<T> type
	) {
		return RequiredArgumentBuilder.argument(name, type);
	}
}
