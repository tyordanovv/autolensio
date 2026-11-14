package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uc_user_email", columnNames = "email")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private String id;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    // Null for accounts created through Google sign-in that never set a password (V43).
    @Column(name = "password_hash")
    private String passwordHash;

    // Google's stable account id ("sub"), set once the account has signed in with Google (V43).
    @Column(name = "google_subject")
    private String googleSubject;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "country", nullable = false, length = 2)
    private String country;

    @Column(name = "is_official_dealer", nullable = false)
    private boolean officialDealer;

    @Column(name = "dealership_name")
    private String dealershipName;

    @Column(name = "dealership_city", length = 100)
    private String dealershipCity;

    @Column(name = "account_type", nullable = false, length = 20)
    private String accountType;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "company_city", length = 100)
    private String companyCity;

    @Column(name = "company_eik", length = 20)
    private String companyEik;

    @Column(name = "carrier_verified", nullable = false)
    private boolean carrierVerified;

    // Normalized (https://<host>.mobile.bg) storefront URL from the dealer's last
    // successful import scan; read by the scraper nightly. Not unique by design.
    @Column(name = "storefront_url")
    private String storefrontUrl;

    // Storefront link from the registration form, awaiting email verification.
    @Column(name = "pending_storefront_url")
    private String pendingStorefrontUrl;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent;

    @Column(name = "marketing_consent_updated_at")
    private Instant marketingConsentUpdatedAt;

    @Column(name = "service_notifications", nullable = false)
    private boolean serviceNotifications = true;

    @Column(name = "service_notifications_updated_at")
    private Instant serviceNotificationsUpdatedAt;

    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    @Column(name = "terms_version", length = 40)
    private String termsVersion;

    @Column(name = "unsubscribe_token", nullable = false, length = 64)
    private String unsubscribeToken;

    // JPA lifecycle methods
    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}