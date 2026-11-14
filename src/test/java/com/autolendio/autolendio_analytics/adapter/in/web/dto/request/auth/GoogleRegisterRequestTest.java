package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The Google completion form must enforce exactly the registration form's profile rules. */
class GoogleRegisterRequestTest {

    private static ValidatorFactory factory;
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

    private static GoogleRegisterRequest dealer(Boolean officialDealer, String dealershipName, String storefrontUrl) {
        return new GoogleRegisterRequest("signup-token", "Иван", "Петров", "0888123456", "DEALER",
                officialDealer, dealershipName, "Пловдив", null, null, null, "2026-07-13-draft", null, storefrontUrl);
    }

    private static Set<String> invalidFields(GoogleRegisterRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void aCompleteDealerIsValid() {
        GoogleRegisterRequest request = dealer(true, "Autotrade95", "https://AutoTrade95.mobile.bg/");

        assertTrue(invalidFields(request).isEmpty());
        assertEquals("https://autotrade95.mobile.bg", request.storefrontUrlOrNull());
        assertTrue(request.marketingConsentOrDefault(), "missing consent defaults to the checked box");
    }

    @Test
    void inheritsTheSharedCrossFieldChecks() {
        assertEquals(Set.of("dealershipInfoComplete"), invalidFields(dealer(true, " ", null)));
        assertEquals(Set.of("storefrontUrlValid"), invalidFields(dealer(true, "Autotrade95", "https://www.mobile.bg/obiava-1")));
    }

    @Test
    void aCarrierNeedsItsCompany() {
        GoogleRegisterRequest carrier = new GoogleRegisterRequest("signup-token", "Иван", "Петров", "0888123456",
                "carrier", null, null, null, null, "Пловдив", null, "2026-07-13-draft", false, null);

        assertEquals(Set.of("companyInfoComplete"), invalidFields(carrier));
    }

    @Test
    void requiresTheSignupTokenAndTerms() {
        GoogleRegisterRequest request = new GoogleRegisterRequest(" ", "Иван", "Петров", null, null,
                false, null, null, null, null, null, "", true, null);

        assertEquals(Set.of("signupToken", "acceptedTermsVersion"), invalidFields(request));
    }
}
