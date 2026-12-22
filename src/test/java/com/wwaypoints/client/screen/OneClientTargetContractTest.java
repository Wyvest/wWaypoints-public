package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** WWP-BR144: a build must ship the OneClient windows and the hook that opens them together. */
final class OneClientTargetContractTest {
	private static final Path WINDOWS = Path.of("src/oneclient/kotlin/com/wwaypoints/client/screen");

	@Test
	void windowsAndScreenHookShipTogether() throws IOException {
		boolean windows = getClass().getResource("/com/wwaypoints/client/screen/OneClientPages.class") != null;
		try (InputStream descriptor = getClass().getResourceAsStream("/wwaypoints.client.mixins.json")) {
			String mixins = new String(descriptor.readAllBytes(), StandardCharsets.UTF_8);
			assertEquals(windows, mixins.contains("\"MinecraftNativeScreenRouteMixin\""));
		}
	}

	@Test
	void windowsLeaveVersionDifferencesToTheAdapters() throws IOException {
		// Each of these compiles on 1.21.11 but breaks, or silently does nothing, on another version.
		Pattern versionSpecific = Pattern.compile(
			"\\.setScreen\\(|: OneConfigComposeScreen\\(|\\bGuiGraphics\\b|MOUSE\\.getOrCreate|\\bMouseButtonInfo\\b");
		try (Stream<Path> files = Files.list(WINDOWS)) {
			List<String> offenders = files.filter(file -> !file.endsWith("OneClientHostScreen.kt"))
				.filter(file -> versionSpecific.matcher(read(file).replaceAll("(?m)^\\s*(\\*|//|/\\*).*$", "")).find())
				.map(file -> file.getFileName().toString()).toList();
			assertTrue(offenders.isEmpty(), "Use OneClientHostScreen, ClientScreenCompat, GuiCompat or InputCompat in " + offenders);
		}
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
