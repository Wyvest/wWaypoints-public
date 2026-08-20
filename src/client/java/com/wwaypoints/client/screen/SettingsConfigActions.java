package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;

final class SettingsConfigActions {
	private SettingsConfigActions() {
	}

	static void exportToClipboard(Minecraft minecraft, BiConsumer<Component, ChatFormatting> status) {
		if (minecraft != null && minecraft.keyboardHandler != null) {
			String json = ConfigStorage.toSettingsJson(WaypointsClient.getConfig());
			minecraft.keyboardHandler.setClipboard(json);
			status.accept(Component.literal("Exported settings to clipboard."), ChatFormatting.GREEN);
		} else {
			status.accept(Component.literal("Clipboard not available."), ChatFormatting.RED);
		}
	}

	static void importFromClipboard(Minecraft minecraft, BiConsumer<Component, ChatFormatting> status, Runnable refresh) {
		if (minecraft != null && minecraft.keyboardHandler != null) {
			String text = minecraft.keyboardHandler.getClipboard();
			ModConfig cfg;
			try {
				cfg = ConfigStorage.fromJson(text);
			} catch (Exception ignored) {
				cfg = null;
			}
			if (cfg == null) {
				status.accept(Component.literal("Invalid JSON in clipboard."), ChatFormatting.RED);
			} else {
				WaypointsClient.applyConfig(cfg);
				status.accept(Component.literal("Imported settings from clipboard."), ChatFormatting.GREEN);
				refresh.run();
			}
		} else {
			status.accept(Component.literal("Clipboard not available."), ChatFormatting.RED);
		}
	}

	static void exportToFile(Minecraft minecraft, BiConsumer<Component, ChatFormatting> status) {
		if (minecraft != null) {
			ModConfig cfg = WaypointsClient.getConfig();
			String json = ConfigStorage.toSettingsJson(cfg);
			status.accept(Component.literal("Opening save dialog..."), ChatFormatting.GRAY);
			Minecraft mc = minecraft;
			new Thread(() -> {
				SettingsFileDialogService.syncLastNativeDialogDirFromConfig();
				Path chosen = SettingsFileDialogService.openSettingsFileDialog("Export wWaypoints settings", 1, SettingsFileUtil.suggestedSettingsFileName(Minecraft.getInstance()));
				mc.execute(() -> {
					if (chosen == null) {
						status.accept(Component.literal("Save canceled."), ChatFormatting.GRAY);
					} else {
						Path out = ExportFileUtil.ensureExtension(chosen, ".wsettings");
						SettingsFileDialogService.persistLastImportExportDir(out);
						try {
							Path parent = out.toAbsolutePath().getParent();
							if (parent != null) {
								Files.createDirectories(parent);
							}
							Files.writeString(out, json != null ? json : "");
							status.accept(Component.literal("Saved: " + out.getFileName()), ChatFormatting.GREEN);
						} catch (Exception ignored) {
							status.accept(Component.literal("Save failed."), ChatFormatting.RED);
						}
					}
				});
			}, "wwaypoints-settings-export-dialog").start();
		}
	}

	static void importFromFile(Minecraft minecraft, BiConsumer<Component, ChatFormatting> status, Runnable refresh) {
		if (minecraft != null) {
			status.accept(Component.literal("Opening open dialog..."), ChatFormatting.GRAY);
			Minecraft mc = minecraft;
			new Thread(() -> {
				SettingsFileDialogService.syncLastNativeDialogDirFromConfig();
				Path chosen = SettingsFileDialogService.openSettingsFileDialog("Import wWaypoints settings", 0, null);
				if (chosen == null) {
					mc.execute(() -> status.accept(Component.literal("Open canceled."), ChatFormatting.GRAY));
				} else {
					String text;
					try {
						text = Files.readString(chosen);
					} catch (Exception ignored) {
						mc.execute(() -> status.accept(Component.literal("Failed to read file."), ChatFormatting.RED));
						return;
					}
					ModConfig importedTemp;
					try {
						importedTemp = ConfigStorage.fromJson(text);
					} catch (Exception ignored) {
						importedTemp = null;
					}
					ModConfig imported = importedTemp;
					mc.execute(() -> {
						SettingsFileDialogService.persistLastImportExportDir(chosen);
						if (imported == null) {
							status.accept(Component.literal("Invalid .wsettings file."), ChatFormatting.RED);
						} else {
							WaypointsClient.applyConfig(imported);
							status.accept(Component.literal("Imported settings."), ChatFormatting.GREEN);
							refresh.run();
						}
					});
				}
			}, "wwaypoints-settings-import-dialog").start();
		}
	}

	static void resetCurrentPageToDefaults(Minecraft minecraft, Screen parent, SettingsScreen.Page page) {
		if (minecraft != null) {
			Screen host = com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) instanceof SettingsScreen ? com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) : parent;
			String pageLabel = page != null ? page.label : "current page";
			StyledConfirmPopupScreen confirm = new StyledConfirmPopupScreen(host,
				Component.literal("Reset " + pageLabel + " settings to default?"),
				Component.literal("This cannot be undone."),
				confirmed -> {
				if (confirmed) {
					WaypointsClient.resetConfigToDefaults();
				}
				SettingsScreen next = new SettingsScreen(parent);
				next.page = page;
				minecraft.setScreen(next);
			});
			ScreenPopupHost.open(host, confirm);
		}
	}

	static void resetAllSettings(Minecraft minecraft, Screen parent, SettingsScreen.Page page) {
		if (minecraft != null) {
			Screen host = com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) instanceof SettingsScreen ? com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) : parent;
			StyledConfirmPopupScreen confirm = new StyledConfirmPopupScreen(host,
				Component.literal("Reset all settings to default?"),
				Component.literal("This cannot be undone."),
				confirmed -> {
				if (confirmed) {
					WaypointsClient.resetConfigToDefaults();
				}

				SettingsScreen next = new SettingsScreen(parent);
				next.page = page;
				minecraft.setScreen(next);
			});
			ScreenPopupHost.open(host, confirm);
		}
	}

	static boolean copyStylistDefaults(ModConfig cfg, ModConfig defaults) {
		if (cfg == null) {
			return false;
		}
		ModConfig source = defaults != null ? defaults : ConfigStorage.createDefaultConfig();
		cfg.defaultLabelType = source.defaultLabelType;
		cfg.initialAlwaysCapitalize = source.initialAlwaysCapitalize;
		cfg.initialSquareBackground = source.initialSquareBackground;
		cfg.labelIconFallbackId = source.labelIconFallbackId;
		cfg.labelTextDefaultName = source.labelTextDefaultName;
		cfg.showDistance = source.showDistance;
		cfg.alwaysShowDistance = source.alwaysShowDistance;
		cfg.labelOpacityPercent = source.labelOpacityPercent;
		cfg.labelBgPad = source.labelBgPad;
		cfg.labelContentScale = source.labelContentScale;
		cfg.distanceContentScale = source.distanceContentScale;
		cfg.iconScale = source.iconScale;
		cfg.labelTextShadow = source.labelTextShadow;
		cfg.labelTextShadowOpacityPercent = source.labelTextShadowOpacityPercent;
		cfg.labelTextShadowDarkenMul = source.labelTextShadowDarkenMul;
		cfg.waypointScaleExponent = source.waypointScaleExponent;
		cfg.labelStylistPreviewColorRgb = source.labelStylistPreviewColorRgb;
		return true;
	}
}







