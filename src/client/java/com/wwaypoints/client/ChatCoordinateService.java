package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.wwaypoints.client.compat.ChatCompat;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public final class ChatCoordinateService {
	private static final Pattern XYZ_ONLY = Pattern.compile("^\\s*([+-]?\\d+)\\s+([+-]?\\d+)\\s+([+-]?\\d+)\\s*$");
	private static final Pattern LABEL_X = Pattern.compile("(?i)\\bx\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern LABEL_Y = Pattern.compile("(?i)\\by\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern LABEL_Z = Pattern.compile("(?i)\\bz\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern TRIPLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");
	private static final Pattern DOUBLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");

	private ChatCoordinateService() {
	}

	public record Coordinates(int x, Integer y, int z, int start, int end) {
	}

	private record IntMatch(int value, int start, int end) {
	}

	private record StyledRun(String text, Style style) {
	}

	public static Coordinates find(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String text = raw.trim().replaceAll("\u00a7.", "");
		Matcher xyzOnly = XYZ_ONLY.matcher(text);
		if (xyzOnly.matches()) {
			Integer x = parseInteger(xyzOnly.group(1));
			Integer y = parseInteger(xyzOnly.group(2));
			Integer z = parseInteger(xyzOnly.group(3));
			return x == null || y == null || z == null ? null : new Coordinates(x, y, z, 0, text.length());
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

		Matcher triple = TRIPLE_INT.matcher(text);
		if (triple.find()) {
			Integer tripleX = parseInteger(triple.group(1));
			Integer tripleY = parseInteger(triple.group(2));
			Integer tripleZ = parseInteger(triple.group(3));
			return tripleX == null || tripleY == null || tripleZ == null
				? null
				: new Coordinates(tripleX, tripleY, tripleZ, triple.start(), triple.end());
		}

		Matcher pair = DOUBLE_INT.matcher(text);
		if (pair.find()) {
			Integer pairX = parseInteger(pair.group(1));
			Integer pairZ = parseInteger(pair.group(2));
			return pairX == null || pairZ == null
				? null
				: new Coordinates(pairX, null, pairZ, pair.start(), pair.end());
		}
		return null;
	}

	public static Component withClickableCoordinates(Component message, String command) {
		if (message == null) {
			return null;
		}
		String plain = message.getString();
		Coordinates coordinates = find(plain);
		if (coordinates == null) {
			return message;
		}
		String payload = coordinates.y != null
			? "/" + command + " " + coordinates.x + " " + coordinates.y + " " + coordinates.z
			: "/" + command + " " + coordinates.x + " " + coordinates.z;
		ClickEvent click = ChatCompat.runCommand(payload);
		HoverEvent hover = ChatCompat.showText(Component.literal("Click to create a waypoint (opens menu)"));
		int start = Math.max(0, Math.min(coordinates.start, plain.length()));
		int end = Math.max(start, Math.min(coordinates.end, plain.length()));
		return start == end ? message : applyEvents(message, start, end, click, hover);
	}

	private static Component applyEvents(Component message, int start, int end, ClickEvent click, HoverEvent hover) {
		List<StyledRun> runs = new ArrayList<>();
		message.visit((style, text) -> {
			if (text != null && !text.isEmpty()) {
				runs.add(new StyledRun(text, style));
			}
			return java.util.Optional.empty();
		}, Style.EMPTY);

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
