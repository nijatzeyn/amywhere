package com.amywhere.destination;

import org.springframework.data.repository.Repository;

interface DestinationRepository extends Repository<Destination, String> {

    boolean existsById(String id);
}
