package com.wwaypoints.client.screen;

import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;
import java.util.function.BooleanSupplier;

/** Distinguishes server policy from ordinary dependent/disabled settings. */
record SettingsServerRestriction(WaypointsFeature feature, boolean requiresExtras) implements BooleanSupplier {
    static final String LABEL = "Restricted by server";

    SettingsServerRestriction(WaypointsFeature feature) { this(feature, false); }

    @Override
    public boolean getAsBoolean() {
        return ServerFeaturePolicy.allows(feature) && (!requiresExtras
            || com.wwaypoints.client.ExtraFeatures.enabled(com.wwaypoints.WaypointsClient.getConfig()));
    }

    static boolean restricted(BooleanSupplier enabled) {
        return enabled instanceof SettingsServerRestriction policy && !ServerFeaturePolicy.allows(policy.feature());
    }

    static void addLock(SettingsScreen screen, net.minecraft.client.gui.components.AbstractWidget owner, String label) {
        if (screen.searchIndexingMode || screen.screenFont() == null) return;
        RowText row = screen.rowTexts.stream().filter(r -> java.util.Objects.equals(r.label, label))
            .reduce((previous, current) -> current).orElse(null);
        if (row == null || !(row.enabledSupplier instanceof SettingsServerRestriction policy)) return;
        var lock = new SettingsRestrictionLock(owner, policy);
        screen.addSettingsWidget(lock);
        screen.putTip(lock, LABEL);
    }
}
