package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.Path;
import java.util.List;

/** Library actions now use account delivery; full setup files belong to Data backups. */
final class PresetLibraryImportExport {
    private PresetLibraryImportExport() {}
    static void sharePreset(PresetLibraryScreen screen, LabelPreset preset) {
        if (screen == null || preset == null) return;
        screen.commitInlineRename();
        Screen parent = popupParent(screen);
        ScreenPopupHost.open(parent, new PresetSendScreen(parent, preset));
    }
    static void browseImportPreset(PresetLibraryScreen screen) { openRequests(screen); }
    static void openRequests(PresetLibraryScreen screen) {
        screen.closeImportModal();
        screen.setStatus("Incoming invitations appear above My presets for two minutes.", UiTheme.textMuted());
    }
    private static Screen popupParent(PresetLibraryScreen screen) {
        // Embedded rows use the settings screen's transform and cannot render on their own.
        return screen.embeddedMode ? screen.parent : screen;
    }
    static void onFilesDrop(PresetLibraryScreen screen, List<Path> paths) {
        screen.setStatus("Preset files are no longer imported. Ask the sender to share a preset to your Minecraft account, or restore a complete backup in Data.", UiTheme.textMuted());
    }
}
