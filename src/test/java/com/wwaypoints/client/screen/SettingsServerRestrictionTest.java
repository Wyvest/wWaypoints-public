package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsServerRestrictionTest {
    @AfterEach void reset() { ServerFeaturePolicy.reset(); }

    @Test void restrictionTracksOnlyItsFeatureAndClearsOnDisconnect() {
        var sneak = new SettingsServerRestriction(WaypointsFeature.SNEAK_MODIFICATIONS);
        var signs = new SettingsServerRestriction(WaypointsFeature.SIGN_MODIFICATIONS);
        assertFalse(SettingsServerRestriction.restricted(sneak));
        ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.SNEAK_MODIFICATIONS.mask()));
        assertTrue(SettingsServerRestriction.restricted(sneak));
        assertFalse(sneak.getAsBoolean());
        assertFalse(SettingsServerRestriction.restricted(signs));
        ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.ENTIRE_MOD.mask()));
        assertTrue(SettingsServerRestriction.restricted(signs));
        ServerFeaturePolicy.reset();
        assertFalse(SettingsServerRestriction.restricted(sneak));
        assertTrue(sneak.getAsBoolean());
    }

    @Test void lockHoverRequiresRestrictionAndVisibleOwnerButAllowsDisabledSwitch() {
        var owner = new UiToggle(100, 20, 42, 18, () -> false, value -> fail("Informational lock changed the setting"));
        owner.active = false;
        var policy = new SettingsServerRestriction(WaypointsFeature.SNEAK_MODIFICATIONS);
        var lock = new SettingsRestrictionLock(owner, policy);
        assertEquals(owner.getX() + 3 + UiToggle.knobSize(owner.getHeight()) / 2, lock.getX() + lock.getWidth() / 2);
        assertEquals(owner.getY() + owner.getHeight() / 2, lock.getY() + lock.getHeight() / 2);
        assertFalse(lock.isMouseOver(109, 25));
        assertFalse(SettingsScreenChromeRenderer.drawsSharedFocusOutline(lock));
        ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.SNEAK_MODIFICATIONS.mask()));
        assertTrue(lock.isMouseOver(109, 25));
        assertFalse(lock.isMouseOver(100, 25));
        assertFalse(lock.isMouseOver(117, 25));
        WidgetVisibility.set(owner, false);
        assertFalse(lock.isMouseOver(109, 25));
        WidgetVisibility.set(owner, true);
        ServerFeaturePolicy.reset();
        assertFalse(lock.isMouseOver(109, 25));
    }

    @Test void ordinaryDisabledRowsDoNotClaimServerRestriction() {
        assertFalse(SettingsServerRestriction.restricted(() -> false));
        assertFalse(SettingsServerRestriction.restricted(null));
    }
}
