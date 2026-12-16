package com.autolendio.autolendio_analytics.infrastructure.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.autolendio.autolendio_analytics.support.LogCapture;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class OutboundCallLoggerTest {

    private static final ClientHttpRequestExecution ACCEPTED =
            (request, body) -> new MockClientHttpResponse(new byte[0], HttpStatus.ACCEPTED);

    private final OutboundCallLogger interceptor = new OutboundCallLogger("scraper");
    private LogCapture logs;

    @BeforeEach
    void capture() {
        logs = LogCapture.of(OutboundCallLogger.class);
    }

    @AfterEach
    void release() {
        logs.close();
    }

    @Test
    void logsCallsThatDoWorkAtInfoWithoutTheQueryString() throws Exception {
        var request = new MockClientHttpRequest(HttpMethod.POST, URI.create("http://scraper/run?secret=x"));

        interceptor.intercept(request, new byte[0], ACCEPTED);

        ILoggingEvent event = onlyEvent();
        assertEquals(Level.INFO, event.getLevel());
        assertTrue(event.getFormattedMessage()
                        .matches("service=scraper method=POST path=/run status=202 durationMs=\\d+"),
                event.getFormattedMessage());
    }

    @Test
    void keepsPolledReadsAtDebug() throws Exception {
        var request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://scraper/metrics"));

        interceptor.intercept(request, new byte[0], ACCEPTED);

        assertEquals(Level.DEBUG, onlyEvent().getLevel());
    }

    @Test
    void recordsAConnectionFailureAndRethrowsIt() {
        var request = new MockClientHttpRequest(HttpMethod.POST, URI.create("http://scraper/run"));
        IOException failure = new ConnectException("refused");

        IOException thrown = assertThrows(IOException.class, () -> interceptor.intercept(request, new byte[0],
                (req, body) -> {
                    throw failure;
                }));

        assertSame(failure, thrown);
        assertTrue(onlyEvent().getFormattedMessage().contains("status=ConnectException"));
    }

    @Test
    void everyClientFromTheFactoryLogsItsCalls() {
        RestClient.Builder builder = new OutboundHttpClients(ObservationRegistry.create()).builder("eurostat")
                .baseUrl("http://eurostat");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://eurostat/data")).andRespond(withStatus(HttpStatus.OK));

        builder.build().post().uri("/data").retrieve().toBodilessEntity();

        server.verify();
        assertTrue(onlyEvent().getFormattedMessage().startsWith("service=eurostat method=POST path=/data status=200"));
    }

    @Test
    void aPathMaskKeepsASecretInThePathOutOfTheLog() {
        RestClient.Builder builder = new OutboundHttpClients(ObservationRegistry.create())
                .builder("telegram", path -> path.replaceFirst("^/bot[^/]*", "/bot***"))
                .baseUrl("http://telegram");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://telegram/bot123:SECRET/sendMessage")).andRespond(withStatus(HttpStatus.OK));

        builder.build().post().uri("/bot123:SECRET/sendMessage").retrieve().toBodilessEntity();

        server.verify();
        String line = onlyEvent().getFormattedMessage();
        assertTrue(line.startsWith("service=telegram method=POST path=/bot***/sendMessage status=200"), line);
        assertFalse(line.contains("SECRET"), line);
    }

    private ILoggingEvent onlyEvent() {
        assertEquals(1, logs.events().size(), () -> "logged: " + logs.events());
        return logs.events().getFirst();
    }
}
