package com.amywhere.flight;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Destinations the fare source lists as popular for an origin. */
@Service
public class PopularDirections {

    /** {@code cities} holds IATA city codes. */
    public record Popular(Set<String> cities, LocalDate checkedAt) {
    }

    private static final Logger log = LoggerFactory.getLogger(PopularDirections.class);
    private static final Duration KEEP = Duration.ofDays(1);
    private static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(10);

    private final TravelpayoutsClient source;
    private final Clock clock;
    private final Cache<String, Optional<Popular>> cache = Caffeine.newBuilder()
            .expireAfter(Expiry.<String, Optional<Popular>>writing(
                    (origin, popular) -> popular.isPresent() ? KEEP : RETRY_AFTER_FAILURE))
            .maximumSize(5_000)
            .build();

    PopularDirections(TravelpayoutsClient source, Clock clock) {
        this.source = source;
        this.clock = clock;
    }

    /** Empty if the source did not answer. This is an optional extra, so it never fails. */
    public Optional<Popular> from(String origin) {
        return cache.get(origin, key -> {
            try {
                return Optional.of(new Popular(source.findPopularDestinations(key), LocalDate.now(clock)));
            } catch (FareSourceException e) {
                log.warn("No popular directions: {}", e.getMessage());
                return Optional.empty();
            }
        });
    }
}
