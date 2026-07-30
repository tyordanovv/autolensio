package com.autolendio.autolendio_analytics.adapter.in.web.security;

import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;

@Getter
@Builder
public class CustomUserDetails implements UserDetails {

    private final String userId;
    private final String username;
    private final String email;
    private final String password;
    private final boolean enabled;
    private final boolean accountNonExpired;
    private final boolean accountNonLocked;
    private final boolean credentialsNonExpired;
    private final Collection<? extends GrantedAuthority> authorities;

    private final UserSubscriptionPlan subscriptionPlan;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return accountNonExpired;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return credentialsNonExpired;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    public UserSubscriptionPlan.PlanType getPlanType() {
        return subscriptionPlan.getPlanType();
    }

    public int getModelLimit() {
        return subscriptionPlan.getModelLimitPerMonth();
    }

    public int getQueryLimit() {
        return subscriptionPlan.getQueryLimitPerMonth();
    }

    public boolean isPremiumOrHigher() {
        return subscriptionPlan.getPlanType() == UserSubscriptionPlan.PlanType.PREMIUM ||
                subscriptionPlan.getPlanType() == UserSubscriptionPlan.PlanType.ENTERPRISE;
    }
}
