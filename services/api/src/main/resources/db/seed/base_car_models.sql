INSERT INTO public.car_generations (id, created_at, make, model, generation_name, start_year, end_year) VALUES
-- Audi A4
(4, NOW(), 'Audi', 'A4', 'B8', 2008, 2014),
(5, NOW(), 'Audi', 'A4', 'B9', 2015, 2022),
(6, NOW(), 'Audi', 'A4', 'B9', 2023, NULL),
-- Audi A6
(8, NOW(), 'Audi', 'A6', 'C6', 2004, 2010),
(9, NOW(), 'Audi', 'A6', 'C7', 2011, 2017),
(10, NOW(), 'Audi', 'A6', 'C8', 2018, NULL),
-- Audi S6
(11, NOW(), 'Audi', 'S6', 'C6', 2006, 2011),
(12, NOW(), 'Audi', 'S6', 'C7', 2012, 2018),
(13, NOW(), 'Audi', 'S6', 'C8', 2019, NULL),
-- Audi A7
(14, NOW(), 'Audi', 'A7', '4G', 2010, 2016),
(12, NOW(), 'Audi', 'A7', '4K', 2017, 2022),
(13, NOW(), 'Audi', 'A7', '4L', 2023, NULL),
-- Audi A8
(11, NOW(), 'Audi', 'A8', 'D3', 2002, 2008),
(12, NOW(), 'Audi', 'A8', 'D4', 2009, 2016),
(13, NOW(), 'Audi', 'A8', 'D5', 2017, NULL),
-- Audi S8
(11, NOW(), 'Audi', 'S8', 'D3', 2006, 2008),
(12, NOW(), 'Audi', 'S8', 'D4', 2012, 2016),
(13, NOW(), 'Audi', 'S8', 'D5', 2019, NULL),
-- BMW 3 Series
(14, NOW(), 'BMW', '3 Series', 'E90', 2005, 2010),
(15, NOW(), 'BMW', '3 Series', 'F30', 2011, 2017),
(16, NOW(), 'BMW', '3 Series', 'G20', 2018, NULL),
-- Mercedes E Class
(19, NOW(), 'Mercedes-Benz', 'E Class', 'W212', 2009, 2015),
(20, NOW(), 'Mercedes-Benz', 'E Class', 'W213', 2016, 2022),
(21, NOW(), 'Mercedes-Benz', 'E Class', 'W214', 2023, NULL),
-- Honda Civic
(22, NOW(), 'Honda', 'Civic', '7th Gen', 2001, 2005),
(23, NOW(), 'Honda', 'Civic', '8th Gen', 2006, 2010),
(24, NOW(), 'Honda', 'Civic', '9th Gen', 2011, 2014),
(25, NOW(), 'Honda', 'Civic', '10th Gen', 2015, 2020),
(26, NOW(), 'Honda', 'Civic', '11th Gen', 2021, NULL),
-- Honda Jazz
(27, NOW(), 'Honda', 'Jazz', 'GD', 2001, 2006),
(28, NOW(), 'Honda', 'Jazz', 'GE', 2007, 2012),
(29, NOW(), 'Honda', 'Jazz', 'GK', 2013, 2019),
(30, NOW(), 'Honda', 'Jazz', 'GR', 2020, NULL);