package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.SaveScrapeEndpointCommand;
import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import com.autolendio.autolendio_analytics.domain.port.in.admin.ScrapeEndpointUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages the scraper's endpoint list (formerly a flat endpoints.txt file - see V21
 * migration). getAll() flags each endpoint with hasMatchingGeneration by cross-checking
 * car_generations, the same way the Opel Crossland/Grandland typo should have been
 * caught: a make/model with no generation defined can never get a computed_generation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ScrapeEndpointService implements ScrapeEndpointUseCase {

    private final ScrapeEndpointQueryPort queryPort;
    private final ScrapeEndpointCommandPort commandPort;
    private final CarGenerationQueryPort generationQueryPort;

    @Transactional
    @Override
    public ScrapeEndpointView create(SaveScrapeEndpointCommand command) {
        ScrapeEndpoint endpoint = ScrapeEndpoint.create(command.url(), command.make(), command.model());
        ScrapeEndpoint saved = persist(endpoint);
        return ScrapeEndpointView.from(saved, hasMatchingGeneration(saved.getMake(), saved.getModel()));
    }

    @Transactional
    @Override
    public ScrapeEndpointView update(Long id, SaveScrapeEndpointCommand command) {
        ScrapeEndpoint existing = queryPort.findById(id)
                .orElseThrow(() -> new NotFoundException("Scrape endpoint not found: " + id));

        ScrapeEndpoint updated = existing.update(command.url(), command.make(), command.model(), command.active());
        ScrapeEndpoint saved = persist(updated);
        return ScrapeEndpointView.from(saved, hasMatchingGeneration(saved.getMake(), saved.getModel()));
    }

    @Transactional
    @Override
    public void delete(Long id) {
        queryPort.findById(id)
                .orElseThrow(() -> new NotFoundException("Scrape endpoint not found: " + id));
        commandPort.deleteById(id);
    }

    @Override
    public List<ScrapeEndpointView> getAll() {
        Set<String> generationKeys = generationKeys();
        return queryPort.findAll().stream()
                .map(e -> ScrapeEndpointView.from(e, generationKeys.contains(key(e.getMake(), e.getModel()))))
                .toList();
    }

    private ScrapeEndpoint persist(ScrapeEndpoint endpoint) {
        try {
            return commandPort.save(endpoint);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateNameException(
                    "A scrape endpoint for URL '%s' already exists".formatted(endpoint.getUrl()));
        }
    }

    private boolean hasMatchingGeneration(String make, String model) {
        return generationKeys().contains(key(make, model));
    }

    private Set<String> generationKeys() {
        return generationQueryPort.findAllGenerations().stream()
                .map(g -> key(g.make(), g.model()))
                .collect(Collectors.toSet());
    }

    private static String key(String make, String model) {
        return make.toLowerCase() + "|" + model.toLowerCase();
    }
}
