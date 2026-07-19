-- Externally hosted display image for a generation (shown on the dashboard's car pages).
-- Nullable: generations without a picture simply render no image on the frontend.
ALTER TABLE public.car_generations ADD COLUMN image_url varchar(1024);
