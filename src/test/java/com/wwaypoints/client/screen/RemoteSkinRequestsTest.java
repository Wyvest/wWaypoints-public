package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class RemoteSkinRequestsTest {
	@Test void preloadedSkinAndRepeatedRenderingShareOneRequest() {
		RemoteSkinRequests requests = new RemoteSkinRequests();
		UUID id = UUID.randomUUID();
		AtomicInteger attempts = new AtomicInteger(), accepted = new AtomicInteger();
		CompletableFuture<String> pending = new CompletableFuture<>();
		Runnable request = () -> requests.request(id, () -> {
			attempts.incrementAndGet(); return pending;
		}, skin -> { assertEquals("real skin", skin); accepted.incrementAndGet(); }, error -> fail(error));
		request.run();
		for (int frame = 0; frame < 100; frame++) request.run();
		pending.complete("real skin");
		request.run();
		assertEquals(1, attempts.get());
		assertEquals(1, accepted.get());
	}

	@Test void synchronousFailureNeverStartsPeriodicRetriesFromRendering() {
		RemoteSkinRequests requests = new RemoteSkinRequests();
		UUID id = UUID.randomUUID();
		AtomicInteger attempts = new AtomicInteger(), failures = new AtomicInteger();
		Runnable attempt = () -> requests.request(id, () -> {
			attempts.incrementAndGet();
			throw new NoSuchMethodError("custom skin provider");
		}, value -> fail("failed load accepted"), error -> failures.incrementAndGet());
		attempt.run();
		attempt.run();
		assertEquals(1, attempts.get());
		for (int frame = 0; frame < 10_000; frame++) attempt.run();
		assertEquals(1, attempts.get());
		assertEquals(1, failures.get());
	}

	@Test void pendingAndEmptyResultsDoNotFloodTheProvider() {
		RemoteSkinRequests requests = new RemoteSkinRequests();
		UUID id = UUID.randomUUID();
		AtomicInteger attempts = new AtomicInteger();
		CompletableFuture<String> first = new CompletableFuture<>();
		Runnable attempt = () -> requests.request(id, () -> {
			attempts.incrementAndGet(); return first;
		}, value -> fail("empty load accepted"), error -> fail(error));
		attempt.run();
		attempt.run();
		assertEquals(1, attempts.get());
		first.complete(null);
		attempt.run();
		assertEquals(1, attempts.get());
		for (int frame = 0; frame < 10_000; frame++) attempt.run();
		assertEquals(1, attempts.get());
	}

	@Test void asynchronousFailureStopsRequestsForThatUuidWhileOtherFacesLoad() {
		RemoteSkinRequests requests = new RemoteSkinRequests();
		UUID id = UUID.randomUUID();
		CompletableFuture<String> first = new CompletableFuture<>();
		AtomicInteger failures = new AtomicInteger(), accepted = new AtomicInteger();
		requests.request(id, () -> first, value -> fail("failed load accepted"), error -> failures.incrementAndGet());
		first.completeExceptionally(new IllegalStateException("offline"));
		requests.request(id, () -> CompletableFuture.completedFuture("real skin"), value -> {
			fail("a failed UUID must not retry on another frame");
		}, error -> fail(error));
		requests.request(UUID.randomUUID(), () -> CompletableFuture.completedFuture("real skin"), value -> {
			assertEquals("real skin", value); accepted.incrementAndGet();
		}, error -> fail(error));
		assertEquals(1, failures.get());
		assertEquals(1, accepted.get());
	}
}
