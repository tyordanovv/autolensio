package com.autolendio.autolendio_analytics.domain.port.out.auth;

import java.time.Instant;

public interface UserActivityCommandPort {

    /**
     * Sets {@code users.last_seen_at = now} unless it is already newer than {@code staleBefore}.
     * A targeted update rather than a load-and-save of the whole user, so it can never race
     * (and overwrite) a concurrent profile change.
     */
    void touchLastSeen(String userId, Instant now, Instant staleBefore);
}
