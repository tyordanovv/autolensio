-- Catalog clean-up found while reviewing the admin panel's Car Generations tab.
--
-- Three classes of problem, all fixed "everywhere" — the catalog row and every table that
-- stores the name as a string (offers, saved configurations, usage audit rows, dealer cars,
-- consumer leads, scrape endpoints) — so historical analytics stay attached to the model:
--
--   1. Model names that are typos or odd casing (Gulia, "Citroen C4 Cactus", Volvo CX60…).
--      The scraper copies the endpoint's model onto every offer it writes, so the endpoint
--      and the existing offers have to move together or the model's history splits in two.
--   2. Generation names that are wrong or break the generation detail URL (a '/' or '#' in a
--      path segment — same class of bug as V17/V18).
--   3. Generations with overlapping or placeholder year ranges. The scraper assigns the first
--      generation by start_year whose range contains the car's year, so an overlap silently
--      decides which generation a car lands in. Hyundai Santa Fe / Palisade had a second set of
--      chassis-code rows all entered as "2023–present" next to "Generation N" rows; those are
--      merged into one set (the chassis codes, matching how every other Hyundai is named).
--
-- Every step is guarded so it is a no-op when the data is not in the expected state (already
-- fixed by hand, or never present), rather than failing the deploy on a unique violation.

-- ---------------------------------------------------------------------------------------------
-- Helpers (session-local, gone when the migration's connection closes)
-- ---------------------------------------------------------------------------------------------

-- Point every string reference to a generation at a new name.
CREATE FUNCTION pg_temp.retarget_generation_refs(p_make text, p_model text, p_old text, p_new text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    UPDATE car_offers SET computed_generation = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND computed_generation = p_old;
    UPDATE analytics_configurations SET generation = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation = p_old;
    UPDATE user_analytics_usage SET generation = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation = p_old;
    UPDATE dealer_cars SET generation = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation = p_old;
    UPDATE consumer_leads SET generation = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation = p_old;
END $$;

-- Rename a generation. Skipped (never merged) when the old name is gone or the new name is
-- already taken: a rename that finds its target occupied means the data isn't in the state this
-- migration was written against, and folding rows together there would destroy one of them.
CREATE FUNCTION pg_temp.rename_generation(p_make text, p_model text, p_old text, p_new text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM car_generations
                    WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model)
                      AND generation_name = p_old)
       OR EXISTS (SELECT 1 FROM car_generations
                   WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model)
                     AND generation_name = p_new) THEN
        RAISE NOTICE 'V39: skipping rename %/% "%" -> "%"', p_make, p_model, p_old, p_new;
        RETURN;
    END IF;

    UPDATE car_generations SET generation_name = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation_name = p_old;
    PERFORM pg_temp.retarget_generation_refs(p_make, p_model, p_old, p_new);
END $$;

-- Fold one generation into another: keep the target row, inherit the source's photo when the
-- target has none, move every reference across, then drop the source row.
CREATE FUNCTION pg_temp.merge_generation(p_make text, p_model text, p_from text, p_into text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM car_generations
                    WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model)
                      AND generation_name = p_from)
       OR NOT EXISTS (SELECT 1 FROM car_generations
                       WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model)
                         AND generation_name = p_into) THEN
        RETURN;
    END IF;

    UPDATE car_generations tgt
       SET image_url = src.image_url
      FROM car_generations src
     WHERE LOWER(tgt.make) = LOWER(p_make) AND LOWER(tgt.model) = LOWER(p_model)
       AND tgt.generation_name = p_into
       AND LOWER(src.make) = LOWER(p_make) AND LOWER(src.model) = LOWER(p_model)
       AND src.generation_name = p_from
       AND tgt.image_url IS NULL AND src.image_url IS NOT NULL;

    PERFORM pg_temp.retarget_generation_refs(p_make, p_model, p_from, p_into);

    DELETE FROM car_generations
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation_name = p_from;
END $$;

CREATE FUNCTION pg_temp.set_generation_years(p_make text, p_model text, p_name text,
                                             p_start int, p_end int)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    UPDATE car_generations SET start_year = p_start, end_year = p_end
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_model) AND generation_name = p_name;
END $$;

-- Rename a model everywhere it is stored. Matching is case-insensitive so casing-only fixes
-- ("Land cruiser" -> "Land Cruiser") also catch rows that drifted in casing.
CREATE FUNCTION pg_temp.rename_model(p_make text, p_old text, p_new text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    -- Generations whose name would collide under the new model are left alone; there are none
    -- today, but a collision must not abort the deploy.
    UPDATE car_generations cg SET model = p_new
     WHERE LOWER(cg.make) = LOWER(p_make) AND LOWER(cg.model) = LOWER(p_old)
       AND NOT EXISTS (SELECT 1 FROM car_generations x
                        WHERE LOWER(x.make) = LOWER(p_make) AND x.model = p_new
                          AND x.generation_name = cg.generation_name AND x.id <> cg.id);
    UPDATE scrape_endpoints SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
    UPDATE car_offers SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
    UPDATE analytics_configurations SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
    UPDATE user_analytics_usage SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
    UPDATE dealer_cars SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
    UPDATE consumer_leads SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);
