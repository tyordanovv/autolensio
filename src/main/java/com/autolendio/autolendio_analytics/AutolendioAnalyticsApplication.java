package com.autolendio.autolendio_analytics;

import org.flywaydb.core.Flyway;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class AutolendioAnalyticsApplication {
	static void main(String[] args) {
		SpringApplication.run(AutolendioAnalyticsApplication.class, args);
	}

	@Bean
	public CommandLineRunner testFlyway(DataSource dataSource) {
		return args -> {

			try {
				Flyway flyway = Flyway.configure()
						.dataSource(dataSource)
						.locations("classpath:db/migration")
						.baselineOnMigrate(true)
						.load();
				// Run migration
				flyway.migrate();

			} catch (Exception e) {
				e.printStackTrace();
			}
		};
	}
}
