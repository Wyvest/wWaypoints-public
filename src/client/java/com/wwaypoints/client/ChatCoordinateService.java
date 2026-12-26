package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.wwaypoints.client.compat.ChatCompat;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;

public final class ChatCoordinateService {
	private static final Pattern XYZ_ONLY = Pattern.compile("^\\s*([+-]?\\d+)\\s+([+-]?\\d+)\\s+([+-]?\\d+)\\s*$");
	private static final String LABEL_NUMBER = "([+-]?(?:\\d+(?:\\.\\d+)*|\\.\\d+))";
	private static final Pattern LABEL_X = Pattern.compile("(?i)\\bx\\s*[:=]\\s*" + LABEL_NUMBER);
	private static final Pattern LABEL_Y = Pattern.compile("(?i)\\by\\s*[:=]\\s*" + LABEL_NUMBER);
	private static final Pattern LABEL_Z = Pattern.compile("(?i)\\bz\\s*[:=]\\s*" + LABEL_NUMBER);
	private static final Pattern TRIPLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");
	private static final Pattern DOUBLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");
	/** Whole numbers leading up to a decimal, then the decimal and every number listed after it. */
	private static final Pattern DECIMAL_LIST = Pattern.compile(
		"((?:[+-]?\\d++[ ,/|;]++)*+)"
			+ "([+-]?(?:\\d++(?:\\.\\d++)++|(?<![^\\s(\\[,/|;:=+-])\\.\\d++)(?:[ ,/|;]++[+-]?(?:\\d*\\.)?\\d++)*+)");
	private static final Pattern GROUPED_NUMBER = Pattern.compile("(?<!\\d)(?<!\\d,)[+-]?\\d{1,3}(?:,\\d{3})+(?!\\d|,\\d)");

	private ChatCoordinateService() {
	}

	public record Coordinates(int x, Integer y, int z, int start, int end) {
	}

	private record IntMatch(int value, int start, int end) {
	}

	private record StyledRun(String text, Style style) {
	}

	public static Coordinates find(String raw) {
		if (raw == null) {
			return null;
		}
		String text = raw.indexOf('\u00a7') < 0 ? raw : StringDecomposer.getPlainText(FormattedText.of(raw));
		return findInVisibleText(text);
	}

	private static Coordinates findInVisibleText(String text) {
		if (text.isBlank()) {
			return null;
		}
		Matcher xyzOnly = XYZ_ONLY.matcher(text);
		if (xyzOnly.matches()) {
			Integer x = parseInteger(xyzOnly.group(1));
			Integer y = parseInteger(xyzOnly.group(2));
			Integer z = parseInteger(xyzOnly.group(3));
			return x == null || y == null || z == null ? null : new Coordinates(x, y, z, xyzOnly.start(1), xyzOnly.end(3));
		}

		if (hasDecimalLabel(text)) {
			return null;
		}
		IntMatch x = findLabeledInteger(text, LABEL_X);
		IntMatch y = findLabeledInteger(text, LABEL_Y);
		IntMatch z = findLabeledInteger(text, LABEL_Z);
		if (x != null && z != null) {
			int start = Math.min(x.start, z.start);
			int end = Math.max(x.end, z.end);
			Integer yValue = null;
			if (y != null) {
				start = Math.min(start, y.start);
				end = Math.max(end, y.end);
				yValue = y.value;
			}
			return new Coordinates(x.value, yValue, z.value, start, end);
		}

		text = maskDecimalLists(text);
		Matcher triple = TRIPLE_INT.matcher(text);
		if (findTuple(triple, text)) {
			Integer tripleX = parseInteger(triple.group(1));
			Integer tripleY = parseInteger(triple.group(2));
			Integer tripleZ = parseInteger(triple.group(3));
			return tripleX == null || tripleY == null || tripleZ == null
				? null
				: new Coordinates(tripleX, tripleY, tripleZ, triple.start(), triple.end());
		}

		Matcher pair = DOUBLE_INT.matcher(text);
		if (findTuple(pair, text)) {
			Integer pairX = parseInteger(pair.group(1));
			Integer pairZ = parseInteger(pair.group(2));
			return pairX == null || pairZ == null
				? null
				: new Coordinates(pairX, null, pairZ, pair.start(), pair.end());
		}
		return null;
	}

	/**
	 * Hides decimal lists from the whole-number patterns without moving any character, so no tuple can
	 * be made from their parts. A complete whole-number triple before the decimal stays visible.
	 */
	private static String maskDecimalLists(String text) {
		if (text.indexOf('.') < 0) {
			return text;
		}
		StringBuilder masked = null;
		Matcher list = DECIMAL_LIST.matcher(text);
		while (list.find()) {
			if (masked == null) masked = new StringBuilder(text);
			boolean tripleBefore = list.group(1).split("[ ,/|;]+").length >= 3;
			for (int i = tripleBefore ? list.start(2) : list.start(); i < list.end(); i++) masked.setCharAt(i, '#');
		}
		return masked != null ? masked.toString() : text;
	}

	/** Labelled coordinates are taken or refused as a whole. */
	private static boolean hasDecimalLabel(String text) {
		if (text.indexOf('.') < 0) {
			return false;
		}
		Matcher x = LABEL_X.matcher(text);
		Matcher y = LABEL_Y.matcher(text);
		Matcher z = LABEL_Z.matcher(text);
		return x.find() && z.find()
			&& (x.group(1).indexOf('.') >= 0 || z.group(1).indexOf('.') >= 0 || (y.find() && y.group(1).indexOf('.') >= 0));
	}

