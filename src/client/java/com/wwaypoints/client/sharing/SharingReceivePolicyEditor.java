package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/** Client-thread owned draft and serialized background writes, independent of screen lifetime. */
public final class SharingReceivePolicyEditor {
    private final Supplier<CompletableFuture<SharingReceivePolicy>> reader;
    private final Function<SharingReceivePolicy, CompletableFuture<SharingReceivePolicy>> writer;
    private final Executor client;
    private final BooleanSupplier current;
    private final Runnable acknowledged;
    private SharingReceivePolicy policy;
    private boolean loading, saving, dirty;
    private long revision, version;
    private String status = "";
    private SharingReceivePolicy prevention = new SharingReceivePolicy("blacklist", java.util.List.of());
    private Function<SharingReceivePolicy, Boolean> remember = value -> true;
    private Boolean everyone;
    private long preventionGeneration;

    SharingReceivePolicyEditor(Supplier<CompletableFuture<SharingReceivePolicy>> reader,
            Function<SharingReceivePolicy, CompletableFuture<SharingReceivePolicy>> writer,
            Executor client, BooleanSupplier current, Runnable acknowledged) {
        this.reader = reader;
        this.writer = writer;
        this.client = client;
        this.current = current;
        this.acknowledged = acknowledged;
    }

    public SharingReceivePolicy policy() { return policy; }
    public boolean loading() { return loading; }
    public boolean saving() { return saving; }
    public boolean dirty() { return dirty; }
    public long version() { return version; }
    public String status() { return status; }

    void preventionMemory(SharingReceivePolicy saved, Function<SharingReceivePolicy, Boolean> remember) {
        if (saved != null) prevention = saved;
        this.remember = remember;
    }

    public boolean allowsEveryone() { return everyone == null ? policy == null || policy.allowsEveryone() : everyone; }
    public long preventionGeneration() { return preventionGeneration; }

    public void allowEveryone(boolean allow) {
        if (!current.getAsBoolean() || policy == null || allow == allowsEveryone()) return;
        if (policy.allowsEveryone() && (allow || prevention.equals(policy))) {
            // With no restrictions this is only disclosure; avoid an unnecessary account write.
            everyone = allow;
            preventionGeneration++;
            version++;
            return;
        }
        if (allow) {
            // Never clear backend restrictions unless the complete list can be recovered locally.
            if (!remember.apply(policy)) {
                status = "Could not keep your prevention list. Sharing restrictions are unchanged.";
                version++;
                return;
            }
            prevention = policy;
            preventionGeneration++;
            everyone = true;
            edit(new SharingReceivePolicy("blacklist", java.util.List.of()));
        } else {
            preventionGeneration++;
            everyone = false;
            edit(prevention);
        }
    }

    public void load() {
        if (!current.getAsBoolean() || loading || dirty || saving) return;
        long readRevision = revision;
        loading = true;
        status = "Loading invite settings...";
        version++;
        reader.get().whenCompleteAsync((loaded, error) -> {
            if (!current.getAsBoolean()) return;
            loading = false;
            // A cached editor stays usable during refresh; its edits supersede this read.
            if (revision != readRevision) { version++; return; }
            if (error == null) {
                policy = loaded;
                if (everyone == null || !loaded.allowsEveryone()) everyone = loaded.allowsEveryone();
                status = "Changes save automatically.";
            }
            else status = SharingReceivePolicyService.errorMessage(error);
            version++;
        }, client);
    }

    public void edit(SharingReceivePolicy updated) {
        if (!current.getAsBoolean() || policy == null) return;
        if (!policy.mode().equals(updated.mode())) preventionGeneration++;
        policy = updated;
        if (!updated.allowsEveryone()) everyone = false;
        revision++;
        dirty = true;
        version++;
        retry();
    }

    public void retry() {
        if (!current.getAsBoolean() || !dirty || saving) return;
        SharingReceivePolicy sent = policy;
        long sentRevision = revision;
        saving = true;
        status = "Syncing changes...";
        version++;
        writer.apply(sent).whenCompleteAsync((saved, error) -> {
            if (!current.getAsBoolean()) return;
            saving = false;
            boolean newer = revision != sentRevision;
            if (error == null) {
                if (!newer) { policy = saved; dirty = false; }
                status = "Changes save automatically.";
                acknowledged.run();
            } else status = "Not synced. " + SharingReceivePolicyService.errorMessage(error);
            version++;
            // A newer complete draft supersedes even an uncertain older write. Never overlap PUTs.
            if (newer) retry();
        }, client);
    }
}
