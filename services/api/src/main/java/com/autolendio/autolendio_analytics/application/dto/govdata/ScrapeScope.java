package com.autolendio.autolendio_analytics.application.dto.govdata;

/**
 * What the scraper covers for one catalog model.
 *
 * @param floorYear the {@code ot-YYYY} model-year floor of its endpoint, or null when every year is scraped.
 *                  With several endpoints the widest scope wins.
 */
public record ScrapeScope(String make, String model, Integer floorYear) {
}
