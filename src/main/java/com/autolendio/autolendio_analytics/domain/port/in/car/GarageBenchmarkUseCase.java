package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;

import java.util.List;

public interface GarageBenchmarkUseCase {

    /**
     * Measures every car this dealer still has on the market — imported mobile.bg offers and
     * hand-entered rows alike — against its own slice of the market.
     *
     * <p>Cars that are already gone (a delisted import, a car marked SOLD) are deliberately
     * left out: their asking price is history, and "sold" in this data really means "delisted
     * at the last asking price", so a verdict on them would be a claim the data cannot support.
     *
     * <p>Batched rather than one call per card. The comparable queries are cached per filter,
     * so a garage of cars of the same model collapses onto a handful of distinct queries.
     */
    List<GarageBenchmarkView> benchmarkGarage(String userId);
}
