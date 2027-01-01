package com.amywhere.destination;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

interface DestinationRepository extends Repository<Destination, String> {

    Optional<Destination> findById(String id);

    List<Destination> findAll();
}
