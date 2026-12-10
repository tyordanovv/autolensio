-- V2__create_analytics_configurations_table.sql

-- Create analytics_configurations table
CREATE TABLE IF NOT EXISTS analytics_configurations (
                                          id BIGSERIAL PRIMARY KEY,
                                          user_id VARCHAR(255) NOT NULL,
                                          configuration_name VARCHAR(100) NOT NULL,
                                          make VARCHAR(255) NOT NULL,
                                          model VARCHAR(255) NOT NULL,
                                          generation VARCHAR(255) NOT NULL,
                                          min_ps INTEGER,
                                          max_ps INTEGER,
                                          min_year INTEGER,
                                          max_year INTEGER,
                                          min_km INTEGER,
                                          max_km INTEGER,
                                          fuel VARCHAR(50),
                                          created_at TIMESTAMP NOT NULL,
                                          updated_at TIMESTAMP NOT NULL,
                                          CONSTRAINT uk_user_config_name UNIQUE (user_id, configuration_name)
);

-- Create index for faster user lookups
CREATE INDEX IF NOT EXISTS idx_analytics_config_user_id ON analytics_configurations(user_id);

-- Create index for created_at ordering (if needed for pagination)
CREATE INDEX IF NOT EXISTS idx_analytics_config_created_at ON analytics_configurations(created_at DESC);

-- Optional: Add comments for documentation
COMMENT ON TABLE analytics_configurations IS 'Stores user-saved analytics filter configurations';
COMMENT ON COLUMN analytics_configurations.user_id IS 'Reference to the user who created this configuration';
COMMENT ON COLUMN analytics_configurations.configuration_name IS 'User-defined name for the configuration';
COMMENT ON COLUMN analytics_configurations.fuel IS 'Fuel/engine type filter';