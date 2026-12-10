package com.autolendio.autolendio_analytics.application.dto.dealer;

import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.model.auth.User;

/**
 * A dealer car joined with the identity of the dealer who owns it.
 * Dealer fields are null when the owning user no longer exists.
 */
public record DealerCarWithDealerView(
        DealerCar car,
        String dealershipName,
        String firstName,
        String lastName
) {
    public static DealerCarWithDealerView of(DealerCar car, User dealer) {
        if (dealer == null) {
            return new DealerCarWithDealerView(car, null, null, null);
        }
        return new DealerCarWithDealerView(
                car,
                dealer.getDealershipName(),
                dealer.getFirstName(),
                dealer.getLastName()
        );
    }
}
