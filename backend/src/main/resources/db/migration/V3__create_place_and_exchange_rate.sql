CREATE TABLE place (
    id                 VARCHAR(80)  PRIMARY KEY,
    destination_id     VARCHAR(40)  NOT NULL REFERENCES destination (id),
    kind               VARCHAR(20)  NOT NULL CHECK (kind IN ('FAMOUS', 'HIDDEN_GEM')),
    position           INTEGER      NOT NULL,
    map_query          VARCHAR(200) NOT NULL,
    check_before_visit BOOLEAN      NOT NULL,
    source_url         TEXT         NOT NULL,
    checked_at         DATE         NOT NULL,
    status             VARCHAR(20)  NOT NULL CHECK (status IN ('CONFIRMED', 'CONFLICTING', 'UNCONFIRMED'))
);

CREATE INDEX place_destination_idx ON place (destination_id);

CREATE TABLE place_translation (
    place_id    VARCHAR(80)  NOT NULL REFERENCES place (id) ON DELETE CASCADE,
    locale      VARCHAR(2)   NOT NULL CHECK (locale IN ('az', 'ru', 'en', 'tr')),
    name        VARCHAR(200) NOT NULL,
    description TEXT         NOT NULL,
    note        TEXT,
    PRIMARY KEY (place_id, locale)
);

-- Seasonal and future prices are separate rows. A null bound means "no limit on that side".
-- Null amounts mean "the price for this period is unknown"; zero means free.
CREATE TABLE place_price (
    place_id   VARCHAR(80) NOT NULL REFERENCES place (id) ON DELETE CASCADE,
    valid_from DATE,
    valid_to   DATE,
    min_amount NUMERIC(12, 2),
    max_amount NUMERIC(12, 2),
    currency   VARCHAR(3),
    source_url TEXT        NOT NULL,
    checked_at DATE        NOT NULL,
    status     VARCHAR(20) NOT NULL CHECK (status IN ('CONFIRMED', 'CONFLICTING', 'UNCONFIRMED')),
    CHECK (valid_from <= valid_to),
    CHECK (min_amount >= 0 AND min_amount <= max_amount),
    CHECK ((min_amount IS NULL) = (max_amount IS NULL) AND (min_amount IS NULL) = (currency IS NULL))
);

CREATE INDEX place_price_place_idx ON place_price (place_id);

CREATE TABLE exchange_rate (
    currency     VARCHAR(3)     NOT NULL,
    rate_date    DATE           NOT NULL,
    azn_per_unit NUMERIC(18, 8) NOT NULL CHECK (azn_per_unit > 0),
    PRIMARY KEY (currency, rate_date)
);
