package com.wwaypoints.client.skin;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkinResponseBodyTest {
    private final AtomicInteger requested = new AtomicInteger();
    private final AtomicBoolean cancelled = new AtomicBoolean();

    @Test void stopsTheTransferAsSoonAsTheLimitIsExceeded() {
        var subscriber = subscribe();
        CompletableFuture<byte[]> body = subscriber.getBody().toCompletableFuture();
        subscriber.onNext(List.of(ByteBuffer.allocate(SkinResponseBody.MAX_BYTES)));
        assertFalse(cancelled.get());
        assertFalse(body.isDone());

        subscriber.onNext(List.of(ByteBuffer.allocate(1)));

        assertTrue(cancelled.get());
        assertTrue(body.isCompletedExceptionally());
        assertEquals(2, requested.get(), "Nothing more is requested after the limit");
    }

    @Test void returnsASkinWithinTheLimitUnchanged() {
        var subscriber = subscribe();
        subscriber.onNext(List.of(ByteBuffer.wrap(new byte[]{1, 2}), ByteBuffer.wrap(new byte[]{3})));
        subscriber.onNext(List.of(ByteBuffer.wrap(new byte[]{4})));
        subscriber.onComplete();

        assertArrayEquals(new byte[]{1, 2, 3, 4}, subscriber.getBody().toCompletableFuture().join());
        assertFalse(cancelled.get());
    }

    private java.net.http.HttpResponse.BodySubscriber<byte[]> subscribe() {
        var subscriber = SkinResponseBody.handler().apply(null);
        subscriber.onSubscribe(new Flow.Subscription() {
            @Override public void request(long count) { requested.addAndGet((int)count); }
            @Override public void cancel() { cancelled.set(true); }
        });
        return subscriber;
    }
}
