-- Airports of each city (Travelpayouts airport list, January 2027). The city code itself can also be
-- an airport code. Used to notice that an origin is the destination city.
CREATE TABLE destination_airport (
    destination_id VARCHAR(40) NOT NULL REFERENCES destination (id) ON DELETE CASCADE,
    iata           VARCHAR(3)  NOT NULL PRIMARY KEY
);

INSERT INTO destination_airport (destination_id, iata) VALUES
    ('istanbul', 'SAW'),
    ('dubai', 'DWC'),
    ('cairo', 'CCE'),
    ('cairo', 'SPX'),
    ('beijing', 'NAY'),
    ('beijing', 'PEK'),
    ('beijing', 'PKX'),
    ('tokyo', 'HND'),
    ('tokyo', 'NRT'),
    ('paris', 'BVA'),
    ('paris', 'CDG'),
    ('paris', 'ORY'),
    ('venice', 'TSF'),
    ('rome', 'CIA'),
    ('rome', 'FCO'),
    ('brussels', 'CRL');
