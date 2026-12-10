package com.autolendio.autolendio_analytics.application.service.govdata;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Suggests which catalog car model a raw МВР make/model string stands for, e.g.
 * "БМВ" / "БМВ 320 Д Х ДРАЙВ" → bmw / 3 Series, "ТОЙОТА" / "ТОЙОТА Ц ХР" → toyota / C-HR.
 *
 * <p>The registry writes Latin model names in Cyrillic, sometimes by sound ("ПАСАТ", "КАШКАЙ") and
 * sometimes letter by letter for codes ("Ц" for C, "Х" for X, "И" for Y). So every token is read several
 * ways (phonetically, as a code, through a small fix table for names transliteration cannot recover) and the
 * longest run of leading tokens that equals a catalog model wins. Catalog names are compared without spaces,
 * hyphens or dots, and "3 Series" / "C Class" also match as "3" / "C", which is how the registry writes them.
 *
 * <p>A suggestion is only a suggestion: it carries a confidence and the rule that produced it, and an admin
 * confirms or rejects it. Ties between two different models come back at low confidence so they get reviewed.
 */
final class ModelAliasSuggester {

    record CatalogModel(String make, String model) {
    }

    record Suggestion(String make, String model, String method, double confidence) {
    }

    static final double EXACT = 0.95;
    static final double STRIPPED_SUFFIX = 0.9;
    static final double FIXED = 0.9;
    static final double BMW_SERIES = 0.9;
    static final double STRIPPED_MODEL_PREFIX = 0.85;
    static final double AMBIGUOUS = 0.5;

    private static final int MAX_TOKENS = 4;
    private static final Pattern BMW_NUMERIC = Pattern.compile("^m?([1-8])\\d\\d");
    /** "БМВ М 4" when the catalog has no M4 of its own: the M car of that series. */
    private static final Pattern BMW_M_MODEL = Pattern.compile("^m([1-8])$");
    /** Words that turn a catalog model's name into a different car. */
    private static final Set<String> DISTINCT_SUFFIXES = Set.of("ВЕРСО", "ПИКАСО");
    /** Leading words tried away when the full string matches nothing. */
    private static final Set<String> OPTIONAL_PREFIXES = Set.of("Е", "ГРАНД", "МАЙБАХ");

    private record Target(String model, double confidence, String method) {
    }

    /** normalized catalog make → canonical catalog make */
    private final Map<String, String> makes = new HashMap<>();
    /** canonical catalog make → normalized model form → target */
    private final Map<String, Map<String, Target>> forms = new HashMap<>();

    ModelAliasSuggester(Collection<CatalogModel> catalog) {
        for (CatalogModel entry : catalog) {
            makes.putIfAbsent(normalize(entry.make()), entry.make());
            String make = makes.get(normalize(entry.make()));
            Map<String, Target> byForm = forms.computeIfAbsent(make, k -> new HashMap<>());
            addForm(byForm, normalize(entry.model()), new Target(entry.model(), EXACT, "TRANSLITERATION"));

            String lower = entry.model().toLowerCase(Locale.ROOT).trim();
            for (String suffix : List.of(" series", " class")) {
                if (lower.endsWith(suffix)) {
                    addForm(byForm, normalize(lower.substring(0, lower.length() - suffix.length())),
                            new Target(entry.model(), STRIPPED_SUFFIX, "TRANSLITERATION"));
                }
            }
            // The catalog holds the Mazda 3 as "Model 3"; the registry writes "МАЗДА 3". Not for Tesla,
            // where "Model" is part of the name and "3" alone would be wrong.
            if (lower.startsWith("model ") && !normalize(entry.make()).equals("tesla")) {
                addForm(byForm, normalize(lower.substring("model ".length())),
                        new Target(entry.model(), STRIPPED_MODEL_PREFIX, "TRANSLITERATION"));
            }
        }
    }

    private static void addForm(Map<String, Target> byForm, String form, Target target) {
        if (form.isEmpty()) {
            return;
        }
        byForm.merge(form, target, (a, b) -> a.confidence() >= b.confidence() ? a : b);
    }

