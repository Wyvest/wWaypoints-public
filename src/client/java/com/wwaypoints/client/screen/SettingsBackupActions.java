package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.*;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.time.LocalDate;

final class SettingsBackupActions {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(SettingsBackupActions.class);
    /** Where an action reports progress: classic Settings' status line or the OneClient Data page. */
    interface Status { void show(Component message, ChatFormatting color); }

    private SettingsBackupActions() {}
    static void backup(SettingsScreen screen) { backup(screen::showStatus); }
    static void restore(SettingsScreen screen) { restore(screen, screen::showStatus, (message, color) -> reopenSettings(screen, message, color)); }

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

    private static void reopenSettings(SettingsScreen screen, Component message, ChatFormatting color) {
        SettingsScreen next = new SettingsScreen(screen.parent, false);
        next.page = SettingsScreen.Page.IMPORT;
        next.importSubTab = screen.importSubTab;
        Minecraft.getInstance().setScreen(next);
        next.showStatus(message, color);
    }

    /** Backs up, or restores when [restored] is set. */
    private static void choose(Status status, Status restored) {
        boolean restore = restored != null;
        Minecraft mc = Minecraft.getInstance();
        mc.options.save();
        // A backup checks this again below, after the file is chosen.
        ConfigStorage.trySave(WaypointsClient.getConfig());
        saveOpenData();
        status.show(Component.literal("Opening backup dialog…"), ChatFormatting.GRAY);
        new Thread(() -> {
            try {
                BackupFileDialog.syncLastNativeDialogDirFromConfig();
                FileDialogPick chosen = BackupFileDialog.openSettingsFileDialog(restore ? "Restore complete wWaypoints backup" : "Back up all wWaypoints data",
                    restore ? 0 : 1, restore ? null : "wwaypoints-backup-" + LocalDate.now() + ".zip");
                if (!chosen.isPicked()) { mc.execute(() -> status.show(Component.literal("Canceled."), ChatFormatting.GRAY)); return; }
                if (restore) {
                    mc.execute(() -> restoreSelectedBackup(restored, chosen.path()));
                } else {
                    ExportFileUtil.Target output = ExportFileUtil.saveTarget(chosen, ".zip");
                    // Take a coherent explicit snapshot while client-thread mutations are paused.
                    mc.execute(() -> {
                        try {
                            if (!createBackup(output.path(), output.mayReplace(), SettingsBackupActions::saveOpenData)) {
                                status.show(Component.literal("Backup not made because your current settings could not be saved. Check that the wwaypoints folder is writable."), ChatFormatting.RED);
                                return;
                            }
                            status.show(Component.literal("Complete backup saved: " + output.path().getFileName()), ChatFormatting.GREEN);
                        } catch (FileAlreadyExistsException error) {
                            status.show(Component.literal(ExportFileUtil.alreadyExistsMessage(output.path())), ChatFormatting.RED);
                        } catch (Exception error) {
                            LOGGER.warn("Could not save the waypoint backup", error);
                            status.show(Component.literal("Backup failed. Check that the destination is writable and try again."), ChatFormatting.RED);
                        }
                    });
                }
            } catch (Exception e) {
                LOGGER.warn("Could not open the waypoint backup dialog", e);
                mc.execute(() -> status.show(Component.literal("Could not open the backup dialog."), ChatFormatting.RED));
            }
        }, "wwaypoints-full-backup").start();
    }

    /** Returns false without making a backup when it would contain older settings than the ones in use. */
    static boolean createBackup(Path output, boolean mayReplace, Runnable saveOtherData) throws java.io.IOException {
        if (!ConfigStorage.trySave(WaypointsClient.getConfig())) return false;
        saveOtherData.run();
        FullBackupArchive.create(ModPaths.baseDir(), output, mayReplace);
        return true;
    }

    private static void saveOpenData() {
        WaypointsClient.saveWaypoints();
        WaypointStorage.flushPendingSaves();
        LabelPresetStore.save();
        WaypointTemplates.save();
    }

    private static void restoreSelectedBackup(Status restored, Path chosen) {
        Component message;
        ChatFormatting color;
        try {
            LiveBackupRestore.apply(chosen);
            message = Component.literal("Backup restored. Recovery copies: wwaypoints-backups.");
            color = ChatFormatting.GREEN;
        } catch (Exception error) {
            LOGGER.warn("Could not restore the selected waypoint backup", error);
            message = Component.literal("Restore failed. Check that the backup ZIP is readable and try again.");
            color = ChatFormatting.RED;
        }
        restored.show(message, color);
    }
}
