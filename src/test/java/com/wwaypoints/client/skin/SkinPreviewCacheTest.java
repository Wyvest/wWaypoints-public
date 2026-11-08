package com.wwaypoints.client.skin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkinPreviewCacheTest {
    @Test void repeatedFramesSharePendingRequestAndCachedResult() {
        AtomicInteger requests = new AtomicInteger();
        CompletableFuture<String> future = new CompletableFuture<>();
        var cache = new SkinPreviewCache<String>(4, 2, key -> { requests.incrementAndGet(); return future; }, v -> {}, () -> 0);
        for (int frame = 0; frame < 1000; frame++) assertNull(cache.get("player"));
        assertEquals(1, requests.get());
        assertFalse(cache.fallbackReady("player"));
        future.complete("skin");
        assertEquals("skin", cache.peek("player"));
        assertEquals("skin", cache.get("player"));
        assertFalse(cache.fallbackReady("player"));
        assertEquals(1, requests.get());
    }

    @Test void slowOrFailedProviderEnablesOfficialFallbackWithoutFrameRetries() {
        AtomicLong clock = new AtomicLong();
        AtomicInteger requests = new AtomicInteger();
        CompletableFuture<String> future = new CompletableFuture<>();
        var cache = new SkinPreviewCache<String>(4, 2, key -> { requests.incrementAndGet(); return future; }, v -> {}, clock::get);
        cache.get("player");
        clock.set(749_000_000L);
        assertFalse(cache.fallbackReady("player"));
        clock.set(750_000_000L);
        assertTrue(cache.fallbackReady("player"));
        future.completeExceptionally(new IllegalStateException("offline"));
        for (int frame = 0; frame < 1000; frame++) assertNull(cache.get("player"));
        assertTrue(cache.fallbackReady("player"));
        assertEquals(1, requests.get());
        clock.set(30_000_000_000L);
        cache.get("player");
        assertEquals(2, requests.get());
    }

    @Test void evictedPendingResultsAreReleasedAfterCompletion() {
        List<String> released = new ArrayList<>();
        CompletableFuture<String> first = new CompletableFuture<>();
        var cache = new SkinPreviewCache<String>(1, 2,
            key -> key.equals("first") ? first : CompletableFuture.completedFuture("second skin"), released::add, () -> 0);
        cache.get("first");
        assertEquals("second skin", cache.get("second"));
        first.complete("first skin");
        assertEquals(List.of("first skin"), released);
        assertNull(cache.peek("first"));
        assertEquals("second skin", cache.peek("second"));
    }

    @Test void cacheEvictsLeastRecentlyUsedTexturesAndRefreshesExpiredOnes() {
        List<String> released = new ArrayList<>();
        AtomicLong clock = new AtomicLong();
        var cache = new SkinPreviewCache<String>(2, 2, CompletableFuture::completedFuture, released::add, clock::get);
        cache.get("a"); cache.get("b"); cache.peek("a"); cache.get("c");
        assertEquals(List.of("b"), released);
        clock.set(900_000_000_000L);
        assertNull(cache.peek("a"));
        assertEquals(List.of("b", "a"), released);
        assertEquals("a", cache.get("a"));
    }

    @Test void concurrentLoadsAreBoundedAndFailuresDoNotConsumeSlots() {
        AtomicInteger requests = new AtomicInteger();
        CompletableFuture<String> first = new CompletableFuture<>();
        var cache = new SkinPreviewCache<String>(4, 1, key -> {
            requests.incrementAndGet(); return key.equals("a") ? first : CompletableFuture.completedFuture("skin");
        }, v -> {}, () -> 0);
        cache.get("a"); cache.get("b");
        assertEquals(1, requests.get());
        assertTrue(cache.fallbackReady("b"));
        first.completeExceptionally(new IllegalStateException("offline"));
        assertEquals("skin", cache.get("b"));
        assertEquals(2, requests.get());
    }

    @Test void evictingPendingRequestDoesNotFreeItsDownloadSlot() {
        AtomicInteger requests = new AtomicInteger();
        CompletableFuture<String> a = new CompletableFuture<>(), e = new CompletableFuture<>();
        var cache = new SkinPreviewCache<String>(4, 2, key -> {
            requests.incrementAndGet();
            return key.equals("a") ? a : key.equals("e") ? e : CompletableFuture.completedFuture(key);
        }, v -> {}, () -> 0);
        for (String key : List.of("a", "b", "c", "d", "e")) cache.get(key);
        assertNull(cache.peek("a"));
        cache.get("f");
        assertEquals(5, requests.get());
        a.complete("a");
        assertEquals("f", cache.get("f"));
        assertEquals(6, requests.get());
    }
}
