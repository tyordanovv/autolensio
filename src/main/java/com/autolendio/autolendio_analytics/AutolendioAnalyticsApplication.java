package com.autolendio.autolendio_analytics;

import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class AutolendioAnalyticsApplication {
	static void main(String[] args) {
		SpringApplication.run(AutolendioAnalyticsApplication.class, args);
	}

	@Bean
	public CommandLineRunner testFlyway(DataSource dataSource) {
		return _ -> {

			try {
				Flyway flyway = Flyway.configure()
						.dataSource(dataSource)
						.locations("classpath:db/migration")
						.baselineOnMigrate(true)
						.load();
				// Run migration
				flyway.migrate();

			} catch (Exception e) {
				log.error("Flyway migration failed; the app keeps running on the previous schema", e);
			}
		};
	}
}
