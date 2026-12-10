package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.configuration.SaveConfigurationCommand;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.port.in.analytics.AnalyticsConfigurationUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.AnalyticsConfigurationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.AnalyticsConfigurationQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.exception.UnauthorizedAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsConfigurationService implements AnalyticsConfigurationUseCase {

    private final AnalyticsConfigurationQueryPort queryPort;
    private final AnalyticsConfigurationCommandPort commandPort;

    @Transactional
    public AnalyticsConfiguration save(SaveConfigurationCommand command) {

        if (command.id() == null) {
            return create(command);
        }

        return update(command);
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
        AnalyticsConfiguration configuration = loadOwned(id, userId);
        commandPort.deleteById(configuration.getId());
    }

    private AnalyticsConfiguration create(SaveConfigurationCommand command) {

        AnalyticsConfiguration configuration =
                AnalyticsConfiguration.create(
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

        return persist(configuration, command.configurationName());
    }

    private AnalyticsConfiguration update(SaveConfigurationCommand command) {

        AnalyticsConfiguration existing =
                loadOwned(command.id(), command.userId());

        AnalyticsConfiguration updated =
                existing.update(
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

        return persist(updated, command.configurationName());
    }

    private AnalyticsConfiguration persist(
            AnalyticsConfiguration configuration,
            String configurationName
    ) {
        try {
            return commandPort.save(configuration);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateNameException(
                    "Configuration with name '%s' already exists"
                            .formatted(configurationName)
            );
        }
    }

    private AnalyticsConfiguration loadOwned(Long id, String userId) {
        AnalyticsConfiguration configuration = queryPort.findById(id)
                .orElseThrow(() -> new NotFoundException("Configuration not found: " + id));

        if (!configuration.getUserId().equals(userId)) {
            throw new UnauthorizedAccessException(
                    "User not authorized for configuration: " + id);
        }

        return configuration;
    }
}