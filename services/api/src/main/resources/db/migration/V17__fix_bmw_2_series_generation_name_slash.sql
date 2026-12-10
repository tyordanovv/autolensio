-- "F22/F23" was entered with a literal slash, unlike every other combined-code
-- generation in this table (e.g. F32-F33-F36, G30-G31-G38, E90-E92-E93), which
-- use a hyphen. A slash in a path segment breaks the generation detail page:
-- URL-encoded (%2F) it gets rejected by Tomcat before reaching the app, and
-- unencoded it splits into an extra path segment. Align it with the hyphen
-- convention instead of special-casing slashes in the server/routing layer.
UPDATE car_generations
SET generation_name = 'F22-F23'
WHERE generation_name = 'F22/F23';

UPDATE car_offers
SET computed_generation = 'F22-F23'
WHERE computed_generation = 'F22/F23';
