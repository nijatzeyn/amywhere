package com.amywhere.destination;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface DestinationTranslationRepository
        extends Repository<DestinationTranslation, DestinationTranslation.Key> {

    /** Fetches the destination in the same query, so listing 14 cities is one round trip. */
    @Query("""
            select t from DestinationTranslation t
            join fetch t.destination d
            where t.key.locale = :locale
            order by d.id
            """)
    List<DestinationTranslation> findAllByLocale(String locale);
}
