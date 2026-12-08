package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.*;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.nio.file.Path;
import java.time.LocalDate;

final class SettingsBackupActions {
    /** Where an action reports progress: classic Settings' status line or the OneClient Data page. */
    interface Status { void show(Component message, ChatFormatting color); }

    private SettingsBackupActions() {}
    static void backup(SettingsScreen screen) { backup(screen::showStatus); }
    static void restore(SettingsScreen screen) { restore(screen, screen::showStatus, SettingsBackupActions::reopenSettings); }

    static void backup(Status status) { choose(status, null); }

    /**
     * Asks, then restores a chosen backup over [parent]. [restored] reports the result once the
     * backup is applied; classic Settings reopens itself there to show the restored values.
     */
    static void restore(Screen parent, Status status, Status restored) {
        ScreenPopupHost.open(parent, new StyledConfirmPopupScreen(parent, Component.literal("Restore a backup?"),
            Component.literal("Choose a backup from one of your own devices. It will immediately replace your waypoints, presets and settings. Your current setup will be saved as a recovery copy."),
            yes -> { if (yes) choose(status, restored); }, Component.literal("Choose backup"), Component.literal("Cancel")));
    }

    private static void reopenSettings(Component message, ChatFormatting color) {
        SettingsScreen next = new SettingsScreen(null);
        Minecraft.getInstance().setScreen(next);
        next.showStatus(message, color);
    }

    /** Backs up, or restores when [restored] is set. */
    private static void choose(Status status, Status restored) {
        boolean restore = restored != null;
        Minecraft mc = Minecraft.getInstance();
        mc.options.save();
        WaypointsClient.saveConfig();
        WaypointsClient.saveWaypoints();
        WaypointStorage.flushPendingSaves();
        LabelPresetStore.save();
        WaypointTemplates.save();
        status.show(Component.literal("Opening backup dialog…"), ChatFormatting.GRAY);
        new Thread(() -> {
            try {
                BackupFileDialog.syncLastNativeDialogDirFromConfig();
                Path chosen = BackupFileDialog.openSettingsFileDialog(restore ? "Restore complete wWaypoints backup" : "Back up all wWaypoints data",
                    restore ? 0 : 1, restore ? null : "wwaypoints-backup-" + LocalDate.now() + ".zip");
                if (chosen == null) { mc.execute(() -> status.show(Component.literal("Canceled."), ChatFormatting.GRAY)); return; }
                if (restore) {
                    mc.execute(() -> {
                        try {
                            LiveBackupRestore.apply(chosen);
                            restored.show(Component.literal("Backup restored. Recovery copies: wwaypoints-backups."), ChatFormatting.GREEN);
                        } catch (Exception error) {
                            restored.show(Component.literal("Restore failed: " + error.getMessage()), ChatFormatting.RED);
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
                            status.show(Component.literal("Complete backup saved: " + output.getFileName()), ChatFormatting.GREEN);
                        } catch (Exception error) {
                            status.show(Component.literal("Backup failed: " + error.getMessage()), ChatFormatting.RED);
                        }
                    });
                }
            } catch (Exception e) {
                mc.execute(() -> status.show(Component.literal("Backup operation failed: " + e.getMessage()), ChatFormatting.RED));
            }
        }, "wwaypoints-full-backup").start();
    }
}
