package com.amywhere.destination;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import java.io.Serializable;

@Entity
public class DestinationTranslation {

    @Embeddable
    public record Key(String destinationId, String locale) implements Serializable {
    }

    @EmbeddedId
    private Key key;

    @MapsId("destinationId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Destination destination;

    private String city;

    private String country;

    protected DestinationTranslation() {
        // for JPA
    }

    public Destination getDestination() {
        return destination;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
    }
}
