package com.amywhere.destination;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import java.util.Set;

/** A city the product covers. City and country names live in {@link DestinationTranslation}. */
@Entity
public class Destination {

    @Id
    private String id;

    private String countryCode;

    private String iata;

    /** Airport codes that differ from the city code, e.g. CDG and ORY for Paris. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "destination_airport", joinColumns = @JoinColumn(name = "destination_id"))
    @Column(name = "iata")
    private Set<String> airports = Set.of();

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

    /** True for the city code and for every airport of the city. */
    public boolean hasCode(String code) {
        return iata.equals(code) || airports.contains(code);
    }
}
