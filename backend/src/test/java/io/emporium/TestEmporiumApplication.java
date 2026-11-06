package io.emporium;

import io.emporium.support.TestcontainersConfiguration;
import org.springframework.boot.SpringApplication;

public class TestEmporiumApplication {

    public static void main(String[] args) {
        SpringApplication.from(EmporiumApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
