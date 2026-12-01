package com.wwaypoints.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Renders the small subset of Markdown that operator messages may use.
 *
 * Deliberately small. This turns text somebody typed into a dashboard field into
 * a Minecraft component, so it supports the inline emphasis people reach for and
 * nothing that could carry behaviour: no links, no images, no HTML, no click or
 * hover events. Anything unrecognised is shown as the literal characters that
 * were typed, which is the safe direction for a format nobody is validating on
 * the way in.
 *
 * Supported: **bold**, *italic* and _italic_, __underline__, ~~strikethrough~~
 * and `code`, plus #, ## and ### headings at the start of a line. Emphasis
 * nests, so **bold with *italic* inside** works.
 *
 * Minecraft has no larger type to render a heading in, so the levels are
 * distinguished by weight and colour against the muted body text rather than by
 * size: a heading reads as one because it is brighter and bolder than what
 * surrounds it.
 *
 * Adjacent identical markers such as "***" are deliberately not resolved. Real
 * Markdown parsers use several rules to guess what the author meant there; this
 * leaves the inner marker as literal text instead, because showing a character
 * somebody typed is a smaller mistake than guessing their emphasis wrong.
 */
public final class MessageMarkdown {
	private MessageMarkdown() { }

	/** Colour used for inline code, matching the muted text already in use. */
	private static int codeColor() { return UiTheme.textSubtle(); }

	/**
	 * Bounded so a malformed message cannot cost meaningful time on the render
	 * thread. Messages are capped at 1000 characters by the backend anyway.
	 */
	private static final int MAX_LENGTH = 2_000;

	public static Component render(String markdown) {
		if (markdown == null || markdown.isEmpty()) return Component.empty();
		String text = markdown.length() > MAX_LENGTH ? markdown.substring(0, MAX_LENGTH) : markdown;
		MutableComponent result = Component.empty();
		// Headings are a property of a whole line, so the text is split first and
		// inline emphasis is parsed within each line. Newlines are preserved so
		// the caller's own wrapping still sees the author's paragraphs.
		String[] lines = text.split("\n", -1);
		for (int i = 0; i < lines.length; i++) {
			if (i > 0) result.append(Component.literal("\n"));
			renderLine(lines[i], result);
		}
		return result;
	}

	private static void renderLine(String line, MutableComponent out) {
		Heading heading = headingOf(line);
		if (heading == null) {
			parse(line, 0, line.length(), Style.EMPTY, out);
			return;
		}
		parse(line, heading.prefix(), line.length(), heading.style(), out);
	}

	/**
	 * A heading needs the space after its hashes. Without that rule "#1 rule"
	 * and a colour code such as "#ff0000" would both be eaten as headings.
	 */
	private static Heading headingOf(String line) {
		int hashes = 0;
		while (hashes < line.length() && line.charAt(hashes) == '#') hashes++;
		if (hashes == 0 || hashes > 3) return null;
		if (hashes >= line.length() || line.charAt(hashes) != ' ') return null;
		int prefix = hashes + 1;
		return switch (hashes) {
			case 1 -> new Heading(prefix, Style.EMPTY.withBold(true).withUnderlined(true).withColor(UiTheme.text()));
			case 2 -> new Heading(prefix, Style.EMPTY.withBold(true).withColor(UiTheme.text()));
			default -> new Heading(prefix, Style.EMPTY.withBold(true).withColor(UiTheme.textMuted()));
		};
	}

	private record Heading(int prefix, Style style) { }

	private static void parse(String text, int from, int to, Style style, MutableComponent out) {
		StringBuilder literal = new StringBuilder();
		int index = from;
		while (index < to) {
			Marker marker = markerAt(text, index, to);
			if (marker == null) {
				literal.append(text.charAt(index));
				index++;
				continue;
			}
			int closing = indexOf(text, marker.token(), index + marker.token().length(), to);
			if (closing < 0) {
				// An unmatched marker is just text. Swallowing it would silently
				// eat characters the author typed on purpose.
				literal.append(text.charAt(index));
				index++;
				continue;
			}
			flush(literal, style, out);
			int contentFrom = index + marker.token().length();
			if (marker.code()) {
				// Code spans are literal by definition; nothing inside is parsed.
				out.append(Component.literal(text.substring(contentFrom, closing))
					.withStyle(style.withColor(codeColor()).withItalic(false)));
			} else {
				parse(text, contentFrom, closing, marker.apply(style), out);
			}
			index = closing + marker.token().length();
		}
		flush(literal, style, out);
	}

	private static void flush(StringBuilder literal, Style style, MutableComponent out) {
		if (literal.isEmpty()) return;
		out.append(Component.literal(literal.toString()).withStyle(style));
		literal.setLength(0);
	}

	/**
	 * Longest token first: "**" must be tested before "*", and "__" before "_",
	 * or bold would be read as two empty italics.
	 */
	private static Marker markerAt(String text, int index, int to) {
		for (Marker marker : MARKERS) {
			String token = marker.token();
			if (index + token.length() <= to && text.startsWith(token, index)) return marker;
		}
		return null;
	}

	private static int indexOf(String text, String token, int from, int to) {
		int found = text.indexOf(token, from);
		return found >= 0 && found + token.length() <= to ? found : -1;
	}

	private record Marker(String token, ChatFormatting formatting, boolean code) {
		Style apply(Style style) {
			return code ? style : style.applyFormat(formatting);
		}
	}

	private static final Marker[] MARKERS = {
		new Marker("**", ChatFormatting.BOLD, false),
		new Marker("__", ChatFormatting.UNDERLINE, false),
		new Marker("~~", ChatFormatting.STRIKETHROUGH, false),
		new Marker("*", ChatFormatting.ITALIC, false),
		new Marker("_", ChatFormatting.ITALIC, false),
		new Marker("`", null, true),
	};
}
