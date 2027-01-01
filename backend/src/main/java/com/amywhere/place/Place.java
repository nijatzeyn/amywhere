package com.amywhere.place;

import com.amywhere.content.Source;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A sight in a destination. Loaded from the content files, never edited through the API. */
@Entity
public class Place {

    @Id
    private String id;

    private String destinationId;

    @Enumerated(EnumType.STRING)
    private PlaceKind kind;

    private int position;

    private String mapQuery;

    private boolean checkBeforeVisit;

    @Embedded
    private Source source;

    /** Key: locale code. */
    @ElementCollection
    @CollectionTable(name = "place_translation", joinColumns = @JoinColumn(name = "place_id"))
    @MapKeyColumn(name = "locale")
    private Map<String, PlaceText> texts = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "place_price", joinColumns = @JoinColumn(name = "place_id"))
    private List<PlacePrice> prices = new ArrayList<>();

    protected Place() {
        // for JPA
    }

    Place(
            String id,
            String destinationId,
            PlaceKind kind,
            int position,
            String mapQuery,
            boolean checkBeforeVisit,
            Source source,
            Map<String, PlaceText> texts,
            List<PlacePrice> prices) {
        this.id = id;
        this.destinationId = destinationId;
        this.kind = kind;
        this.position = position;
        this.mapQuery = mapQuery;
        this.checkBeforeVisit = checkBeforeVisit;
        this.source = source;
        this.texts = new HashMap<>(texts);
        this.prices = new ArrayList<>(prices);
    }

    String getId() {
        return id;
    }

    PlaceKind getKind() {
        return kind;
    }

    String getMapQuery() {
        return mapQuery;
    }

    boolean isCheckBeforeVisit() {
        return checkBeforeVisit;
    }

    Source getSource() {
        return source;
    }

    Map<String, PlaceText> getTexts() {
        return texts;
    }

    List<PlacePrice> getPrices() {
        return prices;
    }
}
