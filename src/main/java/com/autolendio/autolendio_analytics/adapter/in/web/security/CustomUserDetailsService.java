package com.autolendio.autolendio_analytics.adapter.in.web.security;

import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.UserSubscriptionPlanQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomUserDetailsService implements UserDetailsService {

    private final UserQueryPort userQueryPort;
    private final UserSubscriptionPlanQueryPort planQueryPort;
    private final SecurityProperties securityProperties;

    @Override
    public UserDetails loadUserByUsername(@NonNull String email) throws UsernameNotFoundException {
        log.debug("Loading user details for: {}", email);

        // Load user from your user table
        User user = userQueryPort.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        UserSubscriptionPlan plan = planQueryPort.findByUserId(user.getId().value())
                .orElseGet(() -> getDefaultFreePlan(user.getId().value()));

        return CustomUserDetails.builder()
                .userId(user.getId().value())
                .username(user.getEmail().value())
                .email(user.getEmail().value())
                .password(user.getPasswordHash().value())
                .enabled(user.isActive())
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .authorities(getAuthorities(user, plan))
                .subscriptionPlan(plan)
                .build();
    }

    private List<SimpleGrantedAuthority> getAuthorities(
            User user,
            UserSubscriptionPlan plan
    ) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();

        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        authorities.add(new SimpleGrantedAuthority("PLAN_" + plan.getPlanType().name()));

        if (isAdmin(user.getEmail().value())) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }

        return authorities;
    }

    private UserSubscriptionPlan getDefaultFreePlan(String userId) {
        return UserSubscriptionPlan.builder()
                .userId(userId)
                .planType(UserSubscriptionPlan.PlanType.FREE)
                .modelLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getModelLimit())
                .queryLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getQueryLimit())
                .build();
    }

    private boolean isAdmin(String email) {
        return securityProperties.adminEmails() != null &&
                securityProperties.adminEmails()
                        .stream()
                        .map(String::toLowerCase)
                        .anyMatch(admin -> admin.equals(email.toLowerCase()));
    }
}