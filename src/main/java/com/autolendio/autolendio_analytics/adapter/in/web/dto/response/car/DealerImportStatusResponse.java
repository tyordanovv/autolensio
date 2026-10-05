package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import lombok.Builder;

import java.time.Instant;

@Builder
public record DealerImportStatusResponse(
        String status,
        int totalListings,
        int alreadyKnown,
        int created,
        int unmatched,
        int failed,
        int delisted,
        int reserved,
        boolean incompleteScan,
        Instant startedAt,
        Instant finishedAt,
        String error
) {
    public static DealerImportStatusResponse from(DealerImportStatusView view) {
        return DealerImportStatusResponse.builder()
                .status(view.status().name())
                .totalListings(view.totalListings())
                .alreadyKnown(view.alreadyKnown())
                .created(view.created())
                .unmatched(view.unmatched())
                .failed(view.failed())
                .delisted(view.delisted())
                .reserved(view.reserved())
                .incompleteScan(view.incompleteScan())
                .startedAt(view.startedAt())
                .finishedAt(view.finishedAt())
                .error(view.error())
                .build();
    }
}
