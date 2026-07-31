package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.StartDealerImportRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.UpdateImportedOfferPurchasePriceRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.DealerImportStatusResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.DealerImportedOfferResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Dealer-triggered import of a marketplace storefront's for-sale offers into the dealer's own
 * inventory view. Distinct from {@code /api/dealer/cars}, which stays pure manual entry.
 *
 * <p>Starting an import returns 202 immediately — scanning a storefront and fetching detail pages
 * for anything new can take well over the lifetime of an HTTP request, so it runs in the background.
 * Poll {@code GET /status} for progress.
 */
@RestController
@RequestMapping("/api/dealer/imports")
@RequiredArgsConstructor
@Slf4j
public class DealerImportController {

    private final DealerOfferImportUseCase importUseCase;

    @PostMapping
    public ResponseEntity<DealerImportStatusResponse> startImport(
            @Valid @RequestBody StartDealerImportRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Dealer '{}' starting storefront import: {}", userId, request.storefrontUrl());

        DealerImportStatusResponse response = DealerImportStatusResponse.from(
                importUseCase.startImport(userId, request.storefrontUrl())
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/status")
    public ResponseEntity<DealerImportStatusResponse> status(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        DealerImportStatusResponse response = DealerImportStatusResponse.from(
                importUseCase.getImportStatus(userDetails.getUserId())
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<DealerImportedOfferResponse>> getImportedOffers(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        List<DealerImportedOfferResponse> offers = importUseCase.getImportedOffers(userDetails.getUserId())
                .stream()
                .map(DealerImportedOfferResponse::from)
                .toList();

        return ResponseEntity.ok(offers);
    }

    @PatchMapping("/{id}/purchase-price")
    public ResponseEntity<DealerImportedOfferResponse> setPurchasePrice(
            @PathVariable Long id,
            @Valid @RequestBody UpdateImportedOfferPurchasePriceRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Dealer '{}' setting purchase price for imported offer '{}'", userId, id);

        DealerImportedOfferResponse response = DealerImportedOfferResponse.from(
                importUseCase.setPurchasePrice(userId, id, request.purchasePrice())
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/refresh")
    public ResponseEntity<DealerImportedOfferResponse> refreshOffer(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Dealer '{}' reloading imported offer '{}'", userId, id);

        DealerImportedOfferResponse response = DealerImportedOfferResponse.from(
                importUseCase.refreshOffer(userId, id)
        );
        return ResponseEntity.ok(response);
    }
}
