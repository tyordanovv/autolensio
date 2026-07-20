-- Tracks which of the app's short onboarding tours (dashboard, search, garage)
-- each dealer has completed. A separate table rather than columns on `users`,
-- matching how this schema already handles one-user-has-many-X data
-- (user_analytics_usage, analytics_configurations). The composite PK makes a
-- repeat completion a no-op insert rather than a duplicate row.
CREATE TABLE user_onboarding_progress (
    user_id VARCHAR(255) NOT NULL,
    tour_key VARCHAR(50) NOT NULL,
    completed_at TIMESTAMP NOT NULL,
    PRIMARY KEY (user_id, tour_key)
);

COMMENT ON TABLE user_onboarding_progress IS 'Which onboarding tours each user has completed or skipped';
COMMENT ON COLUMN user_onboarding_progress.tour_key IS 'One of: dashboard, search, garage';
