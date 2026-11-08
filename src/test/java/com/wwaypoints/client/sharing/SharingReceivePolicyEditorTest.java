package com.wwaypoints.client.sharing;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingReceivePolicyEditorTest {
    private static final SharingReceivePolicy BASE = new SharingReceivePolicy("blacklist", List.of());
    private static final SharingReceivePolicy.Player PLAYER = new SharingReceivePolicy.Player("0123456789abcdef0123456789abcdef", "Player");
    private final List<SharingReceivePolicy> writes = new ArrayList<>();
    private final List<CompletableFuture<SharingReceivePolicy>> replies = new ArrayList<>();
    private boolean current = true;
    private int acknowledgements;
    private SharingReceivePolicyEditor editor() {
        var editor = new SharingReceivePolicyEditor(() -> CompletableFuture.completedFuture(BASE), value -> {
            writes.add(value);
            var reply = new CompletableFuture<SharingReceivePolicy>();
            replies.add(reply);
            return reply;
        }, Runnable::run, () -> current, () -> acknowledgements++);
        editor.load();
        return editor;
    }

    @Test void rapidEditsAreImmediateAndCoalescedWithoutStaleAcknowledgement() {
        var editor = editor();
        editor.edit(BASE.withMode(true));
        editor.edit(editor.policy().add(PLAYER));
        editor.edit(editor.policy().withMode(false));
        var latest = editor.policy();
        assertEquals(1, writes.size());
        replies.get(0).complete(writes.get(0));
        assertEquals(latest, editor.policy());
        assertEquals(List.of(BASE.withMode(true), latest), writes);
        assertTrue(editor.dirty());
        replies.get(1).complete(latest);
        assertFalse(editor.dirty());
        assertFalse(editor.saving());
        assertEquals(2, acknowledgements);
    }

    @Test void failureRetainsDraftAndExplicitRetryUsesLatestSnapshot() {
        var editor = editor();
        editor.edit(BASE.add(PLAYER));
        replies.get(0).completeExceptionally(new IllegalStateException("Offline"));
        assertTrue(editor.dirty());
        assertFalse(editor.saving());
        assertEquals(BASE.add(PLAYER), editor.policy());
        assertTrue(editor.status().contains("Not synced"));
        assertEquals(1, writes.size());
        editor.retry();
        replies.get(1).complete(writes.get(1));
        assertFalse(editor.dirty());
    }

    @Test void newerDraftStillUploadsWhenOlderWriteFails() {
        var editor = editor();
        editor.edit(BASE.withMode(true));
        editor.edit(BASE.add(PLAYER));
        replies.get(0).completeExceptionally(new IllegalStateException("Offline"));
        assertEquals(2, writes.size());
        assertEquals(BASE.add(PLAYER), writes.get(1));
    }

    @Test void retiredAccountCannotAcknowledgeOrDispatchQueuedEdits() {
        var editor = editor();
        editor.edit(BASE.withMode(true));
        editor.edit(BASE.add(PLAYER));
        current = false;
        replies.get(0).complete(writes.get(0));
        assertEquals(1, writes.size());
        assertEquals(0, acknowledgements);
        editor.retry();
        editor.edit(BASE);
        assertEquals(BASE.add(PLAYER), editor.policy());
    }

    @Test void repeatedLoadsDoNotDiscardAnUnsyncedDraft() {
        var editor = editor();
        editor.edit(BASE.withMode(true));
        editor.load();
        assertEquals(BASE.withMode(true), editor.policy());
        assertTrue(editor.dirty());
    }

    @Test void backgroundRefreshCannotReplaceAnEditOrItsAcknowledgement() {
        var refresh = new CompletableFuture<SharingReceivePolicy>();
        var reads = new java.util.ArrayDeque<CompletableFuture<SharingReceivePolicy>>();
        reads.add(CompletableFuture.completedFuture(BASE));
        reads.add(refresh);
        var editor = new SharingReceivePolicyEditor(reads::remove,
            value -> CompletableFuture.completedFuture(value), Runnable::run, () -> current, () -> {});
        editor.load();
        editor.load();
        assertEquals(BASE, editor.policy());
        editor.edit(BASE.withMode(true));
        refresh.complete(BASE);
        assertEquals(BASE.withMode(true), editor.policy());
        assertFalse(editor.dirty());
    }

    @Test void everyoneDefaultsOnAndPreventionRestoresTheCompleteList() {
        var editor = editor();
        assertTrue(editor.allowsEveryone());
        editor.allowEveryone(false);
        assertFalse(editor.allowsEveryone());
        assertEquals(BASE, editor.policy());
        assertTrue(writes.isEmpty());
        editor.edit(editor.policy().add(PLAYER));
        var prevention = editor.policy();
        var remembered = new ArrayList<SharingReceivePolicy>();
        editor.preventionMemory(null, value -> { remembered.add(value); return true; });
        editor.allowEveryone(true);
        assertTrue(editor.allowsEveryone());
        assertEquals(BASE, editor.policy());
        assertEquals(List.of(prevention), remembered);
        editor.allowEveryone(false);
        assertEquals(prevention, editor.policy());
        assertFalse(editor.allowsEveryone());
        replies.get(0).complete(writes.get(0));
        assertEquals(prevention, writes.get(1));
    }

    @Test void emptyBlockListStaysExpandedWhileConfiguringPrevention() {
        var editor = editor();
        editor.allowEveryone(false);
        editor.edit(BASE);
        assertFalse(editor.allowsEveryone());
        replies.get(0).complete(writes.get(0));
        assertFalse(editor.allowsEveryone());
        editor.allowEveryone(true);
        assertTrue(editor.allowsEveryone());
    }

    @Test void memoryFailureNeverClearsBackendRestrictions() {
        var editor = editor();
        editor.edit(BASE.add(PLAYER));
        editor.preventionMemory(null, value -> false);
        editor.allowEveryone(true);
        assertFalse(editor.allowsEveryone());
        assertEquals(BASE.add(PLAYER), editor.policy());
        assertEquals(1, writes.size());
        assertTrue(editor.status().contains("unchanged"));
    }

    @Test void storedPreventionSurvivesNewEditor() {
        var editor = editor();
        var saved = BASE.add(PLAYER);
        editor.preventionMemory(saved, value -> true);
        editor.allowEveryone(false);
        assertEquals(saved, editor.policy());
        assertFalse(editor.allowsEveryone());
    }

    @Test void togglingAnEmptyBlockListOnlyChangesDisclosure() {
        var editor = editor();
        editor.allowEveryone(false);
        long generation = editor.preventionGeneration();
        editor.allowEveryone(true);
        editor.allowEveryone(false);
        assertEquals(BASE, editor.policy());
        assertFalse(editor.allowsEveryone());
        assertTrue(editor.preventionGeneration() > generation);
        assertTrue(writes.isEmpty());
    }
}
