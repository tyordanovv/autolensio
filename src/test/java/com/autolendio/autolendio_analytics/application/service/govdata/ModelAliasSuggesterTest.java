package com.autolendio.autolendio_analytics.application.service.govdata;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Raw strings are real МВР spellings (September 2026 snapshot); the catalog mirrors production's
 * car_generations casing, which is mixed on purpose ("vw", "mercedes-benz", "Cr-v", "Model 3" for the Mazda).
 */
class ModelAliasSuggesterTest {

    private static final ModelAliasSuggester SUGGESTER = new ModelAliasSuggester(List.of(
            m("bmw", "3 Series"), m("bmw", "5 Series"), m("bmw", "X5"), m("bmw", "X3"), m("bmw", "M3"), m("bmw", "i3"),
            m("mercedes-benz", "C Class"), m("mercedes-benz", "GLC Class"), m("mercedes-benz", "ML Class"),
            m("mercedes-benz", "CLS Class"), m("mercedes-benz", "E Class"), m("mercedes-benz", "EQC"),
            m("mercedes-benz", "EQE"), m("mercedes-benz", "EQA"), m("mercedes-benz", "EQS"),
            m("vw", "Golf"), m("vw", "Passat"), m("vw", "T-Roc"), m("vw", "T-Cross"), m("vw", "ID.4"), m("vw", "ID.3"),
            m("toyota", "Rav4"), m("toyota", "C-HR"), m("toyota", "Corolla"), m("toyota", "Corolla Cross"),
            m("toyota", "Land cruiser"), m("Honda", "Cr-v"), m("Honda", "Civic"), m("Honda", "Jazz"),
            m("Tesla", "Model 3"), m("Tesla", "Model Y"), m("Tesla", "Model S"), m("Tesla", "Model X"),
            m("Mazda", "CX-5"), m("Mazda", "CX-30"), m("Mazda", "Model 3"),
            m("audi", "A4"), m("audi", "A4 Allroad"), m("audi", "Q5"), m("audi", "E-Tron"),
            m("lexus", "RX Series"), m("lexus", "IS Series"), m("Hyundai", "Ioniq 5"), m("Hyundai", "Ioniq"),
            m("Hyundai", "Tucson"), m("Hyundai", "Santa fe"), m("Kia", "Sportage"), m("Kia", "EV6"),
            m("Peugeot", "308"), m("Peugeot", "3008"), m("Opel", "Mokka"), m("Opel", "Mokka X"), m("Opel", "Corsa"),
            m("subaru", "XV"), m("subaru", "Forester"), m("Mitsubishi", "ASX"), m("Mitsubishi", "Outlander"),
            m("Citroen", "C3 Aircross"), m("nissan", "Qashqai"), m("nissan", "Leaf"),
            m("nissan", "Rogue"), m("Hyundai", "Palisade"), m("Hyundai", "Ioniq 6"), m("bmw", "4 Series"),
            m("skoda", "Octavia"), m("bentley", "Continental"), m("bentley", "Continental GT"),
            m("mercedes-benz", "EQC")));

    private static ModelAliasSuggester.CatalogModel m(String make, String model) {
        return new ModelAliasSuggester.CatalogModel(make, model);
    }

