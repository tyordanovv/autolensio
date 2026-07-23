package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;

import java.util.List;

public interface DealerOfferImportUseCase {

    /**
     * Starts a storefront import in the background and returns immediately.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.ImportAlreadyRunningException
     *         an import for this dealer is already scanning or importing
     */
    DealerImportStatusView startImport(String userId, String storefrontUrl);

    /** Status of this dealer's most recent import, or {@link DealerImportStatusView#none()}. */
    DealerImportStatusView getImportStatus(String userId);

    List<DealerImportedOfferView> getImportedOffers(String userId);
}
