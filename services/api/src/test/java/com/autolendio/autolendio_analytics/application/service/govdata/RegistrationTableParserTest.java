package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationCell;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Fixtures copy the real header shapes of the 2020, 2022-24 and 2025-26 МВР tables. */
class RegistrationTableParserTest {

    private static List<String> row(String... cells) {
        return Arrays.asList(cells);
    }

    @Test
    void classifiesResourcesByNameAcrossNumberingSchemes() {
        assertEquals(RegistrationMeasure.FIRST_REG, RegistrationTableParser.classify(
                "10. Първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребявани").orElseThrow());
        assertEquals(RegistrationMeasure.FIRST_REG, RegistrationTableParser.classify(
                "Ресурс - 8) Първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребяв").orElseThrow());
        assertEquals(RegistrationMeasure.REGION, RegistrationTableParser.classify(
                "12. Регистрирани ППС по вид, марка, модел и области в страната (данни от талон в позиция D1 и D2)").orElseThrow());
        assertEquals(RegistrationMeasure.POWER, RegistrationTableParser.classify(
                "17) Регистрирани ППС по максимална мощност на двигателя Kw (позиция P.2 в СРМПС)").orElseThrow());
        assertEquals(RegistrationMeasure.FUEL, RegistrationTableParser.classify(
                "20. Регистрирани ППС по области и вид гориво (позиция P.3 в СРМПС)").orElseThrow());
        assertEquals(RegistrationMeasure.AGE, RegistrationTableParser.classify(
                "7. Първоначално регистрирани ППС в страната по категория и възраст").orElseThrow());
        assertEquals(RegistrationMeasure.AGE, RegistrationTableParser.classify(
                "първоначално регистрирани ППС в страната по категория и възраст в периода от 01.01.2020 до 30.09.2020").orElseThrow());
        // By-make (not by-model) and stock tables are not ingested.
        assertTrue(RegistrationTableParser.classify(
                "11. Първоначално регистрирани ППС в страната по марка и категория разделени на нови и употребявани").isEmpty());
        assertTrue(RegistrationTableParser.classify("2. Водените на отчет ППС по вид и гориво към дата").isEmpty());
        assertTrue(RegistrationTableParser.classify(
                "21. Регистрирани ППС по области и вид и максимална мощност (позиция P.4 в СРМПС)").isEmpty());
    }

    @Test
    void firstRegistrationsKeepOnlyPassengerCarsAndSkipTheTotalRow() {
        List<List<String>> rows = List.of(
                row("МАРКА", "МОДЕЛ", "L1-нови", "L1-употр.", "M1-нови", "M1-употр.", "M1-други", "N1-нови"),
                row("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "0", "0", "441", "6794", "2795", "3"),
                row("БМВ", "БМВ 320 Д", "0", "0", "0", "898", "0", "0"),
                row("ОБЩО", "ВСИЧКИ", "5", "1", "441", "7692", "2795", "3"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.FIRST_REG, rows);

        assertEquals(4, table.counts().size());
        assertEquals(6794, table.counts().get(cell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "")));
        assertEquals(2795, table.counts().get(cell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.OTHER, "")));
        assertEquals(10928, table.publishedTotal());
        assertEquals(10928, table.parsedTotal());
        assertTrue(table.warnings().isEmpty());
    }

