package com.autolendio.autolendio_analytics.domain.model.system;

import java.time.Instant;

/**
 * Which commit a running app was built from, as stamped by its deploy workflow.
 *
 * @param commit  the full git SHA, or {@code "local"} for a build made outside the workflow
 * @param subject the commit's first line; may be empty
 * @param builtAt when the workflow built it; null when unknown
 */
public record DeployedVersion(String commit, String subject, Instant builtAt) {

    public static final String LOCAL_BUILD = "local";

    public boolean isLocalBuild() {
        return commit == null || commit.isBlank() || LOCAL_BUILD.equals(commit);
    }

    public String shortCommit() {
        return isLocalBuild() ? LOCAL_BUILD : commit.substring(0, Math.min(7, commit.length()));
    }
}
