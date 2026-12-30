CREATE TABLE destination (
    id           VARCHAR(40) PRIMARY KEY,
    country_code VARCHAR(2)  NOT NULL,
    iata         VARCHAR(3)  NOT NULL UNIQUE
);

CREATE TABLE destination_translation (
    destination_id VARCHAR(40)  NOT NULL REFERENCES destination (id),
    locale         VARCHAR(2)   NOT NULL CHECK (locale IN ('az', 'ru', 'en', 'tr')),
    city           VARCHAR(100) NOT NULL,
    country        VARCHAR(100) NOT NULL,
    PRIMARY KEY (destination_id, locale)
);
