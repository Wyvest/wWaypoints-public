package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsSharingInvitePolicyTest {
    @Test void staleAccountAndRestoreCompletionsCannotReplaceTheCurrentEditor() {
        var scope = new SettingsSharingInvitePolicy.AccountScope();
        assertTrue(scope.update("account-a", 1));
        long firstLoad = scope.epoch();
        assertTrue(scope.current(firstLoad, "account-a", 1));
        assertFalse(scope.current(firstLoad, "account-b", 1));
        assertFalse(scope.current(firstLoad, "account-a", 2));
        assertTrue(scope.update("account-b", 1));
        assertFalse(scope.current(firstLoad, "account-a", 1));
        long secondLoad = scope.epoch();
        assertTrue(scope.current(secondLoad, "account-b", 1));
        assertTrue(scope.update("account-b", 2));
        assertFalse(scope.current(secondLoad, "account-b", 2));
    }

    @Test void rebuildingTheSameAccountRetainsPendingWorkButSignOutAndPreviewChangesRetireIt() {
        var scope = new SettingsSharingInvitePolicy.AccountScope();
        scope.update("account", 3);
        long save = scope.epoch();
        assertFalse(scope.update("account", 3));
        assertTrue(scope.current(save, "account", 3));
        scope.invalidate();
        assertFalse(scope.current(save, "account", 3));
        scope.update("", 3);
        assertFalse(scope.current(scope.epoch(), "", 3));
    }
}
