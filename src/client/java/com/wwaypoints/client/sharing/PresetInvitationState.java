package com.wwaypoints.client.sharing;

import java.util.*;

/** Session deadlines survive socket reconnects and inbox revisions. */
final class PresetInvitationState {
    static final long LIFETIME_MS = 120_000;
    private final Map<String, Long> firstSeen = new HashMap<>();
    private final Set<String> dismissed = new HashSet<>();
    private final Set<String> responding = new HashSet<>();
    private final Map<String, PresetSharingService.Request> active = new LinkedHashMap<>();
    private long revision;

    PresetInvitationState() {}
    PresetInvitationState(Map<String, Long> restored) { firstSeen.putAll(restored); }
    Map<String, Long> deadlines() { return Map.copyOf(firstSeen); }

    List<PresetSharingService.Request> update(List<PresetSharingService.Request> inbox, long now) {
        List<PresetSharingService.Request> added = new ArrayList<>();
        Set<String> present = new HashSet<>();
        for (var item : inbox) {
            present.add(item.id());
            if (dismissed.contains(item.id())) continue;
            long start = firstSeen.computeIfAbsent(item.id(), ignored -> now);
            if (!active.containsKey(item.id())) {
                active.put(item.id(), item);
                if (now - start < LIFETIME_MS) added.add(item);
                revision++;
            }
        }
        for (String id : List.copyOf(active.keySet())) {
            if (!present.contains(id)) dismiss(id);
        }
        firstSeen.keySet().retainAll(present);
        return List.copyOf(added);
    }

    List<PresetSharingService.Request> expire(long now) {
        List<PresetSharingService.Request> expired = new ArrayList<>();
        for (var item : List.copyOf(active.values())) {
            if (now - firstSeen.get(item.id()) >= LIFETIME_MS) {
                expired.add(item);
                dismiss(item.id());
            }
        }
        return List.copyOf(expired);
    }

    void dismiss(String id) {
        dismissed.add(id);
        if (active.remove(id) != null) revision++;
    }

    boolean isResponding(String id) { return responding.contains(id); }

    boolean beginResponse(String id) {
        if (!responding.add(id)) return false;
        revision++;
        return true;
    }

    void finishResponse(String id) {
        if (responding.remove(id)) revision++;
    }

    List<PresetSharingService.Request> snapshot() { return List.copyOf(active.values()); }
    long revision() { return revision; }
    int remainingSeconds(String id, long now) {
        if (!active.containsKey(id)) return 0;
        return (int) Math.max(0, (LIFETIME_MS - (now - firstSeen.get(id)) + 999) / 1000);
    }
}
