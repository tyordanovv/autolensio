package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.model.configuration.SaveConfigurationCommand;
import com.autolendio.autolendio_analytics.domain.model.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.port.out.AnalyticsConfigurationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.AnalyticsConfigurationQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.exception.UnauthorizedAccessException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class AnalyticsConfigurationService {

    private final AnalyticsConfigurationQueryPort queryPort;
    private final AnalyticsConfigurationCommandPort commandPort;

    @Transactional
    public AnalyticsConfiguration save(SaveConfigurationCommand command) {
        log.info("Saving analytics configuration '{}' for user '{}'",
                command.configurationName(), command.userId());

        // Check for duplicate name (only if creating new)
        if (command.id() == null) {
            if (queryPort.existsByUserIdAndConfigurationName(
                    command.userId(), command.configurationName())) {
                throw new DuplicateNameException(
                        "Configuration with name '" + command.configurationName() + "' already exists");
            }
        }

        AnalyticsConfiguration configuration;

        if (command.id() != null) {
            // Update existing
            configuration = queryPort.findById(command.id())
                    .orElseThrow(() -> new NotFoundException(
                            "Configuration not found with id: " + command.id()))
                    .withConfigurationName(command.configurationName())
                    .withMake(command.make())
                    .withModel(command.model())
                    .withGeneration(command.generation())
                    .withMinPs(command.minPs())
                    .withMaxPs(command.maxPs())
                    .withMinYear(command.minYear())
                    .withMaxYear(command.maxYear())
                    .withMinKm(command.minKm())
                    .withMaxKm(command.maxKm())
                    .withFuel(command.fuel())
                    .withUpdatedAt(Instant.now());
        } else {
            // Create new
            configuration = AnalyticsConfiguration.create(
                    command.userId(),
                    command.configurationName(),
                    command.make(),
                    command.model(),
                    command.generation(),
                    command.minPs(),
                    command.maxPs(),
                    command.minYear(),
                    command.maxYear(),
                    command.minKm(),
                    command.maxKm(),
                    command.fuel()
            );
        }

        return commandPort.save(configuration);
    }

    public List<AnalyticsConfiguration> getUserConfigurations(String userId) {
        log.debug("Fetching configurations for user '{}'", userId);
        return queryPort.findByUserId(userId);
    }

    public Optional<AnalyticsConfiguration> getById(Long id) {
        return queryPort.findById(id);
    }

    @Transactional
    public void delete(Long id, String userId) {
        log.info("Deleting configuration '{}' for user '{}'", id, userId);

        AnalyticsConfiguration config = queryPort.findById(id)
                .orElseThrow(() -> new NotFoundException(
                        "Configuration not found with id: " + id));

        if (!config.getUserId().equals(userId)) {
            throw new UnauthorizedAccessException(
                    "User not authorized to delete this configuration");
        }

        commandPort.deleteById(id);
    }
}