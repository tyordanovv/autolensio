package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import org.springframework.stereotype.Component;

@Component
public class UserEntityMapper {

    public User toDomain(UserEntity entity) {
        if (entity == null) return null;

        return User.builder()
                .id(User.UserId.fromString(entity.getId()))
                .email(new User.Email(entity.getEmail()))
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .passwordHash(entity.getPasswordHash() != null ? new User.PasswordHash(entity.getPasswordHash()) : null)
                .googleSubject(entity.getGoogleSubject())
                .phone(entity.getPhone())
                .country(entity.getCountry())
                .officialDealer(entity.isOfficialDealer())
                .dealershipName(entity.getDealershipName())
                .dealershipCity(entity.getDealershipCity())
                .accountType(User.AccountType.valueOf(entity.getAccountType()))
                .companyName(entity.getCompanyName())
                .companyCity(entity.getCompanyCity())
                .companyEik(entity.getCompanyEik())
                .carrierVerified(entity.isCarrierVerified())
                .storefrontUrl(entity.getStorefrontUrl())
                .pendingStorefrontUrl(entity.getPendingStorefrontUrl())
                .emailVerified(entity.isEmailVerified())
                .emailVerifiedAt(entity.getEmailVerifiedAt())
                .isActive(entity.isActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .lastLoginAt(entity.getLastLoginAt())
                .lastSeenAt(entity.getLastSeenAt())
                .marketingConsent(entity.isMarketingConsent())
                .marketingConsentUpdatedAt(entity.getMarketingConsentUpdatedAt())
                .serviceNotifications(entity.isServiceNotifications())
                .serviceNotificationsUpdatedAt(entity.getServiceNotificationsUpdatedAt())
                .termsAcceptedAt(entity.getTermsAcceptedAt())
                .termsVersion(entity.getTermsVersion())
                .unsubscribeToken(entity.getUnsubscribeToken())
                .build();
    }

    public UserEntity toEntity(User domain) {
        if (domain == null) return null;

        UserEntity entity = new UserEntity();
        entity.setId(domain.getId().value());
        entity.setEmail(domain.getEmail().value());
        entity.setFirstName(domain.getFirstName());
        entity.setLastName(domain.getLastName());
        entity.setPasswordHash(domain.hasPassword() ? domain.getPasswordHash().value() : null);
        // Must round-trip like every other column: dropping it would unlink Google on every save.
        entity.setGoogleSubject(domain.getGoogleSubject());
        entity.setPhone(domain.getPhone());
        entity.setCountry(domain.getCountry() != null ? domain.getCountry() : User.DEFAULT_COUNTRY);
        entity.setOfficialDealer(domain.isOfficialDealer());
        entity.setDealershipName(domain.getDealershipName());
        entity.setDealershipCity(domain.getDealershipCity());
        // accountType defaults to DEALER on the domain side (User.create), so this is never null.
        entity.setAccountType(domain.getAccountType().name());
        entity.setCompanyName(domain.getCompanyName());
        entity.setCompanyCity(domain.getCompanyCity());
        entity.setCompanyEik(domain.getCompanyEik());
        entity.setCarrierVerified(domain.isCarrierVerified());
        // Must be carried across: save() merges this whole entity, so omitting it here would
        // clear the dealer's connected storefront on every login and password change.
        entity.setStorefrontUrl(domain.getStorefrontUrl());
        entity.setPendingStorefrontUrl(domain.getPendingStorefrontUrl());
        entity.setEmailVerified(domain.isEmailVerified());
        entity.setEmailVerifiedAt(domain.getEmailVerifiedAt());
        entity.setActive(domain.isActive());
        entity.setCreatedAt(domain.getCreatedAt());
        entity.setUpdatedAt(domain.getUpdatedAt());
        entity.setLastLoginAt(domain.getLastLoginAt());
        entity.setLastSeenAt(domain.getLastSeenAt());
        entity.setMarketingConsent(domain.isMarketingConsent());
        entity.setMarketingConsentUpdatedAt(domain.getMarketingConsentUpdatedAt());
        entity.setServiceNotifications(domain.isServiceNotifications());
        entity.setServiceNotificationsUpdatedAt(domain.getServiceNotificationsUpdatedAt());
        entity.setTermsAcceptedAt(domain.getTermsAcceptedAt());
        entity.setTermsVersion(domain.getTermsVersion());
        entity.setUnsubscribeToken(domain.getUnsubscribeToken());

        return entity;
    }
}