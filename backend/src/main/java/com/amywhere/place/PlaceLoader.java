package com.amywhere.place;

import com.amywhere.common.AmywhereProperties;
import com.amywhere.content.ContentFiles;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Replaces the places in the database with the content files at startup. Invalid files stop the
 * startup and change nothing, so the version already running keeps serving the old content.
 */
@Component
class PlaceLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlaceLoader.class);

    private final ResourceLoader resources;
    private final AmywhereProperties properties;
    private final PlaceRepository places;

    PlaceLoader(ResourceLoader resources, AmywhereProperties properties, PlaceRepository places) {
        this.resources = resources;
        this.properties = properties;
        this.places = places;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        Resource directory = resources.getResource(properties.contentLocation());
        if (!ContentFiles.exists(directory, PlaceFileReader.PLACES)) {
            log.warn("No place files in {}, places stay as they are", properties.contentLocation());
            return;
        }
        List<Place> loaded = PlaceFileReader.read(directory);
        places.deleteAllInBatch();   // translations and prices go with them (ON DELETE CASCADE)
        places.saveAll(loaded);
        log.info("Loaded {} places", loaded.size());
    }
}
