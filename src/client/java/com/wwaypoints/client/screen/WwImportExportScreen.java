package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class WwImportExportScreen extends Screen {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FORMAT_ID = "wwaypoints";
	private static final int FORMAT_VERSION = 1;

	private enum Scope {
		CURRENT_WORLD("Current world/server"),
		ALL_WORLDS("All worlds/servers");

		final String label;

		Scope(String label) {
			this.label = label;
		}
	}

	private enum ImportTarget {
		INTO_CURRENT("Import into current world"),
		AS_STORED("Import all worlds (as stored)");

		final String label;

		ImportTarget(String label) {
			this.label = label;
		}
	}

	private final Screen parent;
	private Scope exportScope = Scope.CURRENT_WORLD;
	private ImportTarget importTarget = ImportTarget.INTO_CURRENT;
	private EditBox filePath;
	private String status;
	private long statusUntilMs;

	public WwImportExportScreen(Screen parent) {
		super(Component.literal("wWaypoints Import/Export"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		GlassyDropdown.closeAnyMenu();
		int pad = 14;
		int rowH = 20;
		int rowGap = 6;
		int panelW = Math.min(this.width - 16, 560);
		int panelX = (this.width - panelW) / 2;
		int panelTop = 32;

		int y = panelTop + 24;

		GlassyDropdown<Scope> scope = new GlassyDropdown<>(panelX + pad, y, panelW - pad * 2, rowH,
			List.of(Scope.CURRENT_WORLD, Scope.ALL_WORLDS),
			exportScope,
			s -> s != null ? s.label : "",
			s -> exportScope = s != null ? s : Scope.CURRENT_WORLD
		);
		addRenderableWidget(scope);
		y += rowH + rowGap + 8;

		GlassyButton copy = new GlassyButton(panelX + pad, y, panelW - pad * 2, rowH, Component.literal("Export to clipboard"), this::exportToClipboard);
		addRenderableWidget(copy);
		y += rowH + rowGap;

		GlassyButton save = new GlassyButton(panelX + pad, y, panelW - pad * 2, rowH, Component.literal("Export to Downloads (.wwaypoint)"), this::exportToDownloads);
		addRenderableWidget(save);
		y += rowH + rowGap + 10;

		GlassyDropdown<ImportTarget> target = new GlassyDropdown<>(panelX + pad, y, panelW - pad * 2, rowH,
			List.of(ImportTarget.INTO_CURRENT, ImportTarget.AS_STORED),
			importTarget,
			s -> s != null ? s.label : "",
			s -> importTarget = s != null ? s : ImportTarget.INTO_CURRENT
		);
		addRenderableWidget(target);
		y += rowH + rowGap;

		GlassyButton importClipboard = new GlassyButton(panelX + pad, y, panelW - pad * 2, rowH, Component.literal("Import from clipboard"), this::importFromClipboard);
		addRenderableWidget(importClipboard);
		y += rowH + rowGap;

		int btnW = 120;
		filePath = new EditBox(this.font, panelX + pad, y, Math.max(60, panelW - pad * 2 - btnW - 6), rowH, Component.literal("File path"));
		filePath.setHint(Component.literal("Path to .wwaypoint file..."));
		addRenderableWidget(filePath);

		GlassyButton importFile = new GlassyButton(filePath.getX() + filePath.getWidth() + 6, y, btnW, rowH, Component.literal("Import file"), this::importFromFile);
		addRenderableWidget(importFile);
		y += rowH + rowGap;

		GlassyButton done = new GlassyButton(panelX + pad, this.height - 28, panelW - pad * 2, 20, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(done);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (GlassyDropdown.handleGlobalClick(event)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		if (GlassyDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && this.minecraft != null && this.minecraft.options != null) {
			int desiredBlur = (int) Math.round(Mth.clamp(cfg.menuBackgroundBlur, 0.0f, 10.0f));
			if (desiredBlur > 0) {
				int prevBlur = this.minecraft.options.getMenuBackgroundBlurriness();
				try {
					this.minecraft.options.menuBackgroundBlurriness().set(desiredBlur);
					this.renderBlurredBackground(guiGraphics);
				} catch (Throwable ignored) {
				} finally {
					try {
						this.minecraft.options.menuBackgroundBlurriness().set(prevBlur);
					} catch (Throwable ignored) {
					}
				}
			}
		}
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int panelW = Math.min(this.width - 16, 560);
		int panelX = (this.width - panelW) / 2;
		int panelTop = 32;
		int panelBottom = this.height - 10;
		int x0 = panelX - 6;
		int x1 = panelX + panelW + 6;
		guiGraphics.fill(x0, panelTop - 6, x1, panelBottom, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(x0, panelTop - 6, x1 - x0, panelBottom - (panelTop - 6), GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(x0, panelTop - 6, x1, panelTop + 18, GlassyTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, panelTop - 2, GlassyTheme.TEXT);

		super.render(guiGraphics, mouseX, mouseY, partialTick);
		GlassyDropdown.renderGlobalMenu(guiGraphics, mouseX, mouseY);

		if (status != null && System.currentTimeMillis() < statusUntilMs) {
			guiGraphics.drawCenteredString(this.font, Component.literal(status), this.width / 2, this.height - 46, GlassyTheme.TEXT_MUTED);
		}
	}

	private void setStatus(String text) {
		status = text;
		statusUntilMs = System.currentTimeMillis() + 3500L;
	}

	private void closeScreen() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}

	private void exportToClipboard() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		String json = buildExportJson(exportScope);
		if (json == null) {
			setStatus("Export failed.");
			return;
		}
		try {
			mc.keyboardHandler.setClipboard(json);
			setStatus("Exported to clipboard.");
		} catch (Exception e) {
			setStatus("Clipboard export failed.");
		}
	}

	private void exportToDownloads() {
		String json = buildExportJson(exportScope);
		if (json == null) {
			setStatus("Export failed.");
			return;
		}
		Path downloads = Path.of(System.getProperty("user.home", "."), "Downloads");
		String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
		Path out = downloads.resolve("wwaypoints-" + exportScope.name().toLowerCase() + "-" + stamp + ".wwaypoint");
		try {
			Files.createDirectories(out.getParent());
			Files.writeString(out, json);
			setStatus("Exported: " + out.getFileName());
		} catch (Exception e) {
			setStatus("File export failed.");
		}
	}

	private void importFromClipboard() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		String text;
		try {
			text = mc.keyboardHandler.getClipboard();
		} catch (Exception e) {
			setStatus("Clipboard read failed.");
			return;
		}
		importWithConfirm(text);
	}

	private void importFromFile() {
		String p = filePath != null ? filePath.getValue() : null;
		if (p == null || p.isBlank()) {
			setStatus("Enter a file path.");
			return;
		}
		try {
			String json = Files.readString(Path.of(p.trim()));
			importWithConfirm(json);
		} catch (Exception e) {
			setStatus("Failed to read file.");
		}
	}

	private void importWithConfirm(String json) {
		if (this.minecraft == null) {
			return;
		}
		if (json == null || json.isBlank()) {
			setStatus("Nothing to import.");
			return;
		}
		ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
			if (confirmed) {
				if (applyImportJson(json, importTarget)) {
					setStatus("Import complete.");
				} else {
					setStatus("Import failed.");
				}
			}
			this.minecraft.setScreen(this);
		}, Component.literal("Import waypoints?"), Component.literal("This will overwrite existing waypoint files for the affected worlds."));
		this.minecraft.setScreen(confirm);
	}

	private static String buildExportJson(Scope scope) {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("format", FORMAT_ID);
			root.addProperty("formatVersion", FORMAT_VERSION);
			root.addProperty("exportedAt", System.currentTimeMillis());
			root.addProperty("scope", scope != null ? scope.name() : Scope.CURRENT_WORLD.name());

			JsonArray worlds = new JsonArray();
			if (scope == Scope.ALL_WORLDS) {
				Path dir = com.wwaypoints.client.WwPaths.worldsDir();
				if (Files.exists(dir)) {
					try (var stream = Files.list(dir)) {
						stream.filter(Files::isDirectory).forEach(worldDir -> {
							String worldId = worldDir.getFileName().toString();
							JsonObject w = exportWorld(worldId);
							if (w != null) {
								worlds.add(w);
							}
						});
					}
				}
			} else {
				String worldId = wWaypointsClient.getCurrentWorldId();
				JsonObject w = exportWorld(worldId);
				if (w != null) {
					worlds.add(w);
				}
			}
			root.add("worlds", worlds);
			return GSON.toJson(root);
		} catch (Exception e) {
			return null;
		}
	}

	private static JsonObject exportWorld(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return null;
		}
		JsonObject w = new JsonObject();
		w.addProperty("worldId", worldId);
		JsonObject dims = new JsonObject();
		for (WaypointStorage.DimensionKey key : WaypointStorage.DimensionKey.values()) {
			Path path = WaypointStorage.getPath(worldId, key);
			if (!Files.exists(path)) {
				continue;
			}
			try {
				String raw = Files.readString(path);
				JsonElement el = GSON.fromJson(raw, JsonElement.class);
				if (el != null && el.isJsonObject()) {
					dims.add(key.id, el);
				}
			} catch (Exception ignored) {
			}
		}
		w.add("dimensions", dims);
		return w;
	}

	private static boolean applyImportJson(String json, ImportTarget target) {
		JsonElement rootEl;
		try {
			rootEl = GSON.fromJson(json, JsonElement.class);
		} catch (Exception e) {
			return false;
		}
		if (rootEl == null || !rootEl.isJsonObject()) {
			return false;
		}
		JsonObject root = rootEl.getAsJsonObject();
		if (!root.has("format") || !FORMAT_ID.equalsIgnoreCase(root.get("format").getAsString())) {
			return false;
		}
		if (!root.has("worlds") || !root.get("worlds").isJsonArray()) {
			return false;
		}

		String currentWorldId = wWaypointsClient.getCurrentWorldId();
		JsonArray worlds = root.getAsJsonArray("worlds");
		for (JsonElement wEl : worlds) {
			if (!wEl.isJsonObject()) continue;
			JsonObject w = wEl.getAsJsonObject();
			String worldId = w.has("worldId") ? w.get("worldId").getAsString() : null;
			if (target == ImportTarget.INTO_CURRENT) {
				worldId = currentWorldId;
			}
			if (worldId == null || worldId.isBlank()) {
				continue;
			}
			if (!w.has("dimensions") || !w.get("dimensions").isJsonObject()) {
				continue;
			}
			JsonObject dims = w.getAsJsonObject("dimensions");
			for (WaypointStorage.DimensionKey key : WaypointStorage.DimensionKey.values()) {
				if (!dims.has(key.id)) continue;
				JsonElement dimEl = dims.get(key.id);
				if (dimEl == null || !dimEl.isJsonObject()) continue;
				Path path = WaypointStorage.getPath(worldId, key);
				try {
					Files.createDirectories(path.getParent());
					if (Files.exists(path)) {
						Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
						Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
					}
					Files.writeString(path, GSON.toJson(dimEl));
				} catch (Exception ignored) {
				}
			}
		}

		// If we imported into the current world, reload the active dimension so the changes show immediately.
		if (target == ImportTarget.INTO_CURRENT && currentWorldId != null && !currentWorldId.isBlank()) {
			try {
				String dim = wWaypointsClient.getActiveDimensionId();
				WaypointStorage.DimensionKey key = WaypointStorage.DimensionKey.fromId(dim);
				WaypointStorage.LoadResult loaded = WaypointStorage.load(currentWorldId, key);
				wWaypointsClient.waypointManager.replaceAll(loaded.waypoints(), loaded.trapsById(), loaded.clumpsById(), loaded.groupsById());
				wWaypointsClient.saveWaypoints();
			} catch (Exception ignored) {
			}
		}

		return true;
	}
}

