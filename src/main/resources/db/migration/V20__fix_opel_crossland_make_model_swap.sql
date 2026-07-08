-- endpoints.txt had a copy-paste bug for the Opel Crossland X endpoint (make/model
-- fields were never updated after copying the line above it for Grandland), so every
-- offer scraped from that URL was tagged make='Crossland', model='Grandland' instead
-- of make='Opel', model='Crossland'. 'Crossland' never existed as a make in
-- car_generations, so these rows could never resolve a generation.
UPDATE car_offers SET make = 'Opel', model = 'Crossland'
WHERE make = 'Crossland' AND model = 'Grandland';

-- Backfill computed_generation for the corrected rows using the same range match
-- the scraper applies at insert time (start_year <= computed_year <= end_year,
-- treating a NULL end_year as open-ended).
UPDATE car_offers co
SET computed_generation = cg.generation_name
FROM car_generations cg
WHERE co.make = 'Opel'
  AND co.model = 'Crossland'
  AND co.computed_generation IS NULL
  AND cg.make = 'Opel'
  AND cg.model = 'Crossland'
  AND co.computed_year BETWEEN cg.start_year AND COALESCE(cg.end_year, 2100);
