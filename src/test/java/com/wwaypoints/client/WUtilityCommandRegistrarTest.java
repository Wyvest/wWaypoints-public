package com.wwaypoints.client;

import com.mojang.brigadier.CommandDispatcher;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import com.wwaypoints.protocol.WaypointsFeature;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WUtilityCommandRegistrarTest {
	private ModConfig previousConfig;
	private boolean configReplaced;
	private final String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);

	@AfterEach void restore() throws Exception {
		ToggleSneakService.forceDisable(null);
		if (configReplaced) {
			var field = com.wwaypoints.WaypointsClient.class.getDeclaredField("config");
			field.setAccessible(true);
			field.set(null, previousConfig);
		}
		ServerFeaturePolicy.reset();
		if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
	}

	@Test void statusRemainsAvailableWhenEntireModIsDisabled() throws Exception {
		var dispatcher = new CommandDispatcher<Object>();
		var lines = new ArrayList<String>();
		WUtilityCommandRegistrar.register(dispatcher, lines::add);
		assertEquals(1, dispatcher.execute("wutility", new Object()));
		assertEquals(java.util.List.of("wWaypoints is unrestricted on this server."), lines);
		for (int mask = 0; mask < 8; mask++) {
			ServerFeaturePolicy.apply(new WaypointsPolicyPayload(mask));
			lines.clear();
			assertEquals(1, dispatcher.execute("wutility", new Object()));
			assertEquals(WUtilityRestrictions.statusLines(mask), lines);
			assertEquals(Integer.bitCount(mask) + 1, lines.size());
		}
		assertEquals(WUtilityRestrictions.statusLines(0), WUtilityRestrictions.statusLines(0x38));
	}

	@Test void developerTogglesUseEnforcementAndCannotLiftRealServerRestrictions() throws Exception {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.SIGN_MODIFICATIONS.mask()));
		for (WaypointsFeature feature : WaypointsFeature.values()) {
			ServerFeaturePolicy.setDeveloperRestriction(feature, true);
			assertFalse(ServerFeaturePolicy.allows(feature));
			ServerFeaturePolicy.setDeveloperRestriction(feature, false);
			assertEquals(feature != WaypointsFeature.SIGN_MODIFICATIONS, ServerFeaturePolicy.allows(feature));
		}
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.ENTIRE_MOD, true);
		var lines = new ArrayList<String>();
		var dispatcher = new CommandDispatcher<Object>();
		WUtilityCommandRegistrar.register(dispatcher, lines::add);
		dispatcher.execute("wutility", new Object());
		assertTrue(lines.get(lines.size() - 1).startsWith("Local /dev restrictions"));
		ServerFeaturePolicy.resetDeveloperRestrictions();
		assertEquals(4, ServerFeaturePolicy.disabledMask());
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.ENTIRE_MOD, true);
		ServerFeaturePolicy.reset();
		assertEquals(0, ServerFeaturePolicy.disabledMask());
		assertEquals(0, ServerFeaturePolicy.developerDisabledMask());
	}

	@Test void ordinaryLaunchCannotEnableDeveloperRestrictions() {
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.ENTIRE_MOD, true);
		assertTrue(ServerFeaturePolicy.allowsMod());
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		assertEquals(0, ServerFeaturePolicy.developerDisabledMask());
	}

	@Test void blockedCommandsReturnWithoutCreatingOrSending() throws Exception {
		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(1));
		var dispatcher = new CommandDispatcher<Object>();
		ClientCommandRegistrar.registerCommands(dispatcher, (x, y, z, hint) -> fail("Waypoint action ran"),
			client -> { fail("Auto Pick ran"); return false; });
		for (String command : new String[] {ChatWaypointIntegration.ADD_COMMAND + " 10 20",
			ChatWaypointIntegration.ADD_COMMAND + " 10 20 30", ChatWaypointIntegration.ADD_COMMAND + " autopick",
			"coords", "coords Example"}) {
			assertEquals(0, dispatcher.execute(command, new Object()));
		}
		assertTrue(ServerPolicyFeedback.rejectIfDisabled(null));
		ServerFeaturePolicy.reset();
		assertFalse(ServerPolicyFeedback.rejectIfDisabled(null));
	}

	@Test void restrictionKeepsBasicSneakAndSuppressesExtrasWithoutChangingPreferences() throws Exception {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		ModConfig config = new ModConfig();
		config.extrasEnabled = true;
		useConfig(config);
		config.toggleSneakStaySneakedInContainers = true;
		config.toggleSneakBetterInteractions = true;
		config.sneakKeybindOverrides = true;
		config.signGuiPopup = false;
		ToggleSneakService.toggle(null);
		assertTrue(ToggleSneakService.isEnabled());
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.SNEAK_MODIFICATIONS, true);
		ServerPolicyEnforcement.apply(null);
		assertTrue(ToggleSneakService.isEnabled());
		assertTrue(ToggleSneakService.canToggle(false));
		assertFalse(ToggleSneakService.canToggle(true));
		ToggleSneakService.tickKeybindOverrides(null, config);
		assertTrue(ToggleSneakService.isEnabled());
		assertFalse(ToggleSneakService.keybindOverridesEnabled(config));
		assertFalse(ToggleSneakService.staySneakedInContainersEnabled(config));
		assertFalse(ToggleSneakService.betterInteractionsEnabled(config));
		assertTrue(ServerFeaturePolicy.suppressesSignEditor(config));
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.SIGN_MODIFICATIONS, true);
		assertFalse(ServerFeaturePolicy.suppressesSignEditor(config));
		ServerFeaturePolicy.resetDeveloperRestrictions();
		assertTrue(ToggleSneakService.isEnabled());
		assertTrue(ToggleSneakService.canToggle(true));
		assertTrue(ToggleSneakService.staySneakedInContainersEnabled(config));
		assertTrue(ToggleSneakService.betterInteractionsEnabled(config));
		assertTrue(ServerFeaturePolicy.suppressesSignEditor(config));
		assertTrue(config.toggleSneakStaySneakedInContainers);
		assertTrue(config.toggleSneakBetterInteractions);
		assertTrue(config.sneakKeybindOverrides);
		assertFalse(config.signGuiPopup);
		ServerFeaturePolicy.setDeveloperRestriction(WaypointsFeature.ENTIRE_MOD, true);
		ServerPolicyEnforcement.apply(null);
		assertFalse(ToggleSneakService.isEnabled());
		assertFalse(ToggleSneakService.canToggle(false));
	}
	@Test void extrasMasterSwitchRestoresVanillaAndClearsActiveSneak() throws Exception {
		ModConfig config = new ModConfig();
		config.extrasEnabled = true;
		config.signGuiPopup = false;
		config.toggleSneakStaySneakedInContainers = true;
		config.toggleSneakBetterInteractions = true;
		config.sneakKeybindOverrides = true;
		useConfig(config);
		ToggleSneakService.toggle(null);
		assertTrue(ToggleSneakService.isEnabled());
		config.extrasEnabled = false;
		assertFalse(ToggleSneakService.isEnabled());
		assertFalse(ToggleSneakService.canToggle(false));
		assertFalse(ServerFeaturePolicy.suppressesSignEditor(config));
		assertFalse(ToggleSneakService.staySneakedInContainersEnabled(config));
		assertFalse(ToggleSneakService.betterInteractionsEnabled(config));
		assertFalse(ToggleSneakService.keybindOverridesEnabled(config));
		ToggleSneakService.tickKeybindOverrides(null, config);
		config.extrasEnabled = true;
		assertFalse(ToggleSneakService.isEnabled(), "Re-enabling extras must not reactivate stale sneak state.");
		assertFalse(config.signGuiPopup);
		assertTrue(config.toggleSneakStaySneakedInContainers);
		assertTrue(config.toggleSneakBetterInteractions);
		assertTrue(config.sneakKeybindOverrides);
	}

	private void useConfig(ModConfig config) throws Exception {
		var field = com.wwaypoints.WaypointsClient.class.getDeclaredField("config");
		field.setAccessible(true);
		previousConfig = (ModConfig) field.get(null);
		field.set(null, config);
		configReplaced = true;
	}

}
