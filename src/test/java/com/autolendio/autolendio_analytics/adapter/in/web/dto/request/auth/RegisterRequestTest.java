package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RegisterRequestTest {

    private static jakarta.validation.ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static RegisterRequest withStorefront(String storefrontUrl) {
        return new RegisterRequest("dealer@example.com", "Password123", "Ivan", "Petrov", "0888123456",
                "DEALER", true, "Autotrade95", "Пловдив", null, null, null,
                "2026-07-13-draft", true, storefrontUrl);
    }

    private static Set<ConstraintViolation<RegisterRequest>> violations(RegisterRequest request) {
        return validator.validate(request);
    }

    @Test
    void storefrontIsOptional() {
        assertTrue(violations(withStorefront(null)).isEmpty());
        assertTrue(violations(withStorefront("  ")).isEmpty());
        assertNull(withStorefront("  ").storefrontUrlOrNull());
    }

    @Test
    void storefrontIsNormalizedTheWayTheImportNormalizesIt() {
        RegisterRequest request = withStorefront(" https://AutoTrade95.mobile.bg/ ");

        assertTrue(violations(request).isEmpty());
        assertEquals("https://autotrade95.mobile.bg", request.storefrontUrlOrNull());
    }

    @Test
    void aLinkThatIsNotAStorefrontIsRejected() {
        assertFalse(violations(withStorefront("https://www.mobile.bg/obiava-11784235755537261")).isEmpty());
        assertFalse(violations(withStorefront("autotrade95")).isEmpty());
    }

    private static RegisterRequest carrierRequest(String companyName, String companyCity, String phone) {
        return new RegisterRequest("carrier@example.com", "Password123", "Ivan", "Petrov", phone,
                "CARRIER", null, null, null, companyName, companyCity, "123456789",
                "2026-07-13-draft", true, null);
    }

    @Test
    void missingAccountTypeDefaultsToDealer() {
        RegisterRequest request = withStorefront(null);
        assertEquals(com.autolendio.autolendio_analytics.domain.model.auth.User.AccountType.DEALER,
                request.accountTypeOrDefault());
        assertFalse(request.isCarrier());
    }

    @Test
    void carrierAccountTypeIsRecognizedCaseInsensitively() {
        RegisterRequest request = carrierRequest("ТрансАвто", "Пловдив", "0888123456");
        assertEquals(com.autolendio.autolendio_analytics.domain.model.auth.User.AccountType.CARRIER,
                request.accountTypeOrDefault());
        assertTrue(request.isCarrier());
        assertTrue(violations(request).isEmpty());
    }

    @Test
    void carrierRegistrationRequiresCompanyNameCityAndPhone() {
        assertFalse(violations(carrierRequest(null, "Пловдив", "0888123456")).isEmpty());
        assertFalse(violations(carrierRequest("ТрансАвто", null, "0888123456")).isEmpty());
        assertFalse(violations(carrierRequest("ТрансАвто", "Пловдив", null)).isEmpty());
    }

    @Test
    void carrierNeverGetsDealershipOrStorefrontFields() {
        RegisterRequest request = new RegisterRequest("carrier@example.com", "Password123", "Ivan", "Petrov",
                "0888123456", "CARRIER", true, "Should be ignored", "Also ignored",
                "ТрансАвто", "Пловдив", "123456789", "2026-07-13-draft", true,
                "https://autotrade95.mobile.bg");

        assertFalse(request.officialDealerOrDefault());
        assertNull(request.storefrontUrlOrNull());
        assertEquals("ТрансАвто", request.companyNameOrNull());
    }
}
