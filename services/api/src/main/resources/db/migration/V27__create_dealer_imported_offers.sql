-- Maps a dealer (user) to a car_offers row imported from their marketplace storefront
-- (e.g. mobile.bg). Kept separate from dealer_cars, which stays pure manual entry for
-- dealers without a marketplace storefront - forcing imports into that table would mean
-- inventing a car_offers row for every manual entry too, which nothing else needs.
CREATE TABLE dealer_imported_offers (
    id           BIGSERIAL     NOT NULL,
    user_id      VARCHAR(255)  NOT NULL,
    car_offer_id BIGINT        NOT NULL,
    photo_url    VARCHAR(1024),
    offer_url    VARCHAR(512),
    source       VARCHAR(50)   NOT NULL DEFAULT 'MOBILE_BG',
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT dealer_imported_offers_pkey PRIMARY KEY (id),
    CONSTRAINT fk_dio_user      FOREIGN KEY (user_id)      REFERENCES users(id),
    CONSTRAINT fk_dio_car_offer FOREIGN KEY (car_offer_id) REFERENCES car_offers(id),
    CONSTRAINT uq_dio_user_offer UNIQUE (user_id, car_offer_id)
);

CREATE INDEX idx_dio_user_id ON dealer_imported_offers(user_id);

COMMENT ON TABLE dealer_imported_offers IS 'Maps a dealer to a car_offers row they imported from a marketplace storefront';
COMMENT ON COLUMN dealer_imported_offers.photo_url IS 'Main listing photo captured at import time - car_offers has no photo column. Refreshed on re-import.';
COMMENT ON COLUMN dealer_imported_offers.offer_url IS 'Storefront listing URL at import/scan time, for re-display. Not authoritative: mobile.bg URLs are slugged and can drift.';
COMMENT ON COLUMN dealer_imported_offers.source IS 'Marketplace the offer was imported from. Only MOBILE_BG exists today.';
