package com.wwaypoints.client.screen;

import static com.wwaypoints.client.screen.ImportExportDataService.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.List;

public final class ImportExportScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static volatile Path lastNativeDialogDir;

	private final Screen parent;
	private ExportTarget exportTarget = new ExportTarget(TargetMode.CURRENT_WORLD, "Current world/server");
	private List<ExportTarget> exportTargets = List.of();
	private String status;
	private long statusUntilMs;
	private float screenScale = 1.0f;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int statusTextY;

	public ImportExportScreen(Screen parent) {
		super(Component.literal("Import / Export wWaypoints"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		UiDropdown.closeAnyMenu();
		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		syncLastNativeDialogDirFromConfig();

		int pad = 14;
		int headerH = 20;
		int rowH = 20;
		int rowGap = 6;
		int sectionGap = 10;
		int colGap = 8;
		int statusH = 12;
		int outerMargin = 12;

		String currentLabel = currentWorldOrServerLabel(mc);
		if (currentLabel == null || currentLabel.isBlank()) {
			currentLabel = "Current world/server";
		}
		exportTargets = new ArrayList<>();
		exportTargets.add(new ExportTarget(TargetMode.CURRENT_WORLD, currentLabel));
		exportTargets.add(new ExportTarget(TargetMode.ALL_WORLDS, "All worlds/servers"));
		ExportTarget preferred = exportTargets.get(0);
		for (ExportTarget t : exportTargets) {
			if (t != null && exportTarget != null && t.mode() == exportTarget.mode()) {
				preferred = t;
				break;
			}
		}
		exportTarget = preferred;

		int maxButtonLabelW = 0;
		maxButtonLabelW = Math.max(maxButtonLabelW, this.font.width("Export to clipboard"));
		maxButtonLabelW = Math.max(maxButtonLabelW, this.font.width("Export to file"));
		maxButtonLabelW = Math.max(maxButtonLabelW, this.font.width("Import clipboard"));
		maxButtonLabelW = Math.max(maxButtonLabelW, this.font.width("Import from file"));

		int minColW = Math.max(140, maxButtonLabelW + 24);
		int innerW = minColW * 2 + colGap;
		int maxInnerW = Math.max(240, this.width - outerMargin * 2 - pad * 2);
		innerW = Math.min(innerW, Math.min(maxInnerW, 560));
		int colW = Math.max(110, (innerW - colGap) / 2);
		innerW = colW * 2 + colGap;

		int computedPanelW = innerW + pad * 2;
		panelW = Math.min(this.width - outerMargin * 2, computedPanelW);
		int fullW = Math.max(0, panelW - pad * 2);
		colW = Math.max(110, (fullW - colGap) / 2);

		int innerH = rowH + sectionGap + rowH + rowGap + rowH + sectionGap + rowH + statusH;
		panelH = headerH + pad * 2 + innerH;
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int xInner = panelX + pad;
		int y = panelY + headerH + pad;

		UiDropdown<ExportTarget> world = new UiDropdown<>(xInner, y, fullW, rowH,
			exportTargets,
			exportTarget,
			t -> t != null ? t.label() : "",
			t -> exportTarget = t != null ? t : exportTargets.get(0)
		);
		addRenderableWidget(world);
		y += rowH + sectionGap;

		int colX0 = xInner;
		int colX1 = xInner + colW + colGap;

		UiButton copy = new UiButton(colX0, y, colW, rowH, Component.literal("Export to clipboard"), this::exportToClipboard);
		UiButton save = new UiButton(colX1, y, colW, rowH, Component.literal("Export to file"), this::exportToFile);
		addRenderableWidget(copy);
		addRenderableWidget(save);
		y += rowH + rowGap;

		UiButton importClipboard = new UiButton(colX0, y, colW, rowH, Component.literal("Import clipboard"), this::importFromClipboard);
		addRenderableWidget(importClipboard);

		UiButton importFile = new UiButton(colX1, y, colW, rowH, Component.literal("Import from file"), this::importFromFile);
		addRenderableWidget(importFile);
		y += rowH + sectionGap;

		UiButton done = new UiButton(xInner, y, fullW, rowH, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(done);
		statusTextY = y + rowH + 6;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (UiDropdown.handleGlobalClick(scaled)) {
			return true;
		}
		return super.mouseClicked(scaled, doubleClick);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (UiDropdown.handleGlobalScroll(mx, my, deltaY)) {
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);

		ModConfig cfg = WaypointsClient.getConfig();
		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));
		}

		int x0 = panelW > 0 ? panelX : (this.width - 360) / 2;
		int y0 = panelH > 0 ? panelY : (this.height - 160) / 2;
		int w = panelW > 0 ? panelW : 360;
		int h = panelH > 0 ? panelH : 160;
		int headerH = 20;
		guiGraphics.fill(x0, y0, x0 + w, y0 + h,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : UiTheme.PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x0, y0, w, h, UiTheme.PANEL_BORDER);
		guiGraphics.fill(x0, y0, x0 + w, y0 + headerH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : UiTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, x0 + w / 2, y0 + 6, UiTheme.TEXT);

		super.render(guiGraphics, mx, my, partialTick);

		if (status != null && System.currentTimeMillis() < statusUntilMs) {
			int sy = statusTextY > 0 ? statusTextY : (y0 + h - 18);
			guiGraphics.drawCenteredString(this.font, Component.literal(status), x0 + w / 2, sy, UiTheme.TEXT_MUTED);
		}

		UiDropdown.renderGlobalMenu(guiGraphics, mx, my);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private void setStatus(String text) {
		status = text;
		statusUntilMs = System.currentTimeMillis() + 3500L;
	}

	private void closeScreen() {
		if (this.minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	private void syncLastNativeDialogDirFromConfig() {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null || cfg.importExportLastFolder == null || cfg.importExportLastFolder.isBlank()) {
			return;
		}
		try {
			Path dir = Path.of(cfg.importExportLastFolder);
			lastNativeDialogDir = dir;
		} catch (Exception ignored) {
		}
	}

	private void persistLastNativeDialogDir(Path pickedFile) {
		if (pickedFile == null) {
			return;
		}
		Path dir = pickedFile.toAbsolutePath().getParent();
		if (dir == null) {
			return;
		}
		lastNativeDialogDir = dir;
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		cfg.importExportLastFolder = dir.toString();
		WaypointsClient.saveConfig();
	}

	static String formatWaypointCount(int count) {
		int n = Math.max(0, count);
		return n + (n == 1 ? " waypoint" : " waypoints");
	}

	private void exportToClipboard() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		String json = buildExportJson(exportTarget);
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

	private void exportToFile() {
		String json = buildExportJson(exportTarget);
		if (json == null) {
			setStatus("Export failed.");
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		setStatus("Opening save dialog...");
		new Thread(() -> {
			Path chosen = openNativeFileDialog("Export wWaypoints", FileDialog.SAVE, defaultExportFileName(exportTarget));
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Save canceled.");
					return;
				}
				Path out = chosen;
				String name = out.getFileName() != null ? out.getFileName().toString() : "";
				if (!ExportFileUtil.hasExtension(name, ".wwaypoint")) {
					out = out.resolveSibling(name + ".wwaypoint");
				}
				persistLastNativeDialogDir(out);
				try {
					Files.createDirectories(out.toAbsolutePath().getParent());
					Files.writeString(out, json);
					setStatus("Exported: " + out.getFileName());
				} catch (Exception e) {
					setStatus("File export failed.");
				}
			});
		}, "wwaypoints-export-dialog").start();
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
		openImportFlow(text);
	}

	private void importFromFile() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		setStatus("Opening open dialog...");
		new Thread(() -> {
			Path chosen = openNativeFileDialog("Import wWaypoints", FileDialog.LOAD, null);
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Open canceled.");
					return;
				}
				try {
					persistLastNativeDialogDir(chosen);
					String json = Files.readString(chosen);
					openImportFlow(json);
				} catch (Exception e) {
					setStatus("Failed to read file.");
				}
			});
		}, "wwaypoints-import-dialog").start();
	}

	private static Path openNativeFileDialog(String title, int mode, String defaultFile) {
		FileDialogPick tiny = openTinyFileDialog(title, mode, defaultFile);
		if (tiny.isPicked()) return tiny.path();
		if (tiny.isCanceled()) return null;

		FileDialogPick awt = openAwtFileDialog(title, mode, defaultFile);
		if (awt.isPicked()) return awt.path();
		if (awt.isCanceled()) return null;

		return openSwingFileDialog(title, mode, defaultFile);
	}

	private static FileDialogPick openTinyFileDialog(String title, int mode, String defaultFile) {
		try {
			String initialDir = null;
			Path initial = lastNativeDialogDir;
			if (initial == null) {
				try {
					initial = ModPaths.baseDir();
				} catch (Exception ignored) {
				}
			}
			if (initial != null) {
				initialDir = initial.toAbsolutePath().toString();
			}

			String[] patterns = new String[] { "*.wwaypoint" };
			String filterDesc = "wWaypoints (*.wwaypoint)";
			String chosen;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);
				for (String p : patterns) {
					if (p == null || p.isBlank()) continue;
					filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(p)));
				}
				filterPatterns.flip();

			if (mode == FileDialog.SAVE) {
				String suggested = defaultFile != null && !defaultFile.isBlank()
					? defaultFile
					: "export.wwaypoint";
				if (!ExportFileUtil.hasExtension(suggested, ".wwaypoint")) {
					suggested = suggested + ".wwaypoint";
				}
				String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
					chosen = TinyFileDialogs.tinyfd_saveFileDialog(title, defaultPath, filterPatterns, filterDesc);
			} else {
				String defaultPath = initialDir;
					chosen = TinyFileDialogs.tinyfd_openFileDialog(title, defaultPath, filterPatterns, filterDesc, false);
				}
			}
			if (chosen == null || chosen.isBlank()) return FileDialogPick.canceled();
			Path picked = Path.of(chosen);
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) {
				lastNativeDialogDir = parent;
			}
			return FileDialogPick.picked(picked);
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
	}

	private static FileDialogPick openAwtFileDialog(String title, int mode, String defaultFile) {
		AtomicReference<Path> chosen = new AtomicReference<>(null);
		AtomicBoolean canceled = new AtomicBoolean(false);
		try {
			if (java.awt.GraphicsEnvironment.isHeadless()) {
				return FileDialogPick.failed();
			}
			EventQueue.invokeAndWait(() -> {
				Frame owner = new Frame();
				owner.setUndecorated(true);
				owner.setAlwaysOnTop(true);
				try {
					owner.setVisible(true);
					owner.toFront();
					owner.requestFocus();
				} catch (Exception ignored) {
				}
				FileDialog dialog = new FileDialog(owner, title, mode);
				try {
					dialog.setAlwaysOnTop(true);
					dialog.setModal(true);
					Path initialDir = lastNativeDialogDir;
					if (initialDir == null) {
						try {
							initialDir = ModPaths.baseDir();
						} catch (Exception ignored) {
						}
					}
					if (initialDir != null) {
						dialog.setDirectory(initialDir.toAbsolutePath().toString());
					}
					if (defaultFile != null && !defaultFile.isBlank()) {
						dialog.setFile(defaultFile);
					}
					dialog.setFilenameFilter((dir, name) -> {
						if (mode == FileDialog.SAVE) {
							return true;
						}
						return ExportFileUtil.hasExtension(name, ".wwaypoint");
					});
					try {
						dialog.setLocationRelativeTo(owner);
					} catch (Exception ignored) {
					}
					dialog.setVisible(true);
					String file = dialog.getFile();
					String dir = dialog.getDirectory();
					if (file == null || dir == null) {
						canceled.set(true);
						return;
					}
					Path picked = Path.of(dir).resolve(file);
					chosen.set(picked);
					Path parent = picked.toAbsolutePath().getParent();
					if (parent != null) {
						lastNativeDialogDir = parent;
					}
				} finally {
					dialog.dispose();
					try {
						owner.dispose();
					} catch (Exception ignored) {
					}
				}
			});
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
		Path picked = chosen.get();
		if (picked != null) return FileDialogPick.picked(picked);
		if (canceled.get()) return FileDialogPick.canceled();
		return FileDialogPick.failed();
	}

	private static Path openSwingFileDialog(String title, int mode, String defaultFile) {
		try {
			if (java.awt.GraphicsEnvironment.isHeadless()) {
				return null;
			}
			JFileChooser chooser = new JFileChooser();
			Path initialDir = lastNativeDialogDir;
			if (initialDir == null) {
				try {
					initialDir = ModPaths.baseDir();
				} catch (Exception ignored) {
				}
			}
			if (initialDir != null) {
				chooser.setCurrentDirectory(initialDir.toFile());
			}
			chooser.setDialogTitle(title);
			chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints (*.wwaypoint)", "wwaypoint"));
			if (mode == FileDialog.SAVE && defaultFile != null && !defaultFile.isBlank()) {
				chooser.setSelectedFile(Path.of(defaultFile).toFile());
			}
			int result = mode == FileDialog.SAVE ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
			if (result != JFileChooser.APPROVE_OPTION) {
				return null;
			}
			Path picked = chooser.getSelectedFile() != null ? chooser.getSelectedFile().toPath() : null;
			if (picked == null) {
				return null;
			}
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) {
				lastNativeDialogDir = parent;
			}
			return picked;
		} catch (Throwable ignored) {
			return null;
		}
	}

	private void openImportFlow(String json) {
		if (this.minecraft == null) {
			return;
		}
		if (json == null || json.isBlank()) {
			setStatus("Nothing to import.");
			return;
		}

		JsonObject root = parseImportRoot(json);
		if (root == null) {
			setStatus("Import failed (bad file).");
			return;
		}
		List<JsonObject> worlds = listImportWorlds(root);
		if (worlds.isEmpty()) {
			setStatus("Import contains no worlds.");
			return;
		}

		if (worlds.size() > 1) {
			if (exportTarget == null || !exportTarget.isAllWorlds()) {
				setStatus("File has multiple worlds; select All worlds/servers to import.");
				return;
			}
			String msg = "This imports several worlds/servers. Continue?";
			ScreenPopupHost.open(this, ImportDecisionScreen.confirm(this, msg, () -> {
				boolean ok = applyImportMultipleWorldsAsStored(root);
				setStatus(ok ? "Import complete." : "Import failed.");
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			}, () -> ScreenPopupHost.closeTo(this)));
			return;
		}

		JsonObject world = worlds.get(0);
		if (exportTarget != null && exportTarget.isAllWorlds()) {
			boolean ok = applyImportMultipleWorldsAsStored(root);
			setStatus(ok ? "Import complete." : "Import failed.");
			ScreenPopupHost.closeTo(this);
			return;
		}

		String targetLabel = exportTarget != null && exportTarget.label() != null && !exportTarget.label().isBlank()
			? exportTarget.label()
			: "current world/server";
		ScreenPopupHost.open(this, ImportDecisionScreen.choose(this,
			"Would you like to add to " + targetLabel + " or override it?",
			"Add to " + targetLabel,
			"Override " + targetLabel,
			() -> onImportSingleWorldAdd(world),
			() -> onImportSingleWorldOverride(world),
			"Cancel",
			() -> ScreenPopupHost.closeTo(this)
		));
	}

	private void onImportSingleWorldOverride(JsonObject world) {
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank()) {
			setStatus("Join a world first.");
			if (this.minecraft != null) {
				ScreenPopupHost.closeTo(this);
			}
			return;
		}
		int imported = applyImportSingleWorldOverrideCurrent(world);
		setStatus(imported >= 0 ? ("Import complete (" + formatWaypointCount(imported) + ").") : "Import failed.");
		if (this.minecraft != null) {
			ScreenPopupHost.closeTo(this);
		}
	}

	private void onImportSingleWorldAdd(JsonObject world) {
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank()) {
			setStatus("Join a world first.");
			if (this.minecraft != null) {
				ScreenPopupHost.closeTo(this);
			}
			return;
		}
		String targetLabel = exportTarget != null && exportTarget.label() != null && !exportTarget.label().isBlank()
			? exportTarget.label()
			: "current world/server";

		JsonObject dims = world.has("dimensions") && world.get("dimensions").isJsonObject()
			? world.getAsJsonObject("dimensions")
			: new JsonObject();

		boolean hasOverlaps = hasAnyOverlapsWithCurrentWorld(dims, currentWorldId);
		if (!hasOverlaps) {
			int imported = applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT);
			setStatus(imported >= 0 ? ("Import complete (" + formatWaypointCount(imported) + ").") : "Import failed.");
			if (this.minecraft != null) {
				ScreenPopupHost.closeTo(this);
			}
			return;
		}

		ScreenPopupHost.open(this, ImportDecisionScreen.choose(this,
			"Some waypoints will overlap in " + targetLabel + ". What would you like to do?",
			"Keep Existing",
			"Override Existing",
			() -> {
				int imported = applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT);
				setStatus(imported >= 0 ? ("Import complete (" + formatWaypointCount(imported) + ").") : "Import failed.");
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			},
			() -> {
				int imported = applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.OVERRIDE_CONFLICTS);
				setStatus(imported >= 0 ? ("Import complete (" + formatWaypointCount(imported) + ").") : "Import failed.");
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			},
			"Cancel",
			() -> {
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			}
		));
	}

}
