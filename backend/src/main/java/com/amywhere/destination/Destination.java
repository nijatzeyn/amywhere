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

    public Destination(String id, String countryCode, String iata) {
        this.id = id;
        this.countryCode = countryCode;
        this.iata = iata;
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
