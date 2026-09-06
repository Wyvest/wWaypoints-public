package com.wwaypoints.client.sharing;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetResolver;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Local rendering interpretation; never edits a waypoint or its canonical synchronized appearance. */
public final class ReceivedLabelAppearanceService {
    private static final long CACHE_NANOS = 500_000_000L;
    private static final Map<Waypoint, Cached> CACHE = new WeakHashMap<>();
    private static List<LabelPreset> candidates = List.of();
    private static long candidatesExpireAt;

    private ReceivedLabelAppearanceService() {}

    static synchronized void resetForTests() {
        CACHE.clear();
        candidates = List.of();
        candidatesExpireAt = 0L;
    }

    public static synchronized Appearance resolve(Waypoint waypoint, ModConfig config) {
        if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER || config == null
            || config.receivedLabelAppearance != ReceivedLabelAppearance.BEST_FIT) return null;
        // Choosing a preset on an independent copy is an explicit local override.
        if (waypoint.getId().startsWith("shared-once-") && waypoint.hasSourcePresetId()) return null;
        long now = System.nanoTime();
        LabelComposition composition = LabelPresetResolver.storedComposition(waypoint, config);
        LabelGlobals globals = LabelPresetResolver.storedGlobals(waypoint);
        Cached cached = CACHE.get(waypoint);
        if (cached != null && now < cached.expiresAt && cached.composition == composition && cached.globals == globals) {
            return cached.appearance;
        }
        Appearance appearance = null;
        if (isReceived(waypoint)) {
            if (now >= candidatesExpireAt) {
                candidates = LabelPresetStore.visiblePresets();
                candidatesExpireAt = now + CACHE_NANOS;
            }
            appearance = adapt(composition, globals, candidates);
        }
        CACHE.put(waypoint, new Cached(composition, globals, appearance, now + CACHE_NANOS));
        return appearance;
    }

    private static boolean isReceived(Waypoint waypoint) {
        if (waypoint.getId().startsWith("shared-once-")) {
            return !waypoint.getId().startsWith("shared-once-mode-recovery-");
        }
        if (PartySyncService.get().isReceivedWaypoint(waypoint.getId())) return true;
        var folder = WaypointSharingService.get().containingSharedFolderFor(waypoint);
        return folder != null && !folder.owned();
    }

    static Appearance adapt(LabelComposition incoming, LabelGlobals globals, List<LabelPreset> presets) {
        LabelPreset match = ReceivedLabelPresetMatcher.bestMatch(incoming, globals, presets);
        if (match == null) return null;
        LabelComposition composition = LabelCompositions.deepCopy(match.composition);
        // Presets supply label styling, while waypoint-bound content stays with the sender.
        if (incoming.icon != null && composition.icon != null && incoming.icon.source == composition.icon.source) {
            composition.icon.iconId = incoming.icon.iconId;
            composition.icon.customIconFile = incoming.icon.customIconFile;
        }
        if (incoming.text != null && composition.text != null) {
            composition.text.source = incoming.text.source;
            composition.text.literalText = incoming.text.literalText;
        }
        return new Appearance(composition, LabelGlobals.copy(match.globals != null ? match.globals : globals));
    }

    public record Appearance(LabelComposition composition, LabelGlobals globals) {}
    private record Cached(LabelComposition composition, LabelGlobals globals, Appearance appearance, long expiresAt) {}
}
