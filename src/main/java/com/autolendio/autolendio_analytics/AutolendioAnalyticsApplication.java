package com.autolendio.autolendio_analytics;

import org.flywaydb.core.Flyway;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;

import javax.sql.DataSource;

@SpringBootApplication
@EnableAsync
public class AutolendioAnalyticsApplication {
	static void main(String[] args) {
		SpringApplication.run(AutolendioAnalyticsApplication.class, args);
	}

	@Bean
	public CommandLineRunner testFlyway(DataSource dataSource) {
		return args -> {
			System.out.println("=== FLYWAY DEBUG ===");

			try {
				Flyway flyway = Flyway.configure()
						.dataSource(dataSource)
						.locations("classpath:db/migration")
						.baselineOnMigrate(true)
						.load();

				System.out.println("Flyway configured successfully!");
				System.out.println("Current migrations: " + flyway.info().applied().length);

				// Run migration
				flyway.migrate();
				System.out.println("Flyway migration completed!");

			} catch (Exception e) {
				System.err.println("Flyway error: " + e.getMessage());
				e.printStackTrace();
			}
		};
	}
}