    @Test
    void readsThe2020SpellingOfHeaders() {
        List<List<String>> rows = List.of(
                row("Марка", "модел", "L1-нови", "L1-употребявани", "M1-нови", "M1-употребявани", "M1-други"),
                row("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "0", "0", "12", "900", "4"),
                row("Общо", "", "0", "0", "12", "900", "4"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.FIRST_REG, rows);

        assertEquals(900, table.counts().get(cell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "")));
        assertEquals(916, table.publishedTotal());
    }

    @Test
    void foldsAHeaderSplitOverTwoRows() {
        // June 2021: categories on the first row, new/used/other on the second.
        List<List<String>> rows = List.of(
                row("Марка", "модел", "L1", "L1", "L1", "M1", "M1", "M1"),
                row("", "", "нови", "употребявани", "други", "нови", "употребявани", "други"),
                row("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "0", "0", "0", "30", "1100", "400"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.FIRST_REG, rows);

        assertTrue(table.usable());
        assertEquals(1100, table.counts().get(cell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "")));
        assertEquals(3, table.counts().size());
    }

    @Test
    void acceptsTheShortVehicleTypeHeader() {
        List<List<String>> rows = List.of(
                row("ВИД", "МАРКА", "МОДЕЛ", "ВАРНА-нови", "ВАРНА-употр."),
                row("ЛЕК АВТОМОБИЛ", "ТОЙОТА", "ТОЙОТА РАВ 4", "3", "40"));

        assertEquals(43, RegistrationTableParser.parse(RegistrationMeasure.REGION, rows).parsedTotal());
    }

    @Test
    void warnsWhenRowsDoNotAddUpToThePublishedTotal() {
        List<List<String>> rows = List.of(
                row("МАРКА", "МОДЕЛ", "M1-нови", "M1-употр.", "M1-други"),
                row("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "10", "100", "0"),
                row("ОБЩО", "ВСИЧКИ", "10", "5000", "0"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.FIRST_REG, rows);

        assertEquals(1, table.warnings().size());
        assertTrue(table.warnings().get(0).contains("5010"));
    }

    @Test
    void regionTableFiltersPassengerCarsAndDropsTheTotalColumns() {
        List<List<String>> rows = List.of(
                row("ВИД МПС", "МАРКА", "МОДЕЛ", "БЛАГОЕВГРАД-нови", "БЛАГОЕВГРАД-употр.", "СОФИЯ-ГРАД-нови", "СОФИЯ-ГРАД-употр.", "общо-нови", "общо-употр."),
                row("АВТОБУС", "ФОЛКСВАГЕН", "ФОЛКСВАГЕН КРАФТЕР", "0", "1", "0", "3", "0", "4"),
                row("ЛЕК АВТОМОБИЛ", "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "2", "40", "9", "300", "11", "340"),
                row("ОБЩО", null, null, "569", "7268", "1", "1", "1", "1"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.REGION, rows);

        assertEquals(4, table.counts().size());
        assertEquals(300, table.counts().get(cell(RegistrationMeasure.REGION, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "СОФИЯ-ГРАД")));
        assertEquals(-1, table.publishedTotal());
    }

    @Test
    void fuelTableSumsAModelAcrossRegions() {
        List<List<String>> rows = List.of(
                row("РЕГИОН", "МАРКА", "МОДЕЛ", "БЕНЗИН-нови", "БЕНЗИН-употр.", "ДИЗЕЛ-нови", "ДИЗЕЛ-употр.", "общо-нови", "общо-употр."),
                row("БЛАГОЕВГРАД", "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "1", "10", "0", "30", "1", "40"),
                row("ВАРНА", "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "0", "5", "2", "20", "2", "25"),
                row("ОБЩО", null, null, "10367", "43173", "0", "0", "0", "0"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.FUEL, rows);

        assertEquals(50, table.counts().get(cell(RegistrationMeasure.FUEL, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "ДИЗЕЛ")));
        assertEquals(15, table.counts().get(cell(RegistrationMeasure.FUEL, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "БЕНЗИН")));
    }

    @Test
    void ageTableKeepsM1WrittenWithACyrillicM() {
        List<List<String>> rows = List.of(
                row("ГОДИНА", "ВЪЗРАСТ", "КАТЕГОРИЯ", "БРОЙ"),
                row("2026", "до 6 мес.", "M1", "40554"),
                row("2026", "над 10 год.", "М1", "111342"),
                row("2026", "до 6 мес.", "L1e", "19"),
                row("ОБЩО", "ВСИЧКИ ВЪЗРАСТИ", "ВСИЧКИ КАТЕГОРИИ", "177167"));

        RegistrationTableParser.ParsedTable table = RegistrationTableParser.parse(RegistrationMeasure.AGE, rows);

        assertEquals(2, table.counts().size());
        assertEquals(111342, table.counts().get(cell(RegistrationMeasure.AGE, "", "", VehicleCondition.ALL, "над 10 год.")));
    }

    @Test
    void recognisesTheLatinLookalikeTotalRow() {
        assertEquals("ВСИЧКО", RegistrationTableParser.cyrillicLookalikes("BCИЧKO"));
    }

    private static RegistrationCell cell(RegistrationMeasure m, String make, String model, VehicleCondition c, String dim) {
        return new RegistrationCell(m, make, model, c, dim);
    }
}
