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
                .build();
    }
}