    @ParameterizedTest(name = "{0} / {1} -> {2} {3}")
    @CsvSource({
            "БМВ, БМВ 320 Д Х ДРАЙВ, bmw, 3 Series",
            "БМВ, БМВ М340И ХДРАЙВ, bmw, 3 Series",
            "БМВ, БМВ 520 Д, bmw, 5 Series",
            "БМВ, БМВ Х 5 Х ДРАЙВ 30Д, bmw, X5",
            "БМВ, БМВ Х5 ХДРАЙВ40И, bmw, X5",
            "БМВ, БМВ М 3, bmw, M3",
            "БМВ, БМВ И 3, bmw, i3",
            "МЕРЦЕДЕС, МЕРЦЕДЕС Ц 220 БЛУЕТЕК, mercedes-benz, C Class",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ГЛЦ 220 Д 4МАТИК, mercedes-benz, GLC Class",
            "МЕРЦЕДЕС, МЕРЦЕДЕС МЛ 350 БЛУТЕК 4 МАТИК, mercedes-benz, ML Class",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЦЛС 350 ЦДИ, mercedes-benz, CLS Class",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЕКЮ Ц 400, mercedes-benz, EQC",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЕКУЕ 300, mercedes-benz, EQE",
            "МЕРЦЕДЕС, МЕРЦЕДЕС АМГ ЕКУЕ 43 4МАТИК, mercedes-benz, EQE",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЕКУА 250 ПЛЮС, mercedes-benz, EQA",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЕКУС 580 4МАТИК, mercedes-benz, EQS",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН АЙ ДИ 4 ПРО, vw, ID.4",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН АЙ ДИ.3 ПРО, vw, ID.3",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН АЙ. ДИ 3 НЕО, vw, ID.3",
            "ХЮНДАЙ, ХЮНДАЙ АЙОНИК 5, Hyundai, Ioniq 5",
            "ХЮНДАЙ, ХЮНДАЙ АЙОНИК5 Н, Hyundai, Ioniq 5",
            "ХЮНДАЙ, ХЮНДАЙ АЙОНИК, Hyundai, Ioniq",
            "ТОЙОТА, ТОЙОТА ЛАНД КРУИЗЕР 120, toyota, Land cruiser",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН ГОЛФ 1.9 ТДИ, vw, Golf",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН ПАСАТ, vw, Passat",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН Т РОК, vw, T-Roc",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН Т КРОС, vw, T-Cross",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН ИД 4 ПРО 150 КВ, vw, ID.4",
            "ТОЙОТА, ТОЙОТА РАВ 4 2.2 Д 4 Д, toyota, Rav4",
            "ТОЙОТА, ТОЙОТА Ц ХР, toyota, C-HR",
            "ТОЙОТА, ТОЙОТА КОРОЛА, toyota, Corolla",
            "ТОЙОТА, ТОЙОТА КОРОЛА КРОС, toyota, Corolla Cross",
            "ТОЙОТА, ТОЙОТА ЛАНД КРУЙЗЪР, toyota, Land cruiser",
            "ХОНДА, ХОНДА ЦР В, Honda, Cr-v",
            "ХОНДА, ХОНДА ЦРВ, Honda, Cr-v",
            "ХОНДА, ХОНДА СИВИК 5 ДР, Honda, Civic",
            "ХОНДА, ХОНДА ДЖАЗ, Honda, Jazz",
            "ТЕСЛА, ТЕСЛА МОДЕЛ И, Tesla, Model Y",
            "ТЕСЛА, ТЕСЛА МОДЕЛ 3, Tesla, Model 3",
            "ТЕСЛА, ТЕСЛА МОДЕЛ Х АВД, Tesla, Model X",
            "МАЗДА, МАЗДА ЦХ 5, Mazda, CX-5",
            "МАЗДА, МАЗДА ЦХ 30, Mazda, CX-30",
            "МАЗДА, МАЗДА 3, Mazda, Model 3",
            "АУДИ, АУДИ А 4 АЛРОУД, audi, A4 Allroad",
            "АУДИ, АУДИ А4 АВАНТ, audi, A4",
            "АУДИ, АУДИ КУ5, audi, Q5",
            "АУДИ, АУДИ Е ТРОН 55, audi, E-Tron",
            "ЛЕКСУС, ЛЕКСУС РХ450Х ПЛЮС, lexus, RX Series",
            "ЛЕКСУС, ЛЕКСУС ИС 220 Д, lexus, IS Series",
            "ХЮНДАЙ, ХЮНДАЙ ИОНИК 5, Hyundai, Ioniq 5",
            "ХЮНДАЙ, ХЮНДАЙ ТУКСОН, Hyundai, Tucson",
            "ХЮНДАЙ, ХЮНДАЙ САНТА ФЕ, Hyundai, Santa fe",
            "КИА, КИА СПОРТИДЖ, Kia, Sportage",
            "КИА, КИА ЕВ6 ГТ, Kia, EV6",
            "ПЕЖО, ПЕЖО 3008, Peugeot, 3008",
            "ПЕЖО, ПЕЖО 308 СВ, Peugeot, 308",
            "ОПЕЛ, ОПЕЛ МОКА, Opel, Mokka",
            "ОПЕЛ, ОПЕЛ МОКА Х, Opel, Mokka X",
            "ОПЕЛ, ОПЕЛ КОРСА Е, Opel, Corsa",
            "СУБАРУ, СУБАРУ ХВ, subaru, XV",
            "СУБАРУ, СУБАРУ ФОРЕСТЕР 2.0 Х, subaru, Forester",
            "МИЦУБИШИ, МИЦУБИШИ АСХ, Mitsubishi, ASX",
            "МИЦУБИШИ, МИЦУБИШИ АУТЛЕНДЪР, Mitsubishi, Outlander",
            "СИТРОЕН, СИТРОЕН Ц3 АИРКРОС, Citroen, C3 Aircross",
            "НИСАН, НИСАН КАШКАЙ ПЛЮС 2, nissan, Qashqai",
            "НИСАН, НИСАН ЛИЙФ, nissan, Leaf",
            // Misses found by comparing registry volume with listings (analysis D, 2026-10-20):
            "НИСАН, НИСАН РОГ СПОРТ, nissan, Rogue",
            "ХЮНДАЙ, ХЮНДАЙ ПАЛСАЙД, Hyundai, Palisade",
            "МЕРЦЕДЕС, МЕРЦЕДЕС ЕКЦ 400 4МАТИК, mercedes-benz, EQC",
            "МЕРЦЕДЕС, МЕРЦЕДЕС МАЙБАХ ЕКУС 680, mercedes-benz, EQS",
            "БМВ И, БМВ И И3, bmw, i3",
            "БМВ И, БМВ И И3С, bmw, i3",
            "БМВ, БМВ М4 КОМПЕТИШЪН М ХДРАЙВ, bmw, 4 Series",
            "ШКОДА, ШКОДА ОКТАВИА СКАУТ, skoda, Octavia",
            "ТОЙОТА, ТОЙОТА ЛАНД КРУЗЕР 150 СЕРИЯ, toyota, Land cruiser",
            "ХЮНДАЙ, ХЮНДАЙ ГРАНД САНТА ФЕ, Hyundai, Santa fe",
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН Е ГОЛФ, vw, Golf",
            "БЕНТЛИ, БЕНТЛИ КОНТИНЕНТАЛ ГТЦ, bentley, Continental GT",
            "АУДИ, АУДИ Е ТРОН 55, audi, E-Tron",
    })
    void mapsRealRegistrySpellings(String makeRaw, String modelRaw, String make, String model) {
        ModelAliasSuggester.Suggestion suggestion = SUGGESTER.suggest(makeRaw, modelRaw).orElseThrow(
                () -> new AssertionError("no suggestion for " + modelRaw));

        assertEquals(make, suggestion.make());
        assertEquals(model, suggestion.model());
        assertTrue(suggestion.confidence() >= 0.85, "auto-accepted: " + suggestion);
    }

