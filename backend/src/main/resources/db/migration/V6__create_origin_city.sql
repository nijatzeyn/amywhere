-- Cities a trip can start from. The background job replaces the rows with the list of the fare
-- source; the four rows below are enough until its first run.
CREATE TABLE origin_city (
    iata          VARCHAR(3)   PRIMARY KEY,
    country_code  VARCHAR(2)   NOT NULL,
    name_az       VARCHAR(200) NOT NULL,
    name_ru       VARCHAR(200) NOT NULL,
    name_en       VARCHAR(200) NOT NULL,
    name_tr       VARCHAR(200) NOT NULL,
    airport_count INTEGER      NOT NULL,
    search_text   TEXT         NOT NULL,   -- all names, simplified by SearchText, each between '|'
    refreshed_at  TIMESTAMPTZ              -- null for the rows below
);

INSERT INTO origin_city (iata, country_code, name_az, name_ru, name_en, name_tr, airport_count, search_text) VALUES
    ('BAK', 'AZ', 'Bakı', 'Баку', 'Baku', 'Bakü', 1, '|baki|баку|baku|baku|'),
    ('TBS', 'GE', 'Tbilisi', 'Тбилиси', 'Tbilisi', 'Tiflis', 1, '|tbilisi|тбилиси|tbilisi|tiflis|'),
    ('IST', 'TR', 'İstanbul', 'Стамбул', 'Istanbul', 'İstanbul', 2, '|istanbul|стамбул|istanbul|istanbul|'),
    ('MOW', 'RU', 'Moskva', 'Москва', 'Moscow', 'Moskova', 4, '|moskva|москва|moscow|moskova|');
