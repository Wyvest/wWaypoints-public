package com.wwaypoints.client.skin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/** Reads a skin PNG response and cancels the transfer as soon as it exceeds {@link #MAX_BYTES}. */
public final class SkinResponseBody implements HttpResponse.BodySubscriber<byte[]> {
    public static final int MAX_BYTES = 65_536;

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();
    private Flow.Subscription subscription;

    private SkinResponseBody() { }

    public static HttpResponse.BodyHandler<byte[]> handler() {
        return response -> new SkinResponseBody();
    }

    @Override public CompletionStage<byte[]> getBody() { return body; }

    @Override public void onSubscribe(Flow.Subscription subscription) {
        this.subscription = subscription;
        subscription.request(1);
    }

    @Override public void onNext(List<ByteBuffer> buffers) {
        if (body.isDone()) return;
        for (ByteBuffer buffer : buffers) {
            if (buffer.remaining() > MAX_BYTES - bytes.size()) {
                subscription.cancel();
                body.completeExceptionally(new IOException("Skin response is too large"));
                return;
            }
            byte[] part = new byte[buffer.remaining()];
            buffer.get(part);
            bytes.writeBytes(part);
        }
        subscription.request(1);
    }

    @Override public void onError(Throwable failure) { body.completeExceptionally(failure); }

    @Override public void onComplete() { body.complete(bytes.toByteArray()); }
}
