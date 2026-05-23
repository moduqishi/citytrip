package com.citytrip.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DotEnvEnvironmentPostProcessorTest {

    @Test
    void loadsRootDotEnvWhenStartedFromBackendDirectory() throws Exception {
        Path root = Files.createTempDirectory("citytrip-dotenv-root");
        Path backend = Files.createDirectories(root.resolve("backend"));
        Files.writeString(root.resolve(".env"), """
                APP_JWT_SECRET=secret-from-dotenv
                APP_AMAP_API_KEY=amap-from-dotenv
                APP_DB_NAME=city_trip_test
                """);

        String previousUserDir = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", backend.toString());
            ConfigurableEnvironment environment = new StandardEnvironment();

            new DotEnvEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

            assertThat(environment.getProperty("APP_JWT_SECRET")).isEqualTo("secret-from-dotenv");
            assertThat(environment.getProperty("APP_AMAP_API_KEY")).isEqualTo("amap-from-dotenv");
            assertThat(environment.getProperty("APP_DB_NAME")).isEqualTo("city_trip_test");
        } finally {
            System.setProperty("user.dir", previousUserDir);
        }
    }

    @Test
    void keepsExplicitEnvironmentValuesAheadOfDotEnvFile() throws Exception {
        Path root = Files.createTempDirectory("citytrip-dotenv-override");
        Files.writeString(root.resolve(".env"), "APP_JWT_SECRET=secret-from-dotenv\n");

        String previousUserDir = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", root.toString());
            ConfigurableEnvironment environment = new StandardEnvironment();
            environment.getPropertySources().addFirst(new MapPropertySource(
                    "testOverrides",
                    Map.of("APP_JWT_SECRET", "secret-explicit")
            ));

            new DotEnvEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

            assertThat(environment.getProperty("APP_JWT_SECRET")).isEqualTo("secret-explicit");
        } finally {
            System.setProperty("user.dir", previousUserDir);
        }
    }
}