END $$;

-- Re-run the scraper's generation assignment (database.py compute_generation: every catalog
-- row, active or not, earliest start_year first, NULL end_year = open-ended) for one model.
CREATE FUNCTION pg_temp.recompute_generations(p_make text, p_model text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    UPDATE car_offers co
       SET computed_generation = m.generation_name
      FROM (
            SELECT DISTINCT ON (o.id) o.id, cg.generation_name
              FROM car_offers o
              JOIN car_generations cg
                ON LOWER(cg.make) = LOWER(o.make) AND LOWER(cg.model) = LOWER(o.model)
               AND o.computed_year BETWEEN cg.start_year AND COALESCE(cg.end_year, 2100)
             WHERE LOWER(o.make) = LOWER(p_make) AND LOWER(o.model) = LOWER(p_model)
               AND o.computed_year IS NOT NULL
             ORDER BY o.id, cg.start_year, cg.generation_name
           ) m
     WHERE co.id = m.id
       AND co.computed_generation IS DISTINCT FROM m.generation_name;
END $$;

-- ---------------------------------------------------------------------------------------------
-- 1. Model names
-- ---------------------------------------------------------------------------------------------
SELECT pg_temp.rename_model('Alfa Romeo', 'Gulia', 'Giulia');
SELECT pg_temp.rename_model('Citroen', 'Citroen C4 Cactus', 'C4 Cactus');
SELECT pg_temp.rename_model('Volvo', 'CX60', 'XC60');
SELECT pg_temp.rename_model('Volvo', 'CX70', 'XC70');
SELECT pg_temp.rename_model('Volvo', 'CX90', 'XC90');
SELECT pg_temp.rename_model('Toyota', 'Land cruiser', 'Land Cruiser');
SELECT pg_temp.rename_model('Toyota', 'Rav4', 'RAV4');
SELECT pg_temp.rename_model('Toyota', '4runner', '4Runner');
SELECT pg_temp.rename_model('Hyundai', 'Santa fe', 'Santa Fe');
SELECT pg_temp.rename_model('Honda', 'Cr-v', 'CR-V');

-- ---------------------------------------------------------------------------------------------
-- 2. Generation names
-- ---------------------------------------------------------------------------------------------

-- Slashes and '#' break the generation detail URL (see V17/V18).
SELECT pg_temp.rename_generation('Mazda', 'Model 6', 'GJ/GL', 'GJ-GL');
SELECT pg_temp.rename_generation('Mazda', 'Model 6', 'GJ/GL Facelift 1', 'GJ-GL Facelift 1');
SELECT pg_temp.rename_generation('Mazda', 'Model 6', 'GJ/GL Facelift 2', 'GJ-GL Facelift 2');
SELECT pg_temp.rename_generation('VW', 'Jetta', 'Typ 162/BU', 'Typ 162-BU');
-- Fiat 500X is type 334; the free-text names also carried a '#'.
SELECT pg_temp.rename_generation('Fiat', '500X', 'first production', '334');
SELECT pg_temp.rename_generation('Fiat', '500X', 'facelift #1', '334 Facelift 1');
SELECT pg_temp.rename_generation('Fiat', '500X', 'facelift #2', '334 Facelift 2');
SELECT pg_temp.rename_generation('Fiat', '500', '312 facelift', '312 Facelift');

-- Wrong chassis codes.
SELECT pg_temp.rename_generation('Mercedes-Benz', 'EQE', 'V297', 'V295');        -- V297 is the EQS
SELECT pg_temp.rename_generation('Mercedes-Benz', 'ML Class', 'W165', 'W166');   -- ML 2011–2015 is W166
SELECT pg_temp.rename_generation('Hyundai', 'Elantra', 'HD, MD', 'MD');          -- 2010–2015 is MD only
SELECT pg_temp.rename_generation('Kia', 'EV6', 'CV9', 'CV');
SELECT pg_temp.rename_generation('Kia', 'EV9', 'CV9', 'MV');
SELECT pg_temp.rename_generation('Kia', 'EV3', 'CV3', 'SV1');
SELECT pg_temp.rename_generation('Skoda', 'Fabia', 'MB', 'PJ');                  -- Fabia IV is PJ
SELECT pg_temp.rename_generation('Audi', 'E-Tron', 'Second Generation', 'GE');   -- the only e-tron SUV generation
-- The next two are chains (each frees the name the following step takes), so they only run from
-- the exact starting state; anything else is left for a human.
-- Fiesta from 2008 is the Mk7, from 2017 the Mk8 (Mk6 ended in 2008). Rename the newer one first.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM car_generations WHERE make = 'Ford' AND model = 'Fiesta' AND generation_name = 'Mk6')
       AND NOT EXISTS (SELECT 1 FROM car_generations WHERE make = 'Ford' AND model = 'Fiesta' AND generation_name = 'Mk8') THEN
        PERFORM pg_temp.rename_generation('Ford', 'Fiesta', 'Mk7', 'Mk8');
        PERFORM pg_temp.rename_generation('Ford', 'Fiesta', 'Mk6', 'Mk7');
    END IF;
