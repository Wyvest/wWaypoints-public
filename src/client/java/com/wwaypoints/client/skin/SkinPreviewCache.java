package com.wwaypoints.client.skin;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** Client-thread cache; asynchronous results retain ownership even after eviction. */
final class SkinPreviewCache<T> {
    private final LinkedHashMap<String, Entry<T>> entries = new LinkedHashMap<>(16, .75f, true);
    private final int capacity;
    private final int maxPending;
    private final Function<String, CompletableFuture<T>> fetch;
    private final Consumer<T> release;
    private final LongSupplier clock;
    private final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger();

    SkinPreviewCache(int capacity, int maxPending, Function<String, CompletableFuture<T>> fetch,
                     Consumer<T> release, LongSupplier clock) {
        this.capacity = capacity;
        this.maxPending = maxPending;
        this.fetch = fetch;
        this.release = release;
        this.clock = clock;
    }

    T peek(String key) {
        Entry<T> entry = current(key);
        return entry == null ? null : value(entry);
    }

    T get(String key) {
        Entry<T> entry = current(key);
        if (entry == null) {
            if (pending.get() >= maxPending) return null;
            pending.incrementAndGet();
            CompletableFuture<T> future;
            try { future = fetch.apply(key); }
            catch (RuntimeException failure) { future = CompletableFuture.failedFuture(failure); }
            future.whenComplete((value, error) -> pending.decrementAndGet());
            entry = new Entry<>(clock.getAsLong(), future);
            entries.put(key, entry);
            if (entries.size() > capacity) {
                var oldest = entries.entrySet().iterator();
                retire(oldest.next().getValue());
                oldest.remove();
            }
        }
        return value(entry);
    }

    boolean fallbackReady(String key) {
        Entry<T> entry = current(key);
        return entry == null || entry.future.isDone() && value(entry) == null
            || !entry.future.isDone() && clock.getAsLong() - entry.started >= 750_000_000L;
    }

    private Entry<T> current(String key) {
        Entry<T> entry = entries.get(key);
        if (entry != null && entry.future.isDone()) {
            long lifetime = value(entry) == null ? 30_000_000_000L : 900_000_000_000L;
            if (clock.getAsLong() - entry.started >= lifetime) {
                entries.remove(key);
                retire(entry);
                return null;
            }
        }
        return entry;
    }

    private T value(Entry<T> entry) {
        try { return entry.future.getNow(null); }
        catch (CompletionException | java.util.concurrent.CancellationException failure) { return null; }
    }

    private void retire(Entry<T> entry) {
        entry.future.thenAccept(value -> { if (value != null) release.accept(value); });
    }

    private record Entry<T>(long started, CompletableFuture<T> future) { }
}
