package com.autolendio.autolendio_analytics.infrastructure.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Client mistakes answer 4xx; only our own failures answer 500 (each 500 is posted to the team chat). */
class GlobalExceptionHandlerTest {

    @RestController
    static class ProbeController {

        record Body(String name, int count) {
        }

        @GetMapping("/duplicate")
        String duplicate() {
            throw new DuplicateNameException("Configuration with name 'Golf' already exists");
        }

        @GetMapping("/missing")
        String missing() {
            throw new NotFoundException("Trip not found: 5");
        }

        @GetMapping("/needs-param")
        String needsParam(@RequestParam String from) {
            return from;
        }

        @PostMapping("/body")
        String body(@RequestBody Body body) {
            return body.name();
        }

        @GetMapping("/gone")
        String gone() {
            throw new ResponseStatusException(HttpStatus.GONE, "This link has expired");
        }

        @GetMapping("/broken")
        String broken() {
            throw new IllegalStateException("database is on fire");
        }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void aDuplicateNameIsAConflict() throws Exception {
        mockMvc.perform(get("/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_NAME"))
                .andExpect(jsonPath("$.message").value("Configuration with name 'Golf' already exists"));
    }

    @Test
    void aMissingItemIsNotFound() throws Exception {
        mockMvc.perform(get("/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void aMissingQueryParameterIsABadRequest() throws Exception {
        mockMvc.perform(get("/needs-param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void malformedJsonIsABadRequest() throws Exception {
        mockMvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void anUnsupportedContentTypeKeepsItsStatus() throws Exception {
        mockMvc.perform(post("/body").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void aResponseStatusExceptionKeepsItsStatusAndReason() throws Exception {
        mockMvc.perform(get("/gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("This link has expired"));
    }

    @Test
    void ourOwnFailureIsStillA500WithoutItsMessage() throws Exception {
        mockMvc.perform(get("/broken"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }
}
