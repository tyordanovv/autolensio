package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.SaveDealerCarRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.AdminDealerCarResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.DealerCarResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.dealer.SaveDealerCarCommand;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerCarUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dealer/cars")
@RequiredArgsConstructor
@Slf4j
public class DealerCarController {

    private final DealerCarUseCase dealerCarService;

    @PostMapping
    public ResponseEntity<DealerCarResponse> submit(
            @Valid @RequestBody SaveDealerCarRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Dealer '{}' submitting car {}/{}", userId, request.make(), request.model());

        DealerCarResponse response = DealerCarResponse.from(
                dealerCarService.save(toCommand(request, userId, null))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<DealerCarResponse>> getMyCars(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Fetching dealer cars for user '{}'", userId);

        List<DealerCarResponse> cars = dealerCarService.getMyCars(userId)
                .stream()
                .map(DealerCarResponse::from)
                .toList();

        return ResponseEntity.ok(cars);
    }

    @PutMapping("/{id}")
    public ResponseEntity<DealerCarResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveDealerCarRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Dealer '{}' updating car '{}'", userId, id);

        DealerCarResponse response = DealerCarResponse.from(
                dealerCarService.save(toCommand(request, userId, id))
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminDealerCarResponse>> getAllCars() {
        log.info("Admin fetching all dealer cars");

        List<AdminDealerCarResponse> cars = dealerCarService.getAllCarsWithDealer()
                .stream()
                .map(AdminDealerCarResponse::from)
                .toList();

        return ResponseEntity.ok(cars);
    }

    private SaveDealerCarCommand toCommand(SaveDealerCarRequest request, String userId, Long id) {
        return SaveDealerCarCommand.builder()
                .id(id)
                .userId(userId)
                .make(request.make())
                .model(request.model())
                .generation(request.generation())
                .year(request.year())
                .km(request.km())
                .ps(request.ps())
                .fuelType(request.fuelType())
                .gearbox(request.gearbox())
                .engineSize(request.engineSize())
                .color(request.color())
                .awd(request.awd())
                .price(request.price())
                .purchasePrice(request.purchasePrice())
                .status(request.status())
                .publishedAt(request.publishedAt())
                .soldAt(request.soldAt())
                .build();
    }
}
