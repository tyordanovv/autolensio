package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.SendAdminEmailRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.SendTestEmailRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.SendTestEmailResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.AdminEmailResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.SendAdminEmailResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AdminEmailUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/emails")
@RequiredArgsConstructor
@Slf4j
public class AdminEmailController {

    private final AdminEmailUseCase adminEmailUseCase;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SendAdminEmailResponse> sendEmail(
            @Valid @RequestBody SendAdminEmailRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        log.info("Admin {} sending email '{}'", userDetails.getUserId(), request.subject());

        SendAdminEmailResult result = adminEmailUseCase.send(SendAdminEmailCommand.builder()
                .subject(request.subject())
                .htmlBody(request.htmlBody())
                .recipientUserIds(request.recipientUserIds())
                .sendToAllActive(request.sendToAllActiveOrDefault())
                .sentByUserId(userDetails.getUserId())
                .build());

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(SendAdminEmailResponse.from(result));
    }

    @PostMapping("/test")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SendTestEmailResponse> sendTestEmail(
            @Valid @RequestBody SendTestEmailRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        log.info("Admin {} sending a test copy of '{}'", userDetails.getUserId(), request.subject());
        String sentTo = adminEmailUseCase.sendTest(
                request.subject(), request.htmlBody(), userDetails.getUserId());
        return ResponseEntity.ok(new SendTestEmailResponse(sentTo));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminEmailResponse>> getHistory() {
        log.info("Admin fetching email history");

        List<AdminEmailResponse> history = adminEmailUseCase.getHistory()
                .stream()
                .map(AdminEmailResponse::from)
                .toList();

        return ResponseEntity.ok(history);
    }
}
