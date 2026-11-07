package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.*;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.nio.file.Path;
import java.time.LocalDate;

final class SettingsBackupActions {
    private SettingsBackupActions() {}
    static void backup(SettingsScreen screen) { choose(screen, false); }
    static void restore(SettingsScreen screen) {
        ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Restore a backup?"),
            Component.literal("Choose a backup from one of your own devices. It will immediately replace your waypoints, presets and settings. Your current setup will be saved as a recovery copy."),
            yes -> { if (yes) choose(screen, true); }, Component.literal("Choose backup"), Component.literal("Cancel")));
    }
    private static void choose(SettingsScreen screen, boolean restore) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.save();
        WaypointsClient.saveConfig();
        WaypointsClient.saveWaypoints();
        WaypointStorage.flushPendingSaves();
        LabelPresetStore.save();
        WaypointTemplates.save();
        screen.showStatus(Component.literal("Opening backup dialog…"), ChatFormatting.GRAY);
        new Thread(() -> {
            try {
                BackupFileDialog.syncLastNativeDialogDirFromConfig();
                Path chosen = BackupFileDialog.openSettingsFileDialog(restore ? "Restore complete wWaypoints backup" : "Back up all wWaypoints data",
                    restore ? 0 : 1, restore ? null : "wwaypoints-backup-" + LocalDate.now() + ".zip");
                if (chosen == null) { mc.execute(() -> screen.showStatus(Component.literal("Canceled."), ChatFormatting.GRAY)); return; }
                if (restore) {
                    mc.execute(() -> {
                        try {
                            LiveBackupRestore.apply(chosen);
                            SettingsScreen next = new SettingsScreen(null);
                            mc.setScreen(next);
                            next.showStatus(Component.literal("Backup restored. Recovery copies: wwaypoints-backups."), ChatFormatting.GREEN);
                        } catch (Exception error) {
                            SettingsScreen next = new SettingsScreen(null);
                            mc.setScreen(next);
                            next.showStatus(Component.literal("Restore failed: " + error.getMessage()), ChatFormatting.RED);
                        }
                    });
                } else {
                    Path output = ExportFileUtil.ensureExtension(chosen, ".zip");
                    // Take a coherent explicit snapshot while client-thread mutations are paused.
                    mc.execute(() -> {
                        try {
                            WaypointsClient.saveConfig();
                            WaypointsClient.saveWaypoints();
                            WaypointStorage.flushPendingSaves();
                            LabelPresetStore.save();
                            WaypointTemplates.save();
                            FullBackupArchive.create(ModPaths.baseDir(), output);
                            screen.showStatus(Component.literal("Complete backup saved: " + output.getFileName()), ChatFormatting.GREEN);
                        } catch (Exception error) {
                            screen.showStatus(Component.literal("Backup failed: " + error.getMessage()), ChatFormatting.RED);
                        }
                    });
                }
            } catch (Exception e) {
                mc.execute(() -> screen.showStatus(Component.literal("Backup operation failed: " + e.getMessage()), ChatFormatting.RED));
            }
        }, "wwaypoints-full-backup").start();
    }
}
