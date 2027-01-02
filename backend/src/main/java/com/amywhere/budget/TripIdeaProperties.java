package com.amywhere.budget;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code amywhere.trip-ideas.*} section of application.yml. */
@ConfigurationProperties("amywhere.trip-ideas")
record TripIdeaProperties(int daysAhead, int minDays, int maxDays, int maxIdeas) {
}
