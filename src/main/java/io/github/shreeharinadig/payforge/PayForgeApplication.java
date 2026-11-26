package io.github.shreeharinadig.payforge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point.
 *
 * {@code @SpringBootApplication} combines three things: it marks this class as configuration,
 * turns on auto-configuration, and scans this package and its sub-packages for components.
 * {@code @ConfigurationPropertiesScan} finds classes that hold typed settings.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PayForgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayForgeApplication.class, args);
    }
}
