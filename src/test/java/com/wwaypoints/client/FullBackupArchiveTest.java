package com.wwaypoints.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;

class FullBackupArchiveTest {
    @TempDir Path temp;
    Path data(String name) throws Exception {
        Path root = temp.resolve(name).resolve("wwaypoints");
        Files.createDirectories(root.resolve("config"));
        Files.writeString(root.resolve("config/wwaypoints.json"), "{\"saveMigrationVersion\":1,\"scaleCurvesTunedV3\":true,\"scaleAnchorsInstalledV1\":true,\"scaleAnchorsInstalledV2\":true}");
        Files.writeString(root.resolve("config/wwaypoints_label_presets.json"), "{\"formatVersion\":1,\"myPresets\":[{\"id\":\"mine\",\"name\":\"Modified built-in\",\"composition\":{},\"globals\":{}}]}");
        Files.writeString(root.resolve("config/wwaypoints_templates.json"), "{\"formatVersion\":1,\"templates\":[]}");
        return root;
    }
    @Test void unapprovedBackupNameKeepsTheOlderArchive() throws Exception {
        Path source = data("source"), zip = Files.writeString(temp.resolve("older.zip"), "older");
        assertThrows(FileAlreadyExistsException.class, () -> FullBackupArchive.create(source, zip, false));
        assertEquals("older", Files.readString(zip));
        FullBackupArchive.create(source, temp.resolve("new.zip"), false);
        FullBackupArchive.create(source, zip, true);
        for (String name : List.of("new.zip", "older.zip")) FullBackupArchive.extract(temp.resolve(name), temp.resolve(name + "-stage"));
        try (var files = Files.list(temp)) { assertTrue(files.noneMatch(file -> file.toString().endsWith(".tmp"))); }
    }
    @Test void cleanupFailureRetainsCommittedLiveStateAndRecoveryJournal() throws Exception {
        Path source = data("cleanup-source"), original = data("cleanup-game"), game = original.getParent();
        Files.writeString(original.resolve("config/wwaypoints.json"), "{\"showDistance\":false}");
        Path zip = temp.resolve("cleanup.zip"); FullBackupArchive.create(source, zip);
        FullBackupRestore.schedule(game, zip);
        Path request = game.resolve(".wwaypoints-restore");
        FullBackupRestore.applyPending(game, () -> {
            assertDoesNotThrow(() -> Files.createDirectory(game.resolve("wwaypoints-backups")
                .resolve(Files.readString(request.resolve("recovery-name")) + ".original")));
        });
        assertFalse(Files.exists(request.resolve("ready")));
        assertTrue(Files.exists(request.resolve("original/config/wwaypoints.json")));
        assertEquals(Files.readString(source.resolve("config/wwaypoints.json")), Files.readString(original.resolve("config/wwaypoints.json")));
        Path obstruction = game.resolve("wwaypoints-backups").resolve(Files.readString(request.resolve("recovery-name")) + ".original");
        Files.delete(obstruction);
        FullBackupRestore.applyPending(game);
        assertFalse(Files.exists(request));
    }
    @Test void failedLiveReloadRollsBackAndCancelsPendingApply() throws Exception {
        Path source = data("restore-source"), original = data("restore-game");
        Files.writeString(original.resolve("config/wwaypoints.json"), "{\"showDistance\":false}");
        Path zip = temp.resolve("live.zip"); FullBackupArchive.create(source, zip);
        Path game = original.getParent();
        FullBackupRestore.schedule(game, zip);
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        assertThrows(IllegalStateException.class, () -> FullBackupRestore.applyPending(game, () -> {
            if (calls.incrementAndGet() == 1) throw new IllegalStateException("native reload failure");
            assertEquals("{\"showDistance\":false}", assertDoesNotThrow(() -> Files.readString(original.resolve("config/wwaypoints.json"))));
        }));
        assertEquals(2, calls.get());
        assertFalse(Files.exists(game.resolve(".wwaypoints-restore")));
    }
    @Test void completeRoundtripIncludesNativeAndLegacyAndEverySupportedIconButNoCredentials() throws Exception {
        Path source = data("source"), zip = temp.resolve("backup.zip");
        Files.createDirectories(source.resolve("Worlds/Servers/test"));
        Files.writeString(source.resolve("Worlds/Servers/test/minecraft_overworld.json"), "{\"schema\":\"wwaypoints.dimension\",\"format\":11,\"items\":[],\"v11Clumps\":[]}");
        Files.writeString(source.resolve("old-server.json"), "{\"version\":6,\"waypoints\":[]}");
        Files.writeString(source.resolve("credentials.json"), "{\"token\":\"excluded\"}");
        Files.writeString(source.resolve("config/sharing-session.json"), "{\"token\":\"excluded\"}");
        Files.createDirectories(source.resolve("config/Custom Icons"));
        for (String extension : List.of("png","jpg","jpeg","bmp","gif","tga")) Files.write(source.resolve("config/Custom Icons/icon."+extension), new byte[]{1,2,3});
        FullBackupArchive.create(source, zip);
        Path stage = temp.resolve("stage"); FullBackupArchive.extract(zip, stage);
        assertFalse(Files.exists(stage.resolve("credentials.json")));
        assertFalse(Files.exists(stage.resolve("config/sharing-session.json")));
        try (var paths = Files.walk(stage)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                if (file.equals(stage.resolve(BackupKeybindings.FILE))) {
                    assertEquals("{}", Files.readString(file));
                } else assertArrayEquals(Files.readAllBytes(source.resolve(stage.relativize(file))), Files.readAllBytes(file));
            }
        }
        for (String extension : List.of("png","jpg","jpeg","bmp","gif","tga")) assertTrue(Files.exists(stage.resolve("config/Custom Icons/icon."+extension)));
        assertTrue(Files.exists(stage.resolve("old-server.json")));
    }
    @Test void restoreFreshPartialAndCompleteKeepsExactRecoveryAndCompleteRecoveryIsRestorable() throws Exception {
        Path original = data("source"), zip = temp.resolve("backup.zip"); FullBackupArchive.create(original, zip);
        for (String kind : List.of("fresh", "partial", "complete")) {
            Path game = temp.resolve(kind); Files.createDirectories(game);
            if (kind.equals("partial")) {Files.createDirectories(game.resolve("wwaypoints/config")); Files.writeString(game.resolve("wwaypoints/config/wwaypoints.json"), "broken original");}
            if (kind.equals("complete")) {
                Path local = data(kind);
                Files.writeString(local.resolve("config/sharing-session.json"), "local-session");
                Files.writeString(local.resolve("credentials.json"), "local-credentials");
            }
            FullBackupRestore.schedule(game, zip); FullBackupRestore.applyPending(game);
            assertArrayEquals(Files.readAllBytes(original.resolve("config/wwaypoints.json")), Files.readAllBytes(game.resolve("wwaypoints/config/wwaypoints.json")));
            assertFalse(Files.exists(game.resolve(".wwaypoints-restore")));
            if (kind.equals("complete")) {
                assertEquals("local-session", Files.readString(game.resolve("wwaypoints/config/sharing-session.json")));
                assertEquals("local-credentials", Files.readString(game.resolve("wwaypoints/credentials.json")));
            }
            try (var backups=Files.list(game.resolve("wwaypoints-backups"))) {
                Path recovery = backups.filter(p->p.toString().endsWith(".zip")).findFirst().orElseThrow();
                if (kind.equals("complete")) FullBackupArchive.extract(recovery, temp.resolve("recover-complete"));
                if (kind.equals("partial")) assertEquals("broken original", Files.readString(recovery.resolveSibling(recovery.getFileName()+".original").resolve("config/wwaypoints.json")));
            }
        }
    }
    @Test void archiveCarriesModKeysWithoutCarryingOtherMinecraftPreferences() throws Exception {
        Path source = data("source"), zip = temp.resolve("backup.zip");
        Files.writeString(source.getParent().resolve("options.txt"), "soundCategory_master:0.37\nkey_key.forward:key.keyboard.w\nkey_key.wwaypoints.open_menu:key.keyboard.l\n");
        FullBackupArchive.create(source, zip);
        Path stage = temp.resolve("stage");
        FullBackupArchive.extract(zip, stage);
        var keys = com.google.gson.JsonParser.parseString(Files.readString(stage.resolve(BackupKeybindings.FILE))).getAsJsonObject();
        assertEquals(Set.of("key.wwaypoints.open_menu"), keys.keySet());
        assertEquals("key.keyboard.l", keys.get("key.wwaypoints.open_menu").getAsString());
        assertFalse(Files.exists(stage.resolve("options.txt")));
    }
    @Test void committedCleanupInterruptionCanFinishAndAnotherRestoreCanBeScheduled() throws Exception {
        Path source=data("source"), zip=temp.resolve("backup.zip"); FullBackupArchive.create(source,zip);
        Path live=data("game"), game=live.getParent(); FullBackupRestore.schedule(game,zip);
        Path request=game.resolve(".wwaypoints-restore");
        Files.writeString(request.resolve("recovery-name"),"before-restore-123.zip");
        Files.move(live,request.resolve("original"));
        FullBackupArchive.extract(zip,live); Files.delete(request.resolve("ready"));
        FullBackupRestore.applyPending(game);
        assertTrue(Files.exists(game.resolve("wwaypoints-backups/before-restore-123.zip.original/config/wwaypoints.json")));
        FullBackupRestore.schedule(game,zip);
    }
    @Test void checksummedButMalformedCoreIsRejectedBeforeReplacement() throws Exception {
        Path source=data("malformed-source");
        Files.writeString(source.resolve("config/wwaypoints.json"), "{\"saveMigrationVersion\":\"bad\"}");
        Path recovery=temp.resolve("incomplete.zip"); FullBackupArchive.createRecovery(source,recovery);
        Path forged=temp.resolve("forged.zip");
        try(ZipFile input=new ZipFile(recovery.toFile());ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(forged))) {
            var entries=input.entries();while(entries.hasMoreElements()) {
                var entry=entries.nextElement(); byte[] bytes=input.getInputStream(entry).readAllBytes();
                if(entry.getName().equals("manifest.json")) {
                    var manifest=com.google.gson.JsonParser.parseString(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                    manifest.addProperty("complete",true); bytes=manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                out.putNextEntry(new ZipEntry(entry.getName()));out.write(bytes);out.closeEntry();
            }
        }
        Path live=data("malformed-destination");byte[] before=Files.readAllBytes(live.resolve("config/wwaypoints.json"));
        assertThrows(IOException.class,()->FullBackupRestore.schedule(live.getParent(),forged));
        assertArrayEquals(before,Files.readAllBytes(live.resolve("config/wwaypoints.json")));
    }
    @Test void traversalAndTamperFailBeforeLiveMutation() throws Exception {
        Path source=data("source"),zip=temp.resolve("backup.zip");FullBackupArchive.create(source,zip);
        Path evil=temp.resolve("evil.zip");
        try(ZipFile input=new ZipFile(zip.toFile());ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(evil))) {
            var entries=input.entries();while(entries.hasMoreElements()){var entry=entries.nextElement();out.putNextEntry(new ZipEntry(entry.getName()));out.write(input.getInputStream(entry).readAllBytes());out.closeEntry();}
            out.putNextEntry(new ZipEntry("data/../escape.json"));out.write("{}".getBytes());out.closeEntry();
        }
        Path live=data("game");byte[] before=Files.readAllBytes(live.resolve("config/wwaypoints.json"));
        assertThrows(IOException.class,()->FullBackupRestore.schedule(live.getParent(),evil));
        assertArrayEquals(before,Files.readAllBytes(live.resolve("config/wwaypoints.json")));
        assertFalse(Files.exists(temp.resolve("escape.json")));
        assertFalse(Files.exists(live.getParent().resolve(".wwaypoints-restore")));
    }
}
