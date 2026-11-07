package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

/** The single local dev entry point, absent from normal client launches. */
public final class DeveloperCommandRegistrar {
	private DeveloperCommandRegistrar() { }

	public static <S> void register(CommandDispatcher<S> dispatcher, Runnable openSettings) {
		if (!DeveloperPreviewState.enabled()) return;
		dispatcher.register(LiteralArgumentBuilder.<S>literal("dev")
			.requires(source -> DeveloperPreviewState.enabled())
			.then(TemplatePreviewDevCommands.<S>branch())
			.executes(ctx -> {
				openSettings.run();
				return 1;
			}));
	}
}