    @ParameterizedTest(name = "{0} / {1} stays unmatched")
    @CsvSource({
            "ФОЛКСВАГЕН, ФОЛКСВАГЕН ТУРАН",      // not a tracked model
            "МАЗДА, МАЗДА 323",                  // must not read as the Mazda 3
            "МАЗДА, МАЗДА 6",
            "ХЮНДАЙ, ХЮНДАЙ И 30",
            "БМВ, БМВ 116 И",                    // 1 Series is not in this catalog
            "ЗАЗ, ЗАЗ ТАВРИЯ",                    // make not in the catalog at all
            "ТОЙОТА, ТОЙОТА КОРОЛА ВЕРСО",        // an MPV, not a Corolla
            "ТОЙОТА, ТОЙОТА КОРОЛА ВЕРСО 2.2 Д 4 Д",
            "ХЮНДАЙ, ХЮНДАЙ АЙОНИК 9",           // sibling of the Ioniq 5/6, not the Ioniq
    })
    void leavesUntrackedModelsUnmatched(String makeRaw, String modelRaw) {
        Optional<ModelAliasSuggester.Suggestion> suggestion = SUGGESTER.suggest(makeRaw, modelRaw);

        assertTrue(suggestion.isEmpty(), () -> "unexpected " + suggestion.get());
    }

    @Test
    void scoresExactMatchesAboveRuleBasedOnes() {
        assertEquals(ModelAliasSuggester.EXACT, SUGGESTER.suggest("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ").orElseThrow().confidence());
        assertEquals("FIX_TABLE", SUGGESTER.suggest("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ПАСАТ").orElseThrow().method());
        assertEquals("BMW_SERIES", SUGGESTER.suggest("БМВ", "БМВ 320 Д").orElseThrow().method());
    }
}
