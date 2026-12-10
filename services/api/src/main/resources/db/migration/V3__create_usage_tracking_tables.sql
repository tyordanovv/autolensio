-- Create user_subscription_plans table
CREATE TABLE user_subscription_plans (
                                         id BIGSERIAL PRIMARY KEY,
                                         user_id VARCHAR(255) NOT NULL UNIQUE,
                                         plan_type VARCHAR(20) NOT NULL,
                                         model_limit_per_month INTEGER NOT NULL,
                                         query_limit_per_month INTEGER NOT NULL,
                                         created_at TIMESTAMP NOT NULL,
                                         updated_at TIMESTAMP NOT NULL,
                                         CONSTRAINT chk_plan_type CHECK (plan_type IN ('FREE', 'BASIC', 'PREMIUM', 'ENTERPRISE'))
);

-- Create user_usage_limits table
CREATE TABLE user_usage_limits (
                                   id BIGSERIAL PRIMARY KEY,
                                   user_id VARCHAR(255) NOT NULL,
                                   usage_month VARCHAR(7) NOT NULL,
                                   unique_models_queried INTEGER NOT NULL DEFAULT 0,
                                   total_queries INTEGER NOT NULL DEFAULT 0,
                                   last_updated TIMESTAMP NOT NULL,
                                   CONSTRAINT uk_user_usage_month UNIQUE (user_id, usage_month),
                                   CONSTRAINT chk_usage_month_format CHECK (usage_month ~ '^\d{4}-\d{2}$')
);

-- Create user_analytics_usage table
CREATE TABLE user_analytics_usage (
                                      id BIGSERIAL PRIMARY KEY,
                                      user_id VARCHAR(255) NOT NULL,
                                      make VARCHAR(100) NOT NULL,
                                      model VARCHAR(100) NOT NULL,
                                      generation VARCHAR(100) NOT NULL,
                                      usage_month VARCHAR(7) NOT NULL,
                                      queried_at TIMESTAMP NOT NULL,
                                      query_fingerprint VARCHAR(64) NOT NULL,
                                      CONSTRAINT chk_usage_analytics_month_format CHECK (usage_month ~ '^\d{4}-\d{2}$')
);

-- Create indexes for performance
CREATE INDEX idx_user_subscription_plans_user_id ON user_subscription_plans(user_id);
CREATE INDEX idx_user_usage_limits_user_month ON user_usage_limits(user_id, usage_month);
CREATE INDEX idx_user_analytics_usage_user_month ON user_analytics_usage(user_id, usage_month);
CREATE INDEX idx_user_analytics_usage_user_model_month ON user_analytics_usage(user_id, make, model, generation, usage_month);
CREATE INDEX idx_user_analytics_usage_queried_at ON user_analytics_usage(queried_at DESC);

-- Add comments
COMMENT ON TABLE user_subscription_plans IS 'Stores user subscription plan information and limits';
COMMENT ON TABLE user_usage_limits IS 'Aggregated usage statistics per user per month';
COMMENT ON TABLE user_analytics_usage IS 'Detailed log of all analytics queries by users';

COMMENT ON COLUMN user_usage_limits.usage_month IS 'Format: YYYY-MM (e.g., 2025-02)';
COMMENT ON COLUMN user_analytics_usage.usage_month IS 'Format: YYYY-MM (e.g., 2025-02)';
COMMENT ON COLUMN user_analytics_usage.query_fingerprint IS 'SHA-256 hash of query parameters for deduplication';
