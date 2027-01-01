package com.amywhere.place;

import jakarta.persistence.Embeddable;

/** Everything about a place that is written in one language. {@code note} may be null. */
@Embeddable
public record PlaceText(String name, String description, String note) {
}
