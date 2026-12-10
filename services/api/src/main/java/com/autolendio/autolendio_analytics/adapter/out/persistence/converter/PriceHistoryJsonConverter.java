package com.autolendio.autolendio_analytics.adapter.out.persistence.converter;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json.PriceHistoryJson;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

@Slf4j
@Converter
public class PriceHistoryJsonConverter implements AttributeConverter<List<PriceHistoryJson>, String> {

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    @SneakyThrows
    public String convertToDatabaseColumn(List<PriceHistoryJson> priceHistory) {
        if (priceHistory == null || priceHistory.isEmpty()) {
            return "[]";
        }
        return mapper.writeValueAsString(priceHistory);
    }

    @Override
    @SneakyThrows
    public List<PriceHistoryJson> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.trim().isEmpty() || dbData.equals("[]")) {
            return Collections.emptyList();
        }
        try {
            return mapper.readValue(dbData, new TypeReference<>() {});
        } catch (Exception e) {
            log.error("Failed to parse price history JSON: {}", dbData, e);
            return Collections.emptyList();
        }
    }
}