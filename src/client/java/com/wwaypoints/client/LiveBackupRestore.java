package com.wwaypoints.client;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.Minecraft;
import java.io.IOException;
import java.nio.file.*;

/** Client-thread transaction: retire callbacks, drain saves, swap, replace loaded state, commit. */
public final class LiveBackupRestore {
    private static volatile long generation;
    private LiveBackupRestore() {}
    public static ModConfig reloadStores() {
        WaypointSaveQueue.forgetFailedSaves();
        CustomIcons.invalidateAll();
        WaypointColors.reload();
        LabelPresetStore.clearCacheForFactoryReset();
        return StartupStateService.load(ConfigStorage.load());
    }
    public static void reloadNativeState(ModKeybindings bindings) {
        bindings.reloadPresetCreateKeybindings();
        BackupKeybindings.reloadSnapshot();
        BackupKeybindings.restorePending(Minecraft.getInstance(), bindings.allMappings());
        WaypointMenuContextService.clearAll();
        WaypointsClient.clearProjectedRenderWaypoints();
    }
    public static long generation() { return generation; }

    public static void apply(Path archive) throws IOException {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread()) throw new IllegalStateException("Restore requires the client thread.");
        // Closing editors commits their current edits before the recovery snapshot is taken.
        client.setScreen(null);
        client.options.save();
        WaypointsClient.saveConfig();
        WaypointsClient.saveWaypoints();
        WaypointStorage.flushPendingSaves();
        LabelPresetStore.save();
        WaypointTemplates.save();
        Path game = ModPaths.gameDir().toAbsolutePath().normalize();
        FullBackupRestore.schedule(game, archive);
        generation++;
        WaypointSharingService.get().onWorldDisconnect();
        byte[] options = Files.readAllBytes(game.resolve("options.txt"));
        try {
            FullBackupRestore.applyPending(game, () -> {
                WaypointsClient.reloadBackupState();
                WaypointStorage.flushPendingSaves();
            });
        } catch (IOException | RuntimeException failure) {
            Files.write(game.resolve("options.txt"), options);
            client.options.load();
            throw failure;
        }
    }
}
