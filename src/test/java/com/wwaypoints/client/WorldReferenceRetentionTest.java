package com.wwaypoints.client;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.ref.WeakReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldReferenceRetentionTest {
	@ParameterizedTest
	@CsvSource({
		"com.wwaypoints.client.WorldBlockIconService, rememberedIconLevel",
		"com.wwaypoints.client.sharing.PartyWarpService, connection"
	})
	void longLivedWorldReferencesAreWeak(String owner, String field) throws ReflectiveOperationException {
		Class<?> type = Class.forName(owner, false, getClass().getClassLoader());
		assertEquals(WeakReference.class, type.getDeclaredField(field).getType(),
			"A strong reference keeps the previous world loaded after the player leaves it");
	}
}
