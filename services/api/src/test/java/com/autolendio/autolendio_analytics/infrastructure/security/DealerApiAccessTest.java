package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetailsService;
import com.autolendio.autolendio_analytics.domain.port.in.auth.RecordUserActivityUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import java.util.Arrays;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The account-type wall in {@link SecurityConfig}: carrier accounts (the transport app) share the
 * login with dealers but must never reach the dealer product. Runs the real filter chain against a
 * probe controller, so a mistake here shows up as a carrier getting in, or a dealer locked out.
 */
@WebMvcTest(properties = {"app.rate-limit.ip.capacity=10000", "app.rate-limit.ip.refill-per-minute=10000"})
@ContextConfiguration(classes = {
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RateLimitFilter.class,
        DealerApiAccessTest.ProbeController.class
})
class DealerApiAccessTest {

    private static final String[] DEALER_PATHS = {
            "/api/dashboard",
            "/api/dashboard/probe",
            "/api/cars/probe",
            "/api/analytics-configurations/probe",
            "/api/dealer/cars/probe",
            "/api/dealer/garage/probe",
            "/api/market/signals/probe",
            "/api/system/probe",
    };

    @Autowired private WebApplicationContext context;

    // Collaborators of the real JWT filter; no request here carries a token, so they stay idle.
    @MockitoBean private JwtTokenProvider jwtTokenProvider;
    @MockitoBean private CustomUserDetailsService customUserDetailsService;
    @MockitoBean private RecordUserActivityUseCase recordUserActivityUseCase;

    private MockMvc mockMvc;

    @RestController
    static class ProbeController {
        @GetMapping({
                "/api/dashboard", "/api/dashboard/probe", "/api/cars/probe", "/api/analytics-configurations/probe",
                "/api/dealer/cars/probe", "/api/dealer/garage/probe", "/api/market/signals/probe", "/api/system/probe",
                "/api/users/me", "/api/carrier/trips", "/api/carrier/profile/probe"
        })
        String probe() {
            return "ok";
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static CustomUserDetails account(String email, String... roles) {
        return CustomUserDetails.builder()
                .userId(email)
                .username(email)
                .email(email)
                .password("")
                .enabled(true)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .authorities(Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList())
                .build();
    }

    private static final CustomUserDetails DEALER = account("dealer@example.com", "USER", "DEALER");
    private static final CustomUserDetails CARRIER = account("carrier@example.com", "USER", "CARRIER");
    private static final CustomUserDetails CARRIER_ADMIN = account("admin@example.com", "USER", "CARRIER", "ADMIN");

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/dashboard", "/api/dashboard/probe", "/api/cars/probe", "/api/analytics-configurations/probe",
            "/api/dealer/cars/probe", "/api/dealer/garage/probe", "/api/market/signals/probe", "/api/system/probe"
    })
    void carriersAreKeptOutOfTheDealerProduct(String path) throws Exception {
        mockMvc.perform(get(path).with(user(CARRIER))).andExpect(status().isForbidden());
    }

    @Test
    void dealersStillReachEveryDealerEndpoint() throws Exception {
        for (String path : DEALER_PATHS) {
            mockMvc.perform(get(path).with(user(DEALER))).andExpect(status().isOk());
        }
    }

    @Test
    void adminsReachTheDealerProductWhateverTheirAccountType() throws Exception {
        for (String path : DEALER_PATHS) {
            mockMvc.perform(get(path).with(user(CARRIER_ADMIN))).andExpect(status().isOk());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/users/me", "/api/carrier/trips", "/api/carrier/profile/probe"})
    void carriersReachTheirOwnAndSharedEndpoints(String path) throws Exception {
        mockMvc.perform(get(path).with(user(CARRIER))).andExpect(status().isOk());
    }

    @Test
    void anonymousRequestsAreRejectedOnDealerEndpoints() throws Exception {
        mockMvc.perform(get("/api/dashboard/probe")).andExpect(status().is4xxClientError());
    }
}
