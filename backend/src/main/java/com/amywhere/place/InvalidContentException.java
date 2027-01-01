package com.amywhere.place;

import java.util.List;

class InvalidContentException extends RuntimeException {

    InvalidContentException(List<String> problems) {
        super("Invalid place files:\n- " + String.join("\n- ", problems));
    }
}
