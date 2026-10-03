package com.wwaypoints.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Consumer;

/** Always available, including when the server disables the rest of the mod. */
public final class WUtilityCommandRegistrar {
	private WUtilityCommandRegistrar() {}

	public static <S> void register(CommandDispatcher<S> dispatcher, Consumer<String> feedback) {
		dispatcher.register(LiteralArgumentBuilder.<S>literal("wutility").executes(ctx -> {
			WUtilityRestrictions.statusLines(ServerFeaturePolicy.disabledMask()).forEach(feedback);
			if (ServerFeaturePolicy.developerDisabledMask() != 0) {
				feedback.accept("Local /dev restrictions are included. Reset Dev to clear them.");
			}
			return 1;
		}));
	}
}
