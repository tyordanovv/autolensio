-- Finish V39's Volvo CX60/CX70/CX90 -> XC60/XC70/XC90 rename.
--
-- V39's car_generations step skips a generation whose name is already taken under the new model,
-- without a NOTICE. A catalog that held both a "CX60" and an "XC60" row for the same generation
-- therefore kept the CX60 one while every offer, endpoint and saved configuration moved to XC60 —
-- an empty duplicate model in the catalog. Prod could not be inspected when this was written, so
-- it finishes the job from whatever state the data is in: every statement is a no-op once nothing
-- is left under the old name.

CREATE FUNCTION pg_temp.finish_model_rename(p_make text, p_old text, p_new text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    -- Leftover catalog rows whose generation already exists under the new name fold into it: the
    -- new row keeps its years, inherits the photo when it has none, and stays visible if either
    -- row was active.
    UPDATE car_generations tgt
       SET image_url = COALESCE(tgt.image_url, src.image_url),
           is_active = tgt.is_active OR src.is_active
      FROM car_generations src
     WHERE LOWER(src.make) = LOWER(p_make) AND LOWER(src.model) = LOWER(p_old)
       AND LOWER(tgt.make) = LOWER(p_make) AND LOWER(tgt.model) = LOWER(p_new)
       AND tgt.generation_name = src.generation_name;

    DELETE FROM car_generations src
     WHERE LOWER(src.make) = LOWER(p_make) AND LOWER(src.model) = LOWER(p_old)
       AND EXISTS (SELECT 1 FROM car_generations tgt
                    WHERE LOWER(tgt.make) = LOWER(p_make) AND LOWER(tgt.model) = LOWER(p_new)
                      AND tgt.generation_name = src.generation_name);

    -- Whatever is left has no counterpart and is a plain rename.
    UPDATE car_generations SET model = p_new
     WHERE LOWER(make) = LOWER(p_make) AND LOWER(model) = LOWER(p_old);

    -- Same table list as V39's rename_model; none of these has a unique key on model.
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

SELECT pg_temp.finish_model_rename('Volvo', 'CX60', 'XC60');
SELECT pg_temp.finish_model_rename('Volvo', 'CX70', 'XC70');
SELECT pg_temp.finish_model_rename('Volvo', 'CX90', 'XC90');
