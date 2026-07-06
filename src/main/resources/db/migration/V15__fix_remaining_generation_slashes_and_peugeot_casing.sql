-- Same class of bug as V14 (F22/F23): these generation_name values were entered
-- with a literal slash instead of the hyphen convention used everywhere else
-- (e.g. F32-F33-F36, G30-G31-G38), which breaks the generation detail page URL.
UPDATE car_generations SET generation_name = 'BM-BN'
WHERE make = 'Mazda' AND model = 'Model 3' AND generation_name = 'BM/BN';
UPDATE car_offers SET computed_generation = 'BM-BN'
WHERE LOWER(make) = 'mazda' AND model = 'Model 3' AND computed_generation = 'BM/BN';

UPDATE car_generations SET generation_name = 'GF-GG'
WHERE make = 'Mitsubishi' AND model = 'Outlander' AND generation_name = 'GF/GG';
UPDATE car_offers SET computed_generation = 'GF-GG'
WHERE LOWER(make) = 'mitsubishi' AND model = 'Outlander' AND computed_generation = 'GF/GG';

UPDATE car_generations SET generation_name = '3rd Gen (ZC-ZD)'
WHERE make = 'Suzuki' AND model = 'Swift' AND generation_name = '3rd Gen (ZC/ZD)';
UPDATE car_offers SET computed_generation = '3rd Gen (ZC-ZD)'
WHERE LOWER(make) = 'suzuki' AND model = 'Swift' AND computed_generation = '3rd Gen (ZC/ZD)';

UPDATE car_generations SET generation_name = '4th Gen (FZ-NZ)'
WHERE make = 'Suzuki' AND model = 'Swift' AND generation_name = '4th Gen (FZ/NZ)';
UPDATE car_offers SET computed_generation = '4th Gen (FZ-NZ)'
WHERE LOWER(make) = 'suzuki' AND model = 'Swift' AND computed_generation = '4th Gen (FZ/NZ)';

UPDATE car_generations SET generation_name = '1st Gen (ET-TA)'
WHERE make = 'Suzuki' AND model = 'Vitara' AND generation_name = '1st Gen (ET/TA)';
UPDATE car_offers SET computed_generation = '1st Gen (ET-TA)'
WHERE LOWER(make) = 'suzuki' AND model = 'Vitara' AND computed_generation = '1st Gen (ET/TA)';

UPDATE car_generations SET generation_name = '2nd Gen (FT-GT)'
WHERE make = 'Suzuki' AND model = 'Vitara' AND generation_name = '2nd Gen (FT/GT)';
UPDATE car_offers SET computed_generation = '2nd Gen (FT-GT)'
WHERE LOWER(make) = 'suzuki' AND model = 'Vitara' AND computed_generation = '2nd Gen (FT/GT)';

UPDATE car_generations SET generation_name = '2nd Gen (China fastback-global)'
WHERE make = 'Peugeot' AND model = '408' AND generation_name = '2nd Gen (China fastback/global)';
UPDATE car_offers SET computed_generation = '2nd Gen (China fastback-global)'
WHERE LOWER(make) = 'peugeot' AND model = '408' AND computed_generation = '2nd Gen (China fastback/global)';

-- car_generations.make casing split: 'peugeot' (208/3008 models, added outside
-- any tracked migration) vs 'Peugeot' (everything else, from V6__peugeot.sql).
-- Consolidate on the migration's canonical casing.
UPDATE car_generations SET make = 'Peugeot' WHERE make = 'peugeot';
UPDATE car_offers SET make = 'Peugeot' WHERE LOWER(make) = 'peugeot';

-- car_offers.model casing drift for Honda Civic/Jazz: endpoints.txt casing was
-- corrected at some point, but the scraper's upsert never rewrites model on
-- existing rows, so older rows kept the original casing.
UPDATE car_offers SET model = 'Civic' WHERE LOWER(make) = 'honda' AND model = 'civic';
UPDATE car_offers SET model = 'Jazz' WHERE LOWER(make) = 'honda' AND model = 'jazz';