END $$;
-- Lexus GS: 1997–2004 is S160 and 2005–2011 is S190 (the old rows were shifted one code along).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM car_generations WHERE make = 'Lexus' AND model = 'GS Series' AND generation_name = 'S191')
       AND NOT EXISTS (SELECT 1 FROM car_generations WHERE make = 'Lexus' AND model = 'GS Series' AND generation_name = 'S160') THEN
        PERFORM pg_temp.rename_generation('Lexus', 'GS Series', 'S190', 'S160');
        PERFORM pg_temp.rename_generation('Lexus', 'GS Series', 'S191', 'S190');
    END IF;
END $$;

-- ---------------------------------------------------------------------------------------------
-- 3. Year ranges and duplicate generations
-- ---------------------------------------------------------------------------------------------

-- Hyundai Santa Fe: SM/CM/DM/TM/MX5 were all entered as 2023–present alongside
-- "Generation 1..5". Give the chassis codes the real ranges and fold the numbered rows into them.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM car_generations
                WHERE make = 'Hyundai' AND model = 'Santa Fe' AND generation_name = 'SM') THEN
        PERFORM pg_temp.set_generation_years('Hyundai', 'Santa Fe', 'SM', 2000, 2005);
        PERFORM pg_temp.set_generation_years('Hyundai', 'Santa Fe', 'CM', 2006, 2011);
        PERFORM pg_temp.set_generation_years('Hyundai', 'Santa Fe', 'DM', 2012, 2017);
        PERFORM pg_temp.set_generation_years('Hyundai', 'Santa Fe', 'TM', 2018, 2022);
        PERFORM pg_temp.set_generation_years('Hyundai', 'Santa Fe', 'MX5', 2023, NULL);
        PERFORM pg_temp.merge_generation('Hyundai', 'Santa Fe', 'Generation 1', 'SM');
        PERFORM pg_temp.merge_generation('Hyundai', 'Santa Fe', 'Generation 2', 'CM');
        PERFORM pg_temp.merge_generation('Hyundai', 'Santa Fe', 'Generation 3', 'DM');
        PERFORM pg_temp.merge_generation('Hyundai', 'Santa Fe', 'Generation 4', 'TM');
        PERFORM pg_temp.merge_generation('Hyundai', 'Santa Fe', 'Generation 5', 'MX5');
    END IF;
END $$;

-- Hyundai Palisade: LX2 is the first generation (2018–2024), LX3 the second (2025–).
-- "Generation 1" duplicated LX2 with an open end.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM car_generations
                WHERE make = 'Hyundai' AND model = 'Palisade' AND generation_name = 'LX2') THEN
        PERFORM pg_temp.set_generation_years('Hyundai', 'Palisade', 'LX2', 2018, 2024);
        PERFORM pg_temp.set_generation_years('Hyundai', 'Palisade', 'LX3', 2025, NULL);
        PERFORM pg_temp.merge_generation('Hyundai', 'Palisade', 'Generation 1', 'LX2');
    END IF;
END $$;

-- Overlapping boundaries.
SELECT pg_temp.set_generation_years('VW', 'Touran', '1T', 2003, 2006);
SELECT pg_temp.set_generation_years('VW', 'Touran', '1T - Facelift 1', 2007, 2009);
SELECT pg_temp.set_generation_years('Lexus', 'GS Series', 'S190', 2005, 2011);
SELECT pg_temp.set_generation_years('BMW', 'X3', 'G01', 2018, 2023);
SELECT pg_temp.set_generation_years('Honda', 'Accord', '11th Gen', 2023, NULL);

-- ---------------------------------------------------------------------------------------------
-- 4. Re-assign offers for every model whose ranges changed
-- ---------------------------------------------------------------------------------------------
SELECT pg_temp.recompute_generations('Hyundai', 'Santa Fe');
SELECT pg_temp.recompute_generations('Hyundai', 'Palisade');
SELECT pg_temp.recompute_generations('VW', 'Touran');
SELECT pg_temp.recompute_generations('Lexus', 'GS Series');
SELECT pg_temp.recompute_generations('BMW', 'X3');
SELECT pg_temp.recompute_generations('Honda', 'Accord');
