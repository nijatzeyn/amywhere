package com.amywhere.destination;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** A city the product covers. City and country names live in {@link DestinationTranslation}. */
@Entity
public class Destination {

    @Id
    private String id;

    private String countryCode;

    private String iata;

    protected Destination() {
        // for JPA
    }

    public String getId() {
        return id;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getIata() {
        return iata;
    }
}
