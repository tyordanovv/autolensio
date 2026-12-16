package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.CorsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * The dealer product: analytics, the garage, market data and the data-freshness state behind
     * them. Carrier accounts (the transport app on tovar.autolensio.com) share the login, the
     * profile under /api/users and the transport endpoints, but none of this; their queries would
     * otherwise also count as analytics usage. Admins keep access whatever their own account type.
     */
    static final String[] DEALER_API = {
            "/api/dashboard/**",
            "/api/cars/**",
            "/api/analytics-configurations/**",
            "/api/dealer/**",
            "/api/market/**",
            "/api/system/**",
    };

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        // change-password requires a valid JWT even though it shares /api/auth/**
                        .requestMatchers(HttpMethod.POST, "/api/auth/change-password").authenticated()
                        .requestMatchers("/api/auth/**").permitAll()
                        // Tracking pixel is fetched anonymously by email clients
                        .requestMatchers(HttpMethod.GET, "/api/public/email-tracking/**").permitAll()
                        // ...and the dashboard posts the click beacon, possibly before a session exists
                        .requestMatchers(HttpMethod.POST, "/api/public/email-tracking/*/click").permitAll()
                        // Landing-page valuation form (lead capture) — IP rate limit applies
                        .requestMatchers(HttpMethod.POST, "/api/public/consumer-reports/**").permitAll()
                        // Unsubscribe/email-preferences page reached via a token link in campaign emails
                        .requestMatchers("/api/public/email-preferences", "/api/public/email-preferences/unsubscribe").permitAll()
                        // Catalog is public so the landing-page form can build its make/model/generation selects
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-generations").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(DEALER_API).hasAnyRole("DEALER", "ADMIN")
                        .anyRequest().authenticated()
                )
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                // Rate limiter runs after JWT so SecurityContext is populated for user-keyed limits
                .addFilterAfter(
                        rateLimitFilter,
                        JwtAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}