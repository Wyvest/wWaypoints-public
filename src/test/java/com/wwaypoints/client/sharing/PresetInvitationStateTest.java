package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PresetInvitationStateTest {
    private static PresetSharingService.Request item(String id) {
        return new PresetSharingService.Request(id, "Alex", "Preset", new JsonObject());
    }

    @Test void refreshingDoesNotExtendTheTwoMinuteDeadlineOrRepeatNotifications() {
        var state = new PresetInvitationState();
        var item = item("first");
        assertEquals(List.of(item), state.update(List.of(item), 1000));
        assertEquals(120, state.remainingSeconds(item.id(), 1000));
        assertTrue(state.update(List.of(item), 90_000).isEmpty());
        assertEquals(31, state.remainingSeconds(item.id(), 90_000));
        assertTrue(state.expire(120_999).isEmpty());
        assertEquals(List.of(item), state.expire(121_000));
        assertEquals(0, state.remainingSeconds(item.id(), 121_000));
        assertTrue(state.update(List.of(item), 200_000).isEmpty());
        assertTrue(state.snapshot().isEmpty());
    }

    @Test void respondedAndWithdrawnInvitationsCannotResurrectFromStaleInboxSnapshots() {
        var state = new PresetInvitationState();
        var first = item("first");
        var second = item("second");
        state.update(List.of(first, second), 1000);
        long revision = state.revision();
        state.dismiss(first.id());
        assertTrue(state.revision() > revision);
        state.update(List.of(), 2000);
        assertTrue(state.update(List.of(first, second), 3000).isEmpty());
        assertTrue(state.snapshot().isEmpty());
    }

    @Test void eachInvitationKeepsItsOwnDeadline() {
        var state = new PresetInvitationState();
        var first = item("first");
        var second = item("second");
        state.update(List.of(first), 1000);
        state.update(List.of(first, second), 60_000);
        assertEquals(List.of(first), state.expire(121_000));
        assertEquals(List.of(second), state.snapshot());
        assertEquals(59, state.remainingSeconds(second.id(), 121_000));
    }

    @Test void restartRetainsTheOriginalDeadlineAndRetiresExpiredInboxItems() {
        var original = new PresetInvitationState();
        var item = item("first");
        original.update(List.of(item), 1000);
        var restarted = new PresetInvitationState(original.deadlines());
        assertTrue(restarted.update(List.of(item), 130_000).isEmpty());
        assertEquals(List.of(item), restarted.expire(130_000));
        assertTrue(restarted.snapshot().isEmpty());
    }
}
