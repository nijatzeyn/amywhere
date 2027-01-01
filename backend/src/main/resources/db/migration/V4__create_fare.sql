-- Cheapest known return fare for each route and pair of dates.
CREATE TABLE fare (
    origin             VARCHAR(3) NOT NULL,
    destination        VARCHAR(3) NOT NULL,
    depart_on          DATE       NOT NULL,
    return_on          DATE       NOT NULL,
    price_azn          BIGINT     NOT NULL CHECK (price_azn > 0),
    outbound_transfers INTEGER    NOT NULL,
    return_transfers   INTEGER    NOT NULL,
    found_at           DATE       NOT NULL,
    confirmed_at       TIMESTAMPTZ,   -- last exact-date answer; null if only seen in a month answer
    PRIMARY KEY (origin, destination, depart_on, return_on)
);

-- Remembers when a departure month and return month were last loaded, even if there were no fares.
CREATE TABLE fare_month (
    origin       VARCHAR(3)  NOT NULL,
    destination  VARCHAR(3)  NOT NULL,
    depart_month DATE        NOT NULL,
    return_month DATE        NOT NULL,
    refreshed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (origin, destination, depart_month, return_month)
);
