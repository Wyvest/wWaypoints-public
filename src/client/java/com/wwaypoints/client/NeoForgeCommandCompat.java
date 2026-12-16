//? if neoforge && >=26.4 {
/*package com.wwaypoints.client;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.MapCodec;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;

// NeoForge converts client commands to a suggestion tree on login. It rejects
// plain Brigadier predicates and custom suggestion callbacks during that copy.
final class NeoForgeCommandCompat {
	private NeoForgeCommandCompat() {}

	static final PermissionCheck DEV_ENABLED = new PermissionCheck() {
		@Override public boolean check(PermissionSet permissions) {
			return DeveloperPreviewState.enabled();
		}

		@Override public MapCodec<? extends PermissionCheck> codec() {
			return MapCodec.unit(this);
		}
	};

	// The argument itself survives the local tree copy. Query the live player
	// list at completion time, including players who joined after registration.
	static final class PlayerName implements ArgumentType<String> {
		@Override public String parse(StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
			return StringArgumentType.word().parse(reader);
		}

		@Override public <S> CompletableFuture<Suggestions> listSuggestions(
			CommandContext<S> context, SuggestionsBuilder builder
		) {
			return ClientCommandRegistrar.suggestPlayers(builder);
		}
	}
}
*///?}
