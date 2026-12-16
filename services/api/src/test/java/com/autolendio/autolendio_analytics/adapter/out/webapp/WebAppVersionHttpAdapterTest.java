package com.autolendio.autolendio_analytics.adapter.out.webapp;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WebAppVersionHttpAdapterTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final WebAppVersionHttpAdapter adapter = new WebAppVersionHttpAdapter(builder);

    @Test
    void readsTheStampedVersion() {
        server.expect(request -> assertTrue(request.getURI().toString()
                        .matches("https://tovar\\.test/version\\.json\\?t=\\d+"), request.getURI().toString()))
                .andRespond(withSuccess("{\"commit\":\"abc1234def\",\"subject\":\"Fix\",\"builtAt\":\"2026-12-16T10:00:00Z\"}",
                        MediaType.APPLICATION_JSON));

        Optional<DeployedVersion> version = adapter.fetch("https://tovar.test/");

        assertEquals(Optional.of(new DeployedVersion("abc1234def", "Fix", Instant.parse("2026-12-16T10:00:00Z"))), version);
    }

    @Test
    void theSpaFallbackPageMeansNoVersionYet() {
        server.expect(request -> { }).andRespond(withSuccess("<!doctype html><html></html>", MediaType.TEXT_HTML));

        assertTrue(adapter.fetch("https://dashboard.test").isEmpty());
    }

    @Test
    void anErrorMeansNoVersion() {
        server.expect(request -> { }).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertTrue(adapter.fetch("https://dashboard.test").isEmpty());
        assertTrue(adapter.fetch(null).isEmpty());
    }

    @Test
    void aMissingCommitOrBadTimeIsHandled() {
        assertTrue(WebAppVersionHttpAdapter.parse("{\"subject\":\"x\"}").isEmpty());
        assertEquals(Optional.of(new DeployedVersion("abc1234", "", null)),
                WebAppVersionHttpAdapter.parse("{\"commit\":\"abc1234\",\"builtAt\":\"yesterday\"}"));
    }
}
