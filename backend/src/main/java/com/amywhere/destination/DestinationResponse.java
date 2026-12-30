package com.amywhere.destination;

/** {@code image} is null until a licensed picture exists for the city. */
public record DestinationResponse(
        String id, String countryCode, String iata, String city, String country, ImageResponse image) {

    static DestinationResponse from(DestinationTranslation translation) {
        Destination destination = translation.getDestination();
        return new DestinationResponse(
                destination.getId(),
                destination.getCountryCode(),
                destination.getIata(),
                translation.getCity(),
                translation.getCountry(),
                null);
    }
}