    Optional<Suggestion> suggest(String makeRaw, String modelRaw) {
        Optional<String> make = catalogMake(makeRaw);
        if (make.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Target> byForm = forms.getOrDefault(make.get(), Map.of());
        List<String> tokens = new ArrayList<>(tokens(stripMake(makeRaw, modelRaw)));
        while (!tokens.isEmpty() && LEADING_NOISE.contains(tokens.get(0))) {
            tokens.remove(0);
        }
        if (tokens.isEmpty()) {
            return Optional.empty();
        }

        Optional<Suggestion> match = match(make.get(), byForm, tokens);
        // "ФОЛКСВАГЕН Е ГОЛФ", "ХЮНДАЙ ГРАНД САНТА ФЕ": a prefix the catalog does not carry. Only dropped when
        // the full string matches nothing, so "АУДИ Е ТРОН" still reads as the E-Tron.
        if (match.isEmpty() && tokens.size() > 1 && OPTIONAL_PREFIXES.contains(tokens.get(0))) {
            match = match(make.get(), byForm, tokens.subList(1, tokens.size()));
        }
        return match;
    }

    private Optional<Suggestion> match(String make, Map<String, Target> byForm, List<String> tokens) {
        for (int k = Math.min(MAX_TOKENS, tokens.size()); k >= 1; k--) {
            Map<String, Target> hits = new HashMap<>();
            List<String> hitTexts = new ArrayList<>();
            boolean fixUsed = false;
            for (Variant combo : combinations(tokens.subList(0, k))) {
                Target target = byForm.get(combo.text());
                if (target != null) {
                    hits.merge(target.model(), target, (a, b) -> a.confidence() >= b.confidence() ? a : b);
                    hitTexts.add(combo.text());
                    fixUsed |= combo.fixed();
                }
            }
            if (!hits.isEmpty()) {
                if (k < tokens.size() && isDifferentModel(tokens.get(k), hitTexts, byForm)) {
                    return Optional.empty();
                }
                return Optional.of(best(make, hits, fixUsed));
            }
        }

        if (normalize(make).equals("bmw")) {
            String code = String.join("", codeReadings(tokens, 2));
            Matcher m = BMW_NUMERIC.matcher(code);
            Matcher mModel = BMW_M_MODEL.matcher(code);
            String series = m.find() ? m.group(1) : mModel.find() ? mModel.group(1) : null;
            Target target = series == null ? null : byForm.get(series + "series");
            if (target != null) {
                return Optional.of(new Suggestion(make, target.model(), "BMW_SERIES", BMW_SERIES));
            }
        }
        return Optional.empty();
    }

    /**
     * A prefix match that is really a different car: "ТОЙОТА КОРОЛА ВЕРСО" is an MPV, not a Corolla, and
     * "ХЮНДАЙ АЙОНИК 9" is a sibling of the Ioniq 5/6 the catalog lists, not the Ioniq itself.
     */
    private static boolean isDifferentModel(String nextToken, List<String> hitTexts, Map<String, Target> byForm) {
        if (DISTINCT_SUFFIXES.contains(nextToken)) {
            return true;
        }
        if (!nextToken.chars().allMatch(Character::isDigit)) {
            return false;
        }
        for (String hit : hitTexts) {
            for (String form : byForm.keySet()) {
                if (form.length() > hit.length() && form.startsWith(hit) && Character.isDigit(form.charAt(hit.length()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Suggestion best(String make, Map<String, Target> hits, boolean fixUsed) {
        List<Target> ranked = new ArrayList<>(hits.values());
        ranked.sort((a, b) -> Double.compare(b.confidence(), a.confidence()));
        Target top = ranked.get(0);
        if (ranked.size() > 1 && ranked.get(1).confidence() == top.confidence()) {
            return new Suggestion(make, top.model(), "AMBIGUOUS", AMBIGUOUS);
        }
        double confidence = fixUsed ? Math.min(top.confidence(), FIXED) : top.confidence();
        return new Suggestion(make, top.model(), fixUsed ? "FIX_TABLE" : top.method(), confidence);
    }

    // ── make ────────────────────────────────────────────────────────────────

    private static final Map<String, String> MAKES = Map.ofEntries(
            Map.entry("ФОЛКСВАГЕН", "volkswagen"), Map.entry("МЕРЦЕДЕС", "mercedes-benz"),
            Map.entry("МЕРЦЕДЕС-БЕНЦ", "mercedes-benz"), Map.entry("МЕРЦЕДЕС БЕНЦ", "mercedes-benz"),
            Map.entry("БМВ", "bmw"), Map.entry("БМВ И", "bmw"), Map.entry("АУДИ", "audi"), Map.entry("ШКОДА", "skoda"),
            Map.entry("ТОЙОТА", "toyota"), Map.entry("ХОНДА", "honda"), Map.entry("КИА", "kia"),
            Map.entry("ХЮНДАЙ", "hyundai"), Map.entry("ХЮНДАИ", "hyundai"), Map.entry("НИСАН", "nissan"),
            Map.entry("ПЕЖО", "peugeot"), Map.entry("ОПЕЛ", "opel"), Map.entry("ФОРД", "ford"),
            Map.entry("РЕНО", "renault"), Map.entry("ДАЧИЯ", "dacia"), Map.entry("ДАЧИА", "dacia"),
            Map.entry("СИТРОЕН", "citroen"), Map.entry("МАЗДА", "mazda"), Map.entry("ВОЛВО", "volvo"),
            Map.entry("СЕАТ", "seat"), Map.entry("ФИАТ", "fiat"), Map.entry("МИЦУБИШИ", "mitsubishi"),
            Map.entry("СУЗУКИ", "suzuki"), Map.entry("ЛЕКСУС", "lexus"), Map.entry("ТЕСЛА", "tesla"),
            Map.entry("ПОРШЕ", "porsche"), Map.entry("ЛАНД РОВЪР", "land rover"), Map.entry("ЛЕНД РОВЕР", "land rover"),
            Map.entry("ЛАНД РОВЕР", "land rover"), Map.entry("ДЖИП", "jeep"), Map.entry("СУБАРУ", "subaru"),
            Map.entry("МИНИ", "mini"), Map.entry("АЛФА РОМЕО", "alfa romeo"), Map.entry("КУПРА", "cupra"),
            Map.entry("ШЕВРОЛЕТ", "chevrolet"), Map.entry("БЕНТЛИ", "bentley"), Map.entry("ЯГУАР", "jaguar"),
            Map.entry("ДЖАГУАР", "jaguar"), Map.entry("ИНФИНИТИ", "infiniti"), Map.entry("ДС", "ds"),
            Map.entry("СМАРТ", "smart"), Map.entry("ДОДЖ", "dodge"), Map.entry("КРАЙСЛЕР", "chrysler"),
            Map.entry("ИСУЗУ", "isuzu"), Map.entry("САНГЙОНГ", "ssangyong"), Map.entry("МАЗЕРАТИ", "maserati"),
            Map.entry("ФЕРАРИ", "ferrari"), Map.entry("ЛАМБОРГИНИ", "lamborghini"), Map.entry("РОЛС РОЙС", "rolls-royce"),
            Map.entry("ЛАДА", "lada"), Map.entry("МГ", "mg"), Map.entry("БИД", "byd"), Map.entry("ПОЛСТАР", "polestar"));

    private static final Map<String, List<String>> MAKE_SYNONYMS = Map.of(
            "volkswagen", List.of("vw"), "vw", List.of("volkswagen"),
            "mercedesbenz", List.of("mercedes"), "mercedes", List.of("mercedesbenz"));

    private Optional<String> catalogMake(String makeRaw) {
        String upper = RegistrationTableParser.cyrillicLookalikes(makeRaw);
        String key = normalize(MAKES.getOrDefault(upper, phonetic(upper)));
        if (makes.containsKey(key)) {
            return Optional.of(makes.get(key));
        }
        for (String synonym : MAKE_SYNONYMS.getOrDefault(key, List.of())) {
            if (makes.containsKey(synonym)) {
                return Optional.of(makes.get(synonym));
            }
        }
        return Optional.empty();
    }

    private static String stripMake(String makeRaw, String modelRaw) {
        String make = RegistrationTableParser.cyrillicLookalikes(makeRaw);
        String model = RegistrationTableParser.cyrillicLookalikes(modelRaw);
        if (model.startsWith(make)) {
            model = model.substring(make.length());
        }
        model = model.replaceFirst("^[\\s-]*(БЕНЦ\\b)?", "");
        return model.trim();
    }

    // ── tokens and readings ─────────────────────────────────────────────────

    /** Splits on separators and on every letter/digit boundary: "Ц220" → Ц, 220; "ИД.4" → ИД, 4. */
    static List<String> tokens(String modelPart) {
        List<String> out = new ArrayList<>();
        for (String chunk : modelPart.split("[\\s\\-/.,()+]+")) {
            Matcher m = Pattern.compile("\\d+|\\D+").matcher(chunk);
            while (m.find()) {
                if (!m.group().isBlank()) {
                    out.add(m.group());
                }
            }
        }
        return out;
    }

    private record Variant(String text, boolean fixed) {
    }

    private static List<Variant> combinations(List<String> tokens) {
        List<Variant> combos = List.of(new Variant("", false));
        for (String token : tokens) {
            List<Variant> next = new ArrayList<>();
            for (Variant prefix : combos) {
                for (Variant reading : readings(token)) {
                    next.add(new Variant(prefix.text() + reading.text(), prefix.fixed() || reading.fixed()));
                }
            }
            combos = next;
        }
        return combos;
    }

    private static List<Variant> readings(String token) {
        Set<Variant> out = new LinkedHashSet<>();
        String phon = phonetic(token);
        out.add(new Variant(phon, false));
        out.add(new Variant(code(token, 'x', 'i'), false));
        out.add(new Variant(code(token, 'h', 'i'), false));
        out.add(new Variant(code(token, 'x', 'y'), false));
        String special = SPECIAL_CODES.get(token);
        if (special != null) {
            out.add(new Variant(special, false));
        }
        for (String prefix : GLUED_EQ_PREFIXES) {
            if (token.length() > prefix.length() && token.startsWith(prefix)) {
                out.add(new Variant("eq" + code(token.substring(prefix.length()), 'x', 'i'), false));
            }
        }
        // "ЕКЦ" = EQC: the Q written as plain К, letter glued on.
        if (token.length() == 3 && token.startsWith("ЕК")) {
            out.add(new Variant("eq" + code(token.substring(2), 'x', 'i'), false));
        }
        String fixed = FIXES.get(phon);
        if (fixed == null) {
            fixed = FIXES.get(code(token, 'x', 'i'));
        }
        if (fixed != null) {
            out.add(new Variant(fixed, true));
        }
        return new ArrayList<>(out);
    }

    private static List<String> codeReadings(List<String> tokens, int max) {
        return tokens.stream().limit(max).map(t -> code(t, 'x', 'i')).toList();
    }

    private static final String CYR = "АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЬЮЯ";
    private static final String[] PHONETIC = {"a", "b", "v", "g", "d", "e", "zh", "z", "i", "y", "k", "l", "m", "n", "o",
            "p", "r", "s", "t", "u", "f", "h", "ts", "ch", "sh", "sht", "a", "y", "yu", "ya"};
    private static final String[] CODE = {"a", "b", "v", "g", "d", "e", "j", "z", "i", "y", "k", "l", "m", "n", "o",
            "p", "r", "s", "t", "u", "f", "x", "c", "ch", "sh", "sht", "a", "", "yu", "ya"};

    /** Streamlined Bulgarian transliteration, lowercase, letters and digits only. */
    static String phonetic(String value) {
        return transliterate(value, PHONETIC);
    }

    /** Letter-for-letter reading of a model code: Ц→c, Х→x (or h), И→i (or y). */
    private static String code(String value, char x, char i) {
        String[] table = CODE.clone();
        table[CYR.indexOf('Х')] = String.valueOf(x);
        table[CYR.indexOf('И')] = String.valueOf(i);
        return transliterate(value, table);
    }

    private static String transliterate(String value, String[] table) {
        StringBuilder out = new StringBuilder();
        for (char c : value.toUpperCase(Locale.ROOT).toCharArray()) {
            int idx = CYR.indexOf(c);
            if (idx >= 0) {
                out.append(table[idx]);
            } else if (Character.isLetterOrDigit(c)) {
                out.append(Character.toLowerCase(c));
            }
        }
        return out.toString();
    }

    static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** Whole-token code readings no letter-by-letter rule produces. */
    private static final Map<String, String> SPECIAL_CODES = Map.of(
            "КЮ", "q", "КУ", "q", "ЕКЮ", "eq", "ЕКУ", "eq",
            // Letters spelled by their English names: "ФОЛКСВАГЕН АЙ ДИ 3" is the ID.3.
            "АЙ", "i", "ДИ", "d");

    /** Mercedes writes its EQ models as one word with the class letter glued on: "ЕКУЕ" = EQE, "ЕКУА" = EQA. */
    private static final List<String> GLUED_EQ_PREFIXES = List.of("ЕКУ", "ЕКЮ");

    /** Leading tokens that are trim, not model, and would otherwise block the match ("МЕРЦЕДЕС АМГ ЕКУЕ 43"). */
    private static final Set<String> LEADING_NOISE = Set.of("АМГ");

    /**
     * Names transliteration cannot recover, keyed by their phonetic (or code) reading. Only spellings seen in
     * the registry belong here; anything else stays UNMATCHED for an admin to map by hand.
     */
    private static final Map<String, String> FIXES = Map.ofEntries(
            Map.entry("pasat", "passat"), Map.entry("oktaviya", "octavia"), Map.entry("oktavia", "octavia"),
            Map.entry("fabiya", "fabia"), Map.entry("rog", "rogue"), Map.entry("palsayd", "palisade"),
            Map.entry("kruzer", "cruiser"), Map.entry("gtc", "gt"),
            Map.entry("kashkay", "qashqai"), Map.entry("dzhuk", "juke"), Map.entry("liyf", "leaf"),
            Map.entry("roug", "rogue"), Map.entry("korsa", "corsa"), Map.entry("krosland", "crossland"),
            Map.entry("moka", "mokka"), Map.entry("sportidzh", "sportage"), Map.entry("tukson", "tucson"),
            Map.entry("ionik", "ioniq"), Map.entry("ayonik", "ioniq"), Map.entry("paliseyd", "palisade"), Map.entry("sivik", "civic"),
            Map.entry("tsivik", "civic"), Map.entry("civik", "civic"), Map.entry("dzhaz", "jazz"),
            Map.entry("akord", "accord"), Map.entry("korola", "corolla"), Map.entry("kamri", "camry"),
            Map.entry("kruyzer", "cruiser"), Map.entry("kruyzar", "cruiser"), Map.entry("kruizer", "cruiser"), Map.entry("ranar", "runner"), Map.entry("kaptyur", "captur"),
            Map.entry("tuingo", "twingo"), Map.entry("forestar", "forester"), Map.entry("autbek", "outback"),
            Map.entry("suift", "swift"), Map.entry("autlendar", "outlander"), Map.entry("kros", "cross"),
            Map.entry("rok", "roc"), Map.entry("alroud", "allroad"), Map.entry("olroud", "allroad"),
            Map.entry("earkros", "aircross"), Map.entry("eyrkros", "aircross"), Map.entry("airkros", "aircross"), Map.entry("kontinental", "continental"),
            Map.entry("flayng", "flying"), Map.entry("spar", "spur"), Map.entry("lend", "land"),
            Map.entry("bentayga", "bentayga"), Map.entry("grandlend", "grandland"));
}
