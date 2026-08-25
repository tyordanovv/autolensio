package com.autolendio.autolendio_analytics.application.dto.dealer;

import com.autolendio.autolendio_analytics.domain.model.auth.User;

/** Who a dealer is, for admin-facing views. Never carries credentials. */
public record DealerIdentity(
        String userId,
        String dealershipName,
        String firstName,
        String lastName,
        /** Contact phone from registration; null for accounts that never gave one. */
        String phone,
        boolean active
) {
    public static DealerIdentity from(User user) {
        return new DealerIdentity(
                user.getId().value(),
                user.getDealershipName(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.isActive()
        );
    }
}
