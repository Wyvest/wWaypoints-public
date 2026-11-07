package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.wwaypoints.client.sharing.SharingAuthService;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeveloperCommandRegistrarTest {
	private final String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);
	@AfterEach void restore() {
		DeveloperPreviewState.reset();
		if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
	}
	@Test void normalLaunchHasNoDevCommandOrPreview() {
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		var dispatcher = new CommandDispatcher<Object>();
		DeveloperCommandRegistrar.register(dispatcher, () -> fail("Dev menu opened"));
		assertNull(dispatcher.getRoot().getChild("dev"));
		DeveloperPreviewState.setFreeUntil(LocalDate.of(2026, 10, 31));
		DeveloperPreviewState.setTrialPreview(true);
		DeveloperPreviewState.setMembershipPreview(DeveloperPreviewState.MembershipPreview.TIER3);
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		assertNull(DeveloperPreviewState.freeUntil());
		assertNull(DeveloperPreviewState.trialPreview());
		assertFalse(DeveloperPreviewState.membershipPreviewActive());
	}
	@Test void bareCommandOpensSettingsAndFormerPreviewSubcommandsAreRejected() throws Exception {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		var dispatcher = new CommandDispatcher<Object>();
		var opened = new AtomicInteger();
		DeveloperCommandRegistrar.register(dispatcher, opened::incrementAndGet);
		assertNotNull(dispatcher.getRoot().getChild("dev").getChild("templatepreview"));
		assertEquals(1, dispatcher.execute("dev", new Object()));
		assertEquals(1, opened.get());
		for (String old : new String[]{"patreon tier1", "trial on", "free until 2026-10-31", "sharing exhausted", "celebration swirl"}) {
			assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("dev " + old, new Object()));
		}
		assertEquals(1, opened.get());
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("dev", new Object()));
		assertEquals(1, opened.get());
	}
	@Test void previewsAreIndependentAndResetRestoresBackendPolicy() {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		DeveloperPreviewState.setTrialPreview(true);
		DeveloperPreviewState.setFreeUntil(LocalDate.of(2026, 10, 31));
		DeveloperPreviewState.setMembershipPreview(DeveloperPreviewState.MembershipPreview.TIER3);
		assertEquals(Boolean.TRUE, DeveloperPreviewState.trialPreview());
		assertTrue(DeveloperPreviewState.buttonLabel(DeveloperPreviewState.freeUntil()).contains("available until Oct 31, 2026"));
		assertEquals("Available until Oct 31, 2026", DeveloperPreviewState.expiryLabel(DeveloperPreviewState.freeUntil()));
		DeveloperPreviewState.setTrialPreview(false);
		DeveloperPreviewState.setMembershipPreview(null);
		assertEquals(LocalDate.of(2026, 10, 31), DeveloperPreviewState.freeUntil());
		assertEquals(Boolean.FALSE, DeveloperPreviewState.trialPreview());
		DeveloperPreviewState.reset();
		assertNull(DeveloperPreviewState.freeUntil());
		assertNull(DeveloperPreviewState.trialPreview());
		assertNull(DeveloperPreviewState.membershipPreview());
	}
	@Test void allPlansChangePresentationWithoutMutatingRealAccount() {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		var real = new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN, true, true,
			"Real plan", "Display name", "MinecraftName", "Real account status");
		for (var plan : DeveloperPreviewState.MembershipPreview.values()) {
			DeveloperPreviewState.setMembershipPreview(plan);
			var preview = DeveloperPreviewState.membershipPreview(real);
			assertEquals(SharingAuthService.Status.SIGNED_IN, preview.status());
			assertEquals(plan == DeveloperPreviewState.MembershipPreview.TIER1 || plan == DeveloperPreviewState.MembershipPreview.TIER3, preview.paid());
			assertEquals(plan != DeveloperPreviewState.MembershipPreview.FREE, preview.patreonConnected());
			assertEquals(plan.tier(), preview.membershipTier());
			assertEquals(real.displayName(), preview.displayName());
			assertEquals(real.minecraftUsername(), preview.minecraftUsername());
			assertTrue(preview.message().contains("Backend access is unchanged"));
			assertEquals("Real plan", real.membershipTier());
		}
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		assertSame(real, DeveloperPreviewState.membershipPreview(real));
		assertFalse(DeveloperPreviewState.membershipPreviewActive());
		assertNull(DeveloperPreviewState.freeUntil());
		assertNull(DeveloperPreviewState.trialPreview());
	}
}
