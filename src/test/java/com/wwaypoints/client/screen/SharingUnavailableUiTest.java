package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.TestMouseEvents;
import com.wwaypoints.client.sharing.SharingAvailability;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import static org.junit.jupiter.api.Assertions.*;

class SharingUnavailableUiTest {
    @BeforeEach void supported() throws Exception { gate("assumeSupported"); }
    @AfterEach void reset() throws Exception { gate("forget"); }

    @Test void liveCutoffRejectsMouseAndKeyboardBeforeTheNextRenderEvenIfLayoutReactivatesTheButton() throws Exception {
        var presses = new AtomicInteger();
        UiButton send = new UiButton(0, 0, 80, 20, Component.literal("Send"), presses::incrementAndGet).withSharingGate();
        send.setFocused(true);
        assertTrue(send.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_ENTER)));
        assertEquals(1, presses.get());

        gate("latchDeprecated");
        for (int key : new int[]{GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE}) {
            send.active = true; // An old layout tick must not reopen a retired action.
            assertFalse(send.keyPressed(TestKeyEvents.press(key)));
        }
        send.active = true;
        assertFalse(send.mouseClicked(TestMouseEvents.leftClick(5, 5), false));
        assertEquals(1, presses.get());
        assertFalse(send.active);
        assertTrue(SharingUnavailableUi.sharingBlocked(send), "Disabled controls still need the update tooltip");
        assertTrue(SharingUnavailableUi.contains(send, 5, 5));
        assertFalse(SharingUnavailableUi.contains(send, 80, 5));
        assertFalse(SharingUnavailableUi.contains(send, 5, 20));
        WidgetVisibility.set(send, false);
        assertFalse(SharingUnavailableUi.contains(send, 5, 5));
    }

    @Test void cutoffPreservesLocalButtonsAndStopsThePresetLibraryShareEntry() throws Exception {
        var presses = new AtomicInteger();
        UiButton local = new UiButton(0, 0, 80, 20, Component.literal("Copy"), presses::incrementAndGet);
        local.setFocused(true);
        PresetActionButton share = new PresetActionButton(0, 0, 80, 20, Component.literal("Share"), null,
            presses::incrementAndGet, false).withSharingGate();

        gate("latchDeprecated");
        assertTrue(local.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_ENTER)));
        assertFalse(SharingUnavailableUi.sharingBlocked(local));
        assertFalse(share.mouseClicked(TestMouseEvents.leftClick(5, 5), false));
        assertFalse(share.active);
        assertTrue(SharingUnavailableUi.sharingBlocked(share));
        assertEquals(1, presses.get());
    }

    @Test void staleInvitationBadgeCannotOpenItsInboxAfterCutoff() throws Exception {
        var presses = new AtomicInteger();
        var inbox = new SharingInvitationButton(0, 0, 24, () -> 4, presses::incrementAndGet);
        gate("latchDeprecated");
        assertFalse(inbox.mouseClicked(TestMouseEvents.leftClick(5, 5), false));
        assertEquals(0, presses.get());
    }

    @Test void noUpdateModeRetainsTheBlockWithoutAdvertisingAnUpdate() throws Exception {
        assertEquals(538, SharingUnavailableUi.minimumHeight(538));
        block("SERVICE_UNAVAILABLE");
        assertEquals(280, SharingUnavailableUi.minimumHeight(538));
        assertTrue(SharingAvailability.blocked());
        assertFalse(SharingAvailability.updateAvailable());
        assertFalse(SharingAvailability.title().toLowerCase().contains("update"));
        assertFalse(SharingAvailability.hint().startsWith("Please update"));
        assertFalse(SharingAvailability.detail().startsWith("Update wWaypoints"));
        assertTrue(PresetSendScreen.blockedStatus().contains("No update is available right now."));
        assertTrue(PresetSendScreen.blockedStatus().endsWith("Your local preset is unchanged."));
        block("UPDATE_REQUIRED");
        assertEquals(280, SharingUnavailableUi.minimumHeight(468));
        assertTrue(SharingAvailability.updateAvailable());
        assertTrue(SharingAvailability.hint().startsWith("Please update"));
        assertFalse(PresetSendScreen.blockedStatus().contains("No update is available"));
    }

    @Test void blockedSharedFolderLifecycleDoesNotPermanentlyDisableOrdinaryLocalDelete() throws Exception {
        var presses = new AtomicInteger();
        UiButton contextualDelete = new UiButton(0, 0, 80, 20, Component.literal("Disband"), presses::incrementAndGet).withSharingGate();
        contextualDelete.setFocused(true);
        block("SERVICE_UNAVAILABLE");
        assertFalse(contextualDelete.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_ENTER)));
        contextualDelete.withSharingGate(false);
        contextualDelete.active = true;
        contextualDelete.setMessage(Component.literal("Delete"));
        assertTrue(contextualDelete.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_ENTER)));
        assertEquals(1, presses.get());
    }

    @Test void cachedPresetInvitationAndItsActionsDisappearImmediatelyInEitherBlockMode() throws Exception {
        for (String reason : new String[]{"UPDATE_REQUIRED", "SERVICE_UNAVAILABLE"}) {
            var invitations = new PresetLibraryInvitations(null);
            var item = new com.wwaypoints.client.sharing.PresetSharingService.Request("id", "Sender", "Preset", new com.google.gson.JsonObject());
            var items = PresetLibraryInvitations.class.getDeclaredField("items");
            items.setAccessible(true);
            items.set(invitations, java.util.List.of(item));
            var actions = PresetLibraryInvitations.class.getDeclaredField("actions");
            actions.setAccessible(true);
            @SuppressWarnings("unchecked") var buttons = (java.util.List<UiButton>) actions.get(invitations);
            var accept = new UiButton(0, 0, 80, 20, Component.literal("Add preset"), () -> fail("A blocked invitation was accepted"));
            buttons.add(accept);
            block(reason);
            invitations.tick();
            assertEquals(0, invitations.height());
            assertFalse(accept.active);
            assertFalse(WidgetVisibility.get(accept));
            var respond = PresetLibraryInvitations.class.getDeclaredMethod("respond", item.getClass(), boolean.class);
            respond.setAccessible(true);
            respond.invoke(invitations, item, true); // Must stop before touching a screen or service.
        }
    }

    @Test void updateAnnouncementDescribesAManualUpdateInsteadOfClaimingADownload() throws Exception {
        var body = ClientMessageScreen.class.getDeclaredField("UPDATE_BODY");
        body.setAccessible(true);
        String wording = ((Component) body.get(null)).getString();
        assertTrue(wording.contains("Download the update"));
        assertFalse(wording.contains("downloaded for you"));
        assertFalse(wording.contains("will apply"));
    }

    private static void block(String reason) throws Exception {
        Class<?> type = Class.forName("com.wwaypoints.client.sharing.SharingLaunchGate");
        Class<?> reasons = Class.forName("com.wwaypoints.client.sharing.SharingBlockReason");
        Object value = java.util.Arrays.stream(reasons.getEnumConstants()).filter(item -> item.toString().equals(reason)).findFirst().orElseThrow();
        var field = type.getDeclaredField("SHARED");
        field.setAccessible(true);
        var action = type.getDeclaredMethod("markBlocked", reasons);
        action.setAccessible(true);
        action.invoke(field.get(null), value);
    }

    /** Exercise the existing package-private launch-state seams without exposing a player-facing override. */
    private static void gate(String method) throws Exception {
        Class<?> type = Class.forName("com.wwaypoints.client.sharing.SharingLaunchGate");
        var field = type.getDeclaredField("SHARED");
        field.setAccessible(true);
        var action = type.getDeclaredMethod(method);
        action.setAccessible(true);
        action.invoke(field.get(null));
    }
}
