package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.CarrierProfileView;
import com.autolendio.autolendio_analytics.application.dto.transport.UpdateCarrierProfileCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.transport.UpdateCarrierProfileUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Company details of a carrier account: what a dealer sees on its trips and gets on a contact
 * reveal (name, city, phone). The rule about the verified label lives on
 * {@link User#withCarrierCompany}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarrierProfileService implements UpdateCarrierProfileUseCase {

    private final UserQueryPort userQueryPort;

    @Transactional
    @Override
    public CarrierProfileView updateProfile(UpdateCarrierProfileCommand command) {
        User user = userQueryPort.findById(command.carrierId())
                .orElseThrow(() -> new NotFoundException("User not found: " + command.carrierId()));

        User saved = userQueryPort.save(user.withCarrierCompany(
                command.companyName().trim(),
                command.companyCity().trim(),
                blankToNull(command.companyEik()),
                command.phone().trim()));

        boolean verificationReset = user.isCarrierVerified() && !saved.isCarrierVerified();
        if (verificationReset) {
            log.info("Carrier '{}' changed company name or ЕИК; verified label removed until re-checked", command.carrierId());
        } else {
            log.info("Carrier '{}' updated company details", command.carrierId());
        }

        return new CarrierProfileView(saved.getCompanyName(), saved.getCompanyCity(), saved.getCompanyEik(),
                saved.getPhone(), saved.isCarrierVerified(), verificationReset);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
