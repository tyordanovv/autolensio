package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.UpdateCarrierVerifiedRequest;
import com.autolendio.autolendio_analytics.domain.port.in.admin.VerifyCarrierUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/carriers")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminCarrierController {

    private final VerifyCarrierUseCase verifyCarrierUseCase;

    /**
     * Unverified carriers can already publish trips — this just adds the "Проверена фирма"
     * label once an admin has checked the company (ЕИК + phone call).
     */
    @PatchMapping("/{userId}/verified")
    public ResponseEntity<Void> setVerified(@PathVariable String userId, @Valid @RequestBody UpdateCarrierVerifiedRequest request) {
        log.info("Admin setting carrier '{}' verified={}", userId, request.verified());

        verifyCarrierUseCase.setVerified(userId, request.verified());
        return ResponseEntity.ok().build();
    }
}
