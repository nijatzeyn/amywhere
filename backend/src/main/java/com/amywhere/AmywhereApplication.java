package com.amywhere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AmywhereApplication {

    public static void main(String[] args) {
        SpringApplication.run(AmywhereApplication.class, args);
    }
}
