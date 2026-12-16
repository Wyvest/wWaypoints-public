package com.wwaypoints.client.sharing;

import com.wwaypoints.client.LiveBackupRestore;
import com.wwaypoints.client.NotificationPreferences;
import com.wwaypoints.client.screen.UiToast;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import java.util.List;
import com.wwaypoints.client.compat.LoaderPlatform;
import java.util.concurrent.CompletableFuture;

/** Account inbox, refreshed on socket demand; popup lifetime is independent of invitation expiry. */
public final class PresetInvitations {
    private static final PresetInvitations INSTANCE = new PresetInvitations();
    private PresetInvitationState state = new PresetInvitationState();
    private String token = "";
    private String account = "";
    private PresetInvitationDeadlines deadlines;
    private long restoreGeneration = -1;
    private long observedRevision = -1;
    private long attemptRevision = -1;
    private long version;
    private boolean loading;
    private int failures;
    private long retryAt;

    private PresetInvitations() {}
    public static PresetInvitations get() { return INSTANCE; }
    public List<PresetSharingService.Request> snapshot() {
        if (SharingAvailability.outdated()) return List.of();
        if (!token.equals(SharingAuthService.get().sessionToken())) return List.of();
        prune(); return state.snapshot();
    }
    public int count() { return snapshot().size(); }
    public long revision() { prune(); return version + state.revision(); }
    public int remainingSeconds(String id) { return state.remainingSeconds(id, System.currentTimeMillis()); }
    public boolean isResponding(String id) { return state.isResponding(id); }

    void tick(String currentToken) {
        if (SharingAvailability.outdated()) return;
        long generation = LiveBackupRestore.generation();
        if (!token.equals(currentToken) || restoreGeneration != generation) {
            version += state.revision() + 1;
            account = Minecraft.getInstance().getUser().getProfileId().toString();
            if (deadlines == null) deadlines = new PresetInvitationDeadlines(LoaderPlatform.configFolder().resolve("wwaypoints-preset-invitations.json"));
            state = new PresetInvitationState(deadlines.forAccount(account));
            token = currentToken;
            restoreGeneration = generation;
            observedRevision = -1;
            failures = 0;
            retryAt = 0;
            loading = false;
            UiToast.clear("preset-invitations");
        }
        prune();
        if (token.isBlank() || loading) return;
        long requestedRevision = PresetSharingService.revision();
        if (attemptRevision != requestedRevision) {
            attemptRevision = requestedRevision;
            failures = 0;
            retryAt = 0;
        }
        if (observedRevision == requestedRevision || failures >= 3 || System.currentTimeMillis() < retryAt) return;
        loading = true;
        String requestedToken = token;
        PresetInvitationState requestedState = state;
        long requestedGeneration = restoreGeneration;
        PresetSharingService service = new PresetSharingService();
        service.inbox().whenComplete((items, error) -> Minecraft.getInstance().execute(() -> {
            if (SharingAvailability.outdated() || requestedState != state || !requestedToken.equals(token) || requestedGeneration != restoreGeneration || !service.currentAccount()) return;
            loading = false;
            if (error != null) {
                failures++;
                retryAt = System.currentTimeMillis() + 5_000L * failures;
                return;
            }
            observedRevision = requestedRevision;
            failures = 0;
            List<PresetSharingService.Request> added = state.update(items, System.currentTimeMillis());
            deadlines.save(account, state.deadlines());
            prune();
            notifyReceived(added);
        }));
    }

    private void prune() {
        if (SharingAvailability.outdated()) return;
        if (!token.equals(SharingAuthService.get().sessionToken())) return;
        for (var expired : state.expire(System.currentTimeMillis())) {
            // Expiry also retires the backend delivery so it cannot return on the next launch.
            if (!state.isResponding(expired.id()))
                new PresetSharingService().respond(expired, false).exceptionally(error -> null);
        }
    }

    public CompletableFuture<String> respond(PresetSharingService.Request item, boolean accept) {
        prune();
        if (state.remainingSeconds(item.id(), System.currentTimeMillis()) == 0)
            return CompletableFuture.failedFuture(new IllegalStateException("This invitation expired."));
        if (!state.beginResponse(item.id()))
            return CompletableFuture.failedFuture(new IllegalStateException("Your response is still being saved. Please wait."));
        PresetInvitationState requestedState = state;
        CompletableFuture<String> result = new CompletableFuture<>();
        CompletableFuture<String> response;
        try {
            response = new PresetSharingService().respond(item, accept);
        } catch (RuntimeException error) {
            requestedState.finishResponse(item.id());
            return CompletableFuture.failedFuture(error);
        }
        response.whenComplete((message, error) -> Minecraft.getInstance().execute(() -> {
            requestedState.finishResponse(item.id());
            if (error == null) {
                requestedState.dismiss(item.id());
                result.complete(message);
            } else {
                if (state == requestedState && requestedState.remainingSeconds(item.id(), System.currentTimeMillis()) == 0)
                    new PresetSharingService().respond(item, false).exceptionally(ignored -> null);
                result.completeExceptionally(error);
            }
        }));
        return result;
    }

    private static void notifyReceived(List<PresetSharingService.Request> added) {
        if (SharingAvailability.outdated() || added.isEmpty() || !NotificationPreferences.current().enabled(NotificationPreferences.Category.PRESET_INVITATIONS)) return;
        String text = added.size() == 1 ? added.get(0).sender() + " sent you a preset."
            : added.size() + " preset invitations arrived.";
        UiToast.post("preset-invitations", "Preset invitation", text + " Open Settings to review within 2 minutes.",
            UiToast.Level.GOOD, UiToast.Icon.INVITATION, System.currentTimeMillis());
        //? if >=26.4 {
        /*Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), 1.0f, 0.25f));
        *///?} else {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f));
        //?}
    }
}
