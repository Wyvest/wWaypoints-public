package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;

/** Local-only dev command tree, absent unless explicitly enabled by launch tooling. */
public final class DeveloperCommandRegistrar {
	private DeveloperCommandRegistrar() { }

	public static <S> void register(CommandDispatcher<S> dispatcher, Consumer<String> feedback) {
		if (!DeveloperPreviewState.enabled()) return;
		dispatcher.register(LiteralArgumentBuilder.<S>literal("dev")
			.executes(ctx -> help(feedback))
			.then(celebrations())
			.then(trialPreview())
			.then(LiteralArgumentBuilder.<S>literal("sharing")
				.then(LiteralArgumentBuilder.<S>literal("exhausted").executes(ctx -> openCreditPreview(true)))
				.then(LiteralArgumentBuilder.<S>literal("default").executes(ctx -> openCreditPreview(false))))
			.then(LiteralArgumentBuilder.<S>literal("free")
				.executes(ctx -> help(feedback))
				.then(LiteralArgumentBuilder.<S>literal("off").executes(ctx -> {
					DeveloperPreviewState.setFreeUntil(null);
					feedback.accept("Free-party preview disabled.");
					return 1;
				}))
				.then(LiteralArgumentBuilder.<S>literal("until")
					.then(RequiredArgumentBuilder.<S, String>argument("date", StringArgumentType.word())
						.executes(ctx -> {
							try {
								LocalDate date = LocalDate.parse(StringArgumentType.getString(ctx, "date"));
								DeveloperPreviewState.setFreeUntil(date);
								feedback.accept("Preview enabled until " + date + ". Open Power this party to inspect it. No access is granted.");
								return 1;
							} catch (DateTimeParseException exception) {
								feedback.accept("Use a valid date: /dev free until YYYY-MM-DD (for example 2026-10-31).");
								return 0;
							}
						})))));
	}

	private static int help(Consumer<String> feedback) {
		feedback.accept("Sharing popup previews: /dev sharing exhausted | default. Presentation only; no credits or membership change.");
		feedback.accept("Patreon button preview: /dev trial on | off | reset. Presentation only; no entitlement or trial is granted.");
		feedback.accept("Celebration demos: /dev celebration [swirl|aurora|constellation|arc|current|comets]. Press Continue to play; keys 1–6 switch demos.");
		feedback.accept("Developer previews: /dev free until YYYY-MM-DD | /dev free off. Current date: "
			+ (DeveloperPreviewState.freeUntil() == null ? "off" : DeveloperPreviewState.freeUntil())
			+ ". Session-only; no free access is granted.");
		return 1;
	}

	private static <S> LiteralArgumentBuilder<S> celebrations() {
		var command = LiteralArgumentBuilder.<S>literal("celebration")
			.executes(ctx -> openCelebration(0));
		String[] names = {"swirl", "aurora", "constellation", "arc", "current", "comets"};
		for (int i = 0; i < names.length; i++) {
			final int variant = i;
			command.then(LiteralArgumentBuilder.<S>literal(names[i]).executes(ctx -> openCelebration(variant)));
		}
		return command;
	}

	private static <S> LiteralArgumentBuilder<S> trialPreview() {
		var command = LiteralArgumentBuilder.<S>literal("trial");
		for (String value : new String[]{"on", "off", "reset"}) {
			command.then(LiteralArgumentBuilder.<S>literal(value).executes(ctx -> {
				DeveloperPreviewState.setTrialPreview(value.equals("reset") ? null : value.equals("on"));
				return 1;
			}));
		}
		return command;
	}

	private static int openCelebration(int variant) {
		return openNextTick(() -> com.wwaypoints.client.screen.MembershipCelebrationScreen.openDemo(variant));
	}

	private static int openCreditPreview(boolean exhausted) {
		return openNextTick(() -> com.wwaypoints.client.screen.MembershipOfferScreen.openCreditPreview(exhausted));
	}

	private static int openNextTick(Runnable open) {
		// Chat closes synchronously after command dispatch; open on the next client task.
		//? if >=1.21.2
		net.minecraft.client.Minecraft.getInstance().schedule(open);
		//? if <1.21.2
		//net.minecraft.client.Minecraft.getInstance().tell(open);
		return 1;
	}
}
