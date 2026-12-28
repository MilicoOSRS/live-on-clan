package com.liveon;

/** Client-thread-owned recovery state; a transport error is not a membership rejection. */
final class MembershipRecovery
{
    private long retryAt;
    private int failures;
    private int unconfirmed;
    private boolean rejected;

    boolean due(long now) { return retryAt > 0 && now >= retryAt; }
    boolean rejected() { return rejected; }
    boolean failed() { return failures > 0; }
    void begin() { retryAt = 0; }
    void accountChanged() { rejected = false; failures = 0; unconfirmed = 0; retryAt = 0; }
    void stale(long now) { retryAt = now + 5000L; }
    void failed(long now) {
        rejected = false;
        retryAt = now + Math.min(60000L, 5000L << Math.min(failures, 4));
        failures = Math.min(4, failures + 1);
    }
    /** Neither source knows the name. It may be a member who just changed names, so records are kept. */
    void unknownPlayer(long now) {
        rejected = false;
        failures = Math.min(4, failures + 1);
        retryAt = now + nextUnconfirmedDelay();
    }
    /** 1, 2, 4, 8 and then every 10 minutes: someone outside the clan must not ask every minute. */
    long nextUnconfirmedDelay() {
        long delay = Math.min(600000L, 60000L << unconfirmed);
        unconfirmed = Math.min(4, unconfirmed + 1);
        return delay;
    }
    void resolved(boolean member, long expiresAt) {
        rejected = !member;
        failures = 0;
        if (member) unconfirmed = 0;
        retryAt = member ? 0 : expiresAt;
    }
}