	private static boolean findTuple(Matcher tuple, String text) {
		if (!tuple.find()) {
			return false;
		}
		Matcher groupedNumber = GROUPED_NUMBER.matcher(text);
		boolean hasGroupedNumber = groupedNumber.find();
		int nextStart;
		do {
			while (hasGroupedNumber && groupedNumber.end() <= tuple.start()) {
				hasGroupedNumber = groupedNumber.find();
			}
			while (hasGroupedNumber && groupedNumber.start() < tuple.end()) {
				if (tuple.start() > groupedNumber.start() || tuple.end() < groupedNumber.end()) {
					break;
				}
				// A bare or enclosed tuple may use compact commas even when it looks like a number.
				if (tuple.start() == groupedNumber.start() && tuple.end() == groupedNumber.end()
					&& !isExplicitTuple(text, tuple.start(), tuple.end())) {
					break;
				}
				hasGroupedNumber = groupedNumber.find();
			}
			if (!hasGroupedNumber || groupedNumber.start() >= tuple.end()) {
				return true;
			}
			nextStart = groupedNumber.end();
		} while (tuple.find(nextStart));
		return false;
	}

	private static boolean isExplicitTuple(String text, int start, int end) {
		String before = text.substring(0, start).stripTrailing();
		String after = text.substring(end).stripLeading();
		return (before.isEmpty() && after.isEmpty())
			|| (before.endsWith("(") && after.startsWith(")"))
			|| (before.endsWith("[") && after.startsWith("]"));
	}

	public static Component withClickableCoordinates(Component message, String command) {
		if (message == null) {
			return null;
		}
		String plain = message.getString();
		if (plain.indexOf('\u00a7') >= 0) {
			plain = StringDecomposer.getPlainText(message);
		}
		Coordinates coordinates = findInVisibleText(plain);
		if (coordinates == null) {
			return message;
		}
		String payload = coordinates.y != null
			? "/" + command + " " + coordinates.x + " " + coordinates.y + " " + coordinates.z
			: "/" + command + " " + coordinates.x + " " + coordinates.z;
		ClickEvent click = ChatCompat.runCommand(payload);
		HoverEvent hover = ChatCompat.showText(Component.literal("Click to create a waypoint (opens menu)"));
		return applyEvents(message, coordinates.start, coordinates.end, click, hover);
	}

	private static Component applyEvents(Component message, int start, int end, ClickEvent click, HoverEvent hover) {
		List<StyledRun> runs = new ArrayList<>();
		message.visit((style, text) -> {
			if (text == null || text.isEmpty()) {
				return Optional.empty();
			}
			if (text.indexOf('\u00a7') >= 0) {
				LegacyRunCollector collector = new LegacyRunCollector(runs, style);
				StringDecomposer.iterateFormatted(text, style, collector);
				collector.flush();
			} else {
				runs.add(new StyledRun(text, style));
			}
			return Optional.empty();
		//? if >=26.4 {
		/*}, Boolean.TRUE, Style.EMPTY);
		*///?} else {
		}, Style.EMPTY);
		//?}

		int cursor = 0;
		MutableComponent output = Component.empty();
		for (StyledRun run : runs) {
			int runStart = cursor;
			int runEnd = cursor + run.text.length();
			if (runEnd <= start || runStart >= end) {
				output.append(Component.literal(run.text).withStyle(run.style));
				cursor = runEnd;
				continue;
			}
			int localStart = Math.max(0, start - runStart);
			int localEnd = Math.min(run.text.length(), end - runStart);
			if (localStart > 0) {
				output.append(Component.literal(run.text.substring(0, localStart)).withStyle(run.style));
			}
			Style highlighted = run.style;
			if (highlighted.getClickEvent() == null) {
				highlighted = highlighted.withClickEvent(click);
			}
			if (highlighted.getHoverEvent() == null) {
				highlighted = highlighted.withHoverEvent(hover);
			}
			output.append(Component.literal(run.text.substring(localStart, localEnd)).withStyle(highlighted));
			if (localEnd < run.text.length()) {
				output.append(Component.literal(run.text.substring(localEnd)).withStyle(run.style));
			}
			cursor = runEnd;
		}
		return output;
	}

	private static final class LegacyRunCollector implements FormattedCharSink {
		private final List<StyledRun> runs;
		private final StringBuilder text = new StringBuilder();
		private Style style;

		private LegacyRunCollector(List<StyledRun> runs, Style style) {
			this.runs = runs;
			this.style = style;
		}

		@Override
		public boolean accept(int index, Style currentStyle, int codePoint) {
			if (!style.equals(currentStyle)) {
				flush();
				style = currentStyle;
			}
			text.appendCodePoint(codePoint);
			return true;
		}

		private void flush() {
			if (!text.isEmpty()) {
				runs.add(new StyledRun(text.toString(), style));
				text.setLength(0);
			}
		}
	}

	private static Integer parseInteger(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			long value = Long.parseLong(raw.trim());
			return value < Integer.MIN_VALUE || value > Integer.MAX_VALUE ? null : (int) value;
		} catch (NumberFormatException ignored) {
			return null;
		}
	}

	private static IntMatch findLabeledInteger(String text, Pattern pattern) {
		Matcher matcher = pattern.matcher(text);
		if (!matcher.find()) {
			return null;
		}
		Integer value = parseInteger(matcher.group(1));
		return value == null ? null : new IntMatch(value, matcher.start(), matcher.end());
	}
}
