package com.amywhere.place;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface PlaceRepository extends JpaRepository<Place, String> {

    List<Place> findByDestinationIdOrderByPosition(String destinationId);
}
