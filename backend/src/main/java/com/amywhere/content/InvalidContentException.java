package com.amywhere.content;

import java.util.List;

public class InvalidContentException extends RuntimeException {

    public InvalidContentException(List<String> problems) {
        super("Invalid content files:\n- " + String.join("\n- ", problems));
    }
}
