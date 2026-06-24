package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.wWaypointsClient;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class SettingsFileDialogService {
	private static volatile Path lastNativeDialogDir;

	private SettingsFileDialogService() {
	}

	static Path openSettingsFileDialog(String title, int mode, String defaultFile) {
		FileDialogPick tiny = openTinySettingsFileDialog(title, mode, defaultFile);
		if (tiny.isPicked()) {
			return tiny.path();
		}
		if (tiny.isCanceled()) {
			return null;
		}
		FileDialogPick awt = openAwtSettingsFileDialog(title, mode, defaultFile);
		if (awt.isPicked()) {
			return awt.path();
		}
		return awt.isCanceled() ? null : openSwingSettingsFileDialog(title, mode, defaultFile);
	}

	static void syncLastNativeDialogDirFromConfig() {
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && cfg.importExportLastFolder != null && !cfg.importExportLastFolder.isBlank()) {
			try {
				lastNativeDialogDir = Path.of(cfg.importExportLastFolder);
			} catch (Exception ignored) {
			}
		}
	}

	static void persistLastImportExportDir(Path pickedFile) {
		if (pickedFile == null) {
			return;
		}
		Path dir = pickedFile.toAbsolutePath().getParent();
		if (dir == null) {
			return;
		}
		lastNativeDialogDir = dir;
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null) {
			cfg.importExportLastFolder = dir.toString();
			wWaypointsClient.saveConfig();
		}
	}

	private static FileDialogPick openTinySettingsFileDialog(String title, int mode, String defaultFile) {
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

			String[] patterns = new String[]{"*.wsettings"};
			String filterDesc = "wWaypoints settings (*.wsettings)";
			MemoryStack stack = MemoryStack.stackPush();
			String chosen;
			try {
				PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);
				for (String p : patterns) {
					if (p != null && !p.isBlank()) {
						filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(p)));
					}
				}
				filterPatterns.flip();
				if (mode == FileDialog.SAVE) {
					String suggested = defaultFile != null && !defaultFile.isBlank() ? defaultFile : "wwaypoints-settings.wsettings";
					if (!suggested.toLowerCase(Locale.ROOT).endsWith(".wsettings")) {
						suggested = suggested + ".wsettings";
					}
					String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
					chosen = TinyFileDialogs.tinyfd_saveFileDialog(title, defaultPath, filterPatterns, filterDesc);
				} else {
					chosen = TinyFileDialogs.tinyfd_openFileDialog(title, initialDir, filterPatterns, filterDesc, false);
				}
			} catch (Throwable t) {
				if (stack != null) {
					try {
						stack.close();
					} catch (Throwable closeError) {
						t.addSuppressed(closeError);
					}
				}
				throw t;
			}
			if (stack != null) {
				stack.close();
			}

			if (chosen != null && !chosen.isBlank()) {
				Path picked = Path.of(chosen);
				Path parent = picked.toAbsolutePath().getParent();
				if (parent != null) {
					lastNativeDialogDir = parent;
				}
				return FileDialogPick.picked(picked);
			}
			return FileDialogPick.canceled();
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
	}

	private static FileDialogPick openAwtSettingsFileDialog(String title, int mode, String defaultFile) {
		AtomicReference<Path> chosen = new AtomicReference<>(null);
		AtomicBoolean canceled = new AtomicBoolean(false);
		try {
			if (GraphicsEnvironment.isHeadless()) {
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
						return name != null && name.toLowerCase(Locale.ROOT).endsWith(".wsettings");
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
		if (picked != null) {
			return FileDialogPick.picked(picked);
		}
		return canceled.get() ? FileDialogPick.canceled() : FileDialogPick.failed();
	}

	private static Path openSwingSettingsFileDialog(String title, int mode, String defaultFile) {
		try {
			if (GraphicsEnvironment.isHeadless()) {
				return null;
			}
			JFileChooser chooser = new JFileChooser();
			Path initialDir = lastNativeDialogDir;
			if (initialDir != null) {
				chooser.setCurrentDirectory(initialDir.toFile());
			}
			chooser.setDialogTitle(title);
			chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints settings (*.wsettings)", "wsettings"));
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
}
