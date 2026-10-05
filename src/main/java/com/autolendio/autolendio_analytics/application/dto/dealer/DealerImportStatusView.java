package com.autolendio.autolendio_analytics.application.dto.dealer;

import lombok.Builder;

import java.time.Instant;

@Builder
public record DealerImportStatusView(
        DealerImportPhase status,
        int totalListings,
        int alreadyKnown,
        int created,
        int unmatched,
        int failed,
        int delisted,
        // Listings the storefront shows as reserved ("капариран") — recorded as sold.
        int reserved,
        // The scan missed pages, so nothing was marked delisted this run.
        boolean incompleteScan,
        Instant startedAt,
        Instant finishedAt,
        String error
) {
    public static DealerImportStatusView none() {
        return DealerImportStatusView.builder()
                .status(DealerImportPhase.NONE)
                .totalListings(0)
                .alreadyKnown(0)
                .created(0)
                .unmatched(0)
                .failed(0)
                .delisted(0)
                .reserved(0)
                .build();
    }
}
