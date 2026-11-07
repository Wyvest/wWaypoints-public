package com.wwaypoints.client;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;

/** Journaled disk replacement; startup recovery also finishes interrupted live restores. */
public final class FullBackupRestore {
    private static boolean checked;
    private FullBackupRestore() {}
    private static Path request(Path game) { return game.resolve(".wwaypoints-restore"); }

    public static synchronized Path schedule(Path game, Path archive) throws IOException {
        Path request = request(game);
        if (Files.exists(request)) throw new IOException("A restore is already pending recovery.");
        Path preparing = Files.createTempDirectory(game, ".wwaypoints-restore-preparing-");
        try {
            Path copy = preparing.resolve("backup.zip");
            if (Files.size(archive) > FullBackupArchive.MAX_TOTAL + 8 * 1024 * 1024) throw new IOException("Backup archive is too large.");
            Files.copy(archive, copy);
            FullBackupArchive.extract(copy, preparing.resolve("validated"));
            FullBackupArchive.deleteTree(preparing.resolve("validated"));
            Files.writeString(preparing.resolve("ready"), "Restore this validated archive before loading user data.");
            Files.move(preparing, request);
            return request;
        } finally { FullBackupArchive.deleteTree(preparing); }
    }

    public static synchronized void beforeLoad() {
        if (checked) return;
        checked = true;
        try { applyPending(ModPaths.gameDir().toAbsolutePath().normalize()); }
        catch (IOException e) {
            // Failing closed prevents legacy loaders/default creation from replacing an interrupted restore.
            throw new IllegalStateException("wWaypoints restore could not finish safely. Original files are preserved; see .wwaypoints-restore.", e);
        }
    }

    public static void applyPending(Path game) throws IOException { applyPending(game, () -> {}); }

    static void applyPending(Path game, Runnable reload) throws IOException {
        Path request = request(game), live = game.resolve("wwaypoints"), rollback = request.resolve("original");
        if (!Files.exists(request)) return;
        if (!Files.exists(request.resolve("ready"))) {
            finishCommitted(game, request, rollback);
            return;
        }
        FullBackupArchive.checkParents(game, request);
        // An interrupted transaction always rolls back before retrying. Never load a partial tree.
        if (Files.exists(rollback)) {
            FullBackupArchive.deleteTree(live);
            Files.move(rollback, live);
        }
        Path stage = request.resolve("staged");
        FullBackupArchive.deleteTree(stage);
        FullBackupArchive.extract(request.resolve("backup.zip"), stage);
        // Keep device-local authentication/transport files; archives never supply them.
        if (Files.exists(live)) try (var files = Files.walk(live)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                FullBackupArchive.checkParents(live, file);
                String name = live.relativize(file).toString().replace('\\', '/');
                boolean portable = FullBackupArchive.allowed(name);
                if (portable && FullBackupArchive.legacyPath(name))
                    portable = Files.size(file) <= FullBackupArchive.MAX_FILE && FullBackupArchive.legacyContent(Files.readAllBytes(file));
                if (!portable) {
                    Path target = stage.resolve(name);
                    Files.createDirectories(target.getParent());
                    Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        Path recovery = game.resolve("wwaypoints-backups").resolve("before-restore-" + Instant.now().toEpochMilli() + ".zip");
        FullBackupArchive.createRecovery(live, recovery);
        Files.writeString(request.resolve("recovery-name"), recovery.getFileName().toString());
        boolean existed = Files.exists(live);
        if (existed) Files.move(live, rollback);
        try {
            Files.move(stage, live);
            reload.run();
            Files.delete(request.resolve("ready"));
        } catch (IOException | RuntimeException e) {
            WaypointStorage.flushPendingSaves();
            FullBackupArchive.deleteTree(live);
            if (existed) Files.move(rollback, live);
            try { reload.run(); FullBackupArchive.deleteTree(request); } catch (RuntimeException recoveryFailure) { e.addSuppressed(recoveryFailure); }
            throw e;
        }
        try { finishCommitted(game, request, rollback); }
        catch (IOException cleanup) {
            // Disk and loaded state have committed. Never undo only the native options now.
            org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Backup restored; original-tree cleanup will retry at startup", cleanup);
        }
    }

    private static void finishCommitted(Path game, Path request, Path rollback) throws IOException {
        if (Files.exists(rollback)) {
            if (!Files.isDirectory(game.resolve("wwaypoints"))) throw new IOException("Interrupted restore is missing live data.");
            String name = Files.readString(request.resolve("recovery-name"));
            if (!name.matches("before-restore-[0-9]+\\.zip")) throw new IOException("Invalid recovery journal.");
            Path destination = game.resolve("wwaypoints-backups").resolve(name + ".original");
            Files.createDirectories(destination.getParent());
            Files.move(rollback, destination);
        }
        FullBackupArchive.deleteTree(request);
    }
}
