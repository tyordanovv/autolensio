package com.autolendio.autolendio_analytics.domain.port.in.admin;

/**
 * Tells the team chat when something breaks. Every method is safe to call from anywhere: none throws, and none
 * posts anything while the chat is not configured.
 */
public interface TeamAlertUseCase {

    /** A scheduled job threw. Posted at once, at most once per job per cooldown. */
    void jobFailed(String job, Throwable failure, String traceId);

    /** A request was answered with a 5xx. Only counted here; {@link #postServerErrors()} reports the batch. */
    void serverError(String method, String path, int status, String traceId);

    /** Posts the 5xx counted since the last post, once the cooldown since that post has passed. */
    void postServerErrors();

    /** Posts when the scraper is unreachable, its last run failed, or it has not finished one in too long. */
    void checkScraper();
}
