package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

/** The single local dev entry point, absent from normal client launches. */
public final class DeveloperCommandRegistrar {
	private DeveloperCommandRegistrar() { }

	public static <S> void register(CommandDispatcher<S> dispatcher, Runnable openSettings) {
		register(dispatcher, openSettings, source -> DeveloperPreviewState.enabled());
	}

	public static <S> void register(CommandDispatcher<S> dispatcher, Runnable openSettings, java.util.function.Predicate<S> enabled) {
		if (!DeveloperPreviewState.enabled()) return;
		dispatcher.register(LiteralArgumentBuilder.<S>literal("dev")
			.requires(enabled)
			.then(TemplatePreviewDevCommands.<S>branch())
			.executes(ctx -> {
				openSettings.run();
				return 1;
			}));
	}
}
