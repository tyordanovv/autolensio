package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.SendCampaignRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.UpdateCampaignContentRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.BestSellerCampaignResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.SendCampaignResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.application.dto.bestseller.SendCampaignCommand;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.port.in.admin.BestSellerCampaignUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("/api/admin/campaigns/best-sellers")
@RequiredArgsConstructor
@Slf4j
public class BestSellerCampaignController {

    private final BestSellerCampaignUseCase campaignUseCase;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BestSellerCampaignResponse>> list() {
        List<BestSellerCampaignResponse> campaigns = campaignUseCase.list().stream()
                .map(BestSellerCampaignResponse::from)
                .toList();
        return ResponseEntity.ok(campaigns);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BestSellerCampaignResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(BestSellerCampaignResponse.from(campaignUseCase.getById(id)));
    }

    // Raw HTML, not JSON — the frontend drops this straight into an iframe for preview.
    @GetMapping(value = "/{id}/html", produces = MediaType.TEXT_HTML_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> getHtml(@PathVariable String id) {
        return ResponseEntity.ok(campaignUseCase.getById(id).getBodyHtml());
    }

    @PostMapping("/generate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BestSellerCampaignResponse> generate() {
        BestSellerCampaign campaign = campaignUseCase.generateForCurrentMonth();
        return ResponseEntity.ok(BestSellerCampaignResponse.from(campaign));
    }

    /**
     * Drafts this month's "Пазарни сигнали" email from the latest market-signal run, or returns the one that exists.
     * The daily market-signal job does the same after a new run; this is for when an admin wants it now.
     */
    @PostMapping("/generate-market-signals")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BestSellerCampaignResponse> generateMarketSignals() {
        BestSellerCampaign campaign = campaignUseCase.generateMarketSignalsDraft(LocalDate.now(ZoneId.of("Europe/Sofia")));
        return ResponseEntity.ok(BestSellerCampaignResponse.from(campaign));
    }

    @PostMapping("/{id}/regenerate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BestSellerCampaignResponse> regenerate(@PathVariable String id) {
        BestSellerCampaign campaign = campaignUseCase.regenerate(id);
        return ResponseEntity.ok(BestSellerCampaignResponse.from(campaign));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BestSellerCampaignResponse> updateContent(
            @PathVariable String id,
            @Valid @RequestBody UpdateCampaignContentRequest request
    ) {
        BestSellerCampaign campaign = campaignUseCase.updateContent(id, request.subject(), request.htmlBody());
        return ResponseEntity.ok(BestSellerCampaignResponse.from(campaign));
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SendCampaignResponse> send(
            @PathVariable String id,
            @RequestBody SendCampaignRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        log.info("Admin {} sending best-seller campaign {}", userDetails.getUserId(), id);

        SendAdminEmailResult result = campaignUseCase.send(id, SendCampaignCommand.builder()
                .recipientUserIds(request.recipientUserIds())
                .sendToAllActive(request.sendToAllActiveOrDefault())
                .sentByUserId(userDetails.getUserId())
                .build());

        return ResponseEntity.ok(SendCampaignResponse.from(result));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        campaignUseCase.delete(id);
        return ResponseEntity.noContent().build();
    }
}
