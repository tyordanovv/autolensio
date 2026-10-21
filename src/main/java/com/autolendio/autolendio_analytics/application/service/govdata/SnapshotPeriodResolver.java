package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotPeriod;
import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works out which registration period an МВР snapshot covers.
 *
 * <p>The period is stated in the text, in more than one place and not always the same way, so the most
 * specific source wins: the first-registration table's own name, then the dataset description, then the
 * "към дата 01.MM.YYYY" in the dataset name, which means "1 January up to the day before". The older
 * "Регистрирани ППС - месец …" names say the publication month, not the period, so they are never parsed.
 */
final class SnapshotPeriodResolver {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Pattern RANGE = Pattern.compile("от\\s*(\\d{2}\\.\\d{2}\\.\\d{4})\\s*(?:г\\.?)?\\s*до\\s*(\\d{2}\\.\\d{2}\\.\\d{4})");
    private static final Pattern AS_OF = Pattern.compile("към дата\\s*(\\d{2}\\.\\d{2}\\.\\d{4})");

    private SnapshotPeriodResolver() {
    }

    static Optional<SnapshotPeriod> resolve(SourceDataset dataset) {
        List<String> texts = new ArrayList<>();
        dataset.resources().stream()
                .filter(r -> RegistrationTableParser.classify(r.name()).filter(m -> m == RegistrationMeasure.FIRST_REG).isPresent())
                .forEach(r -> texts.add(r.name()));
        texts.add(nullToEmpty(dataset.description()));

        for (String text : texts) {
            Matcher m = RANGE.matcher(text);
            if (m.find()) {
                Optional<SnapshotPeriod> period = period(m.group(1), m.group(2));
                if (period.isPresent()) {
                    return period;
                }
            }
        }

        Matcher asOf = AS_OF.matcher(nullToEmpty(dataset.name()));
        if (asOf.find()) {
            try {
                LocalDate to = LocalDate.parse(asOf.group(1), DATE).minusDays(1);
                return Optional.of(new SnapshotPeriod(to.withDayOfYear(1), to));
            } catch (DateTimeParseException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static Optional<SnapshotPeriod> period(String from, String to) {
        try {
            LocalDate start = LocalDate.parse(from, DATE);
            LocalDate end = LocalDate.parse(to, DATE);
            return end.isBefore(start) ? Optional.empty() : Optional.of(new SnapshotPeriod(start, end));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
