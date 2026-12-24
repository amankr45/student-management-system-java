package com.aman.studentmanagementsystem.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class AppConfigTest {

    @Test
    void dataSourcePrefersEnvironmentVariablesOverProperties() {
        StandardEnvironment environment =
                environmentWith(
                        Map.of(
                                "db.driver", "org.postgresql.Driver",
                                "db.url", "jdbc:postgresql://localhost:5434/from_properties",
                                "db.username", "prop_user",
                                "db.password", "prop_secret"));
        Map<String, String> env =
                Map.of(
                        "DB_URL", "jdbc:postgresql://db.internal:5432/from_env",
                        "DB_USERNAME", "env_user",
                        "DB_PASSWORD", "env_secret");

        AppConfig config = new AppConfig(environment, env::get);
        DataSource dataSource = config.dataSource();

        DriverManagerDataSource dmDataSource =
                assertInstanceOf(DriverManagerDataSource.class, dataSource);
        assertEquals("jdbc:postgresql://db.internal:5432/from_env", dmDataSource.getUrl());
        assertEquals("env_user", dmDataSource.getUsername());
        assertEquals("env_secret", dmDataSource.getPassword());
    }

    @Test
    void dataSourceFallsBackToEnvironmentPropertiesWhenEnvVarsMissing() {
        StandardEnvironment environment =
                environmentWith(
                        Map.of(
                                "db.driver", "org.postgresql.Driver",
                                "db.url", "jdbc:postgresql://localhost:5434/prop_db",
                                "db.username", "prop_user",
                                "db.password", "prop_secret"));

        AppConfig config = new AppConfig(environment, key -> null);
        DriverManagerDataSource dmDataSource =
                assertInstanceOf(DriverManagerDataSource.class, config.dataSource());

        assertEquals("jdbc:postgresql://localhost:5434/prop_db", dmDataSource.getUrl());
        assertEquals("prop_user", dmDataSource.getUsername());
        assertEquals("prop_secret", dmDataSource.getPassword());
    }

    @Test
    void dataSourceUsesDefaultDriverAndUrlWhenOnlyCredentialsProvided() {
        StandardEnvironment environment = environmentWith(Map.of());
        Map<String, String> env =
                Map.of(
                        "DB_USERNAME", "env_user",
                        "DB_PASSWORD", "env_secret");

        AppConfig config = new AppConfig(environment, env::get);
        DriverManagerDataSource dmDataSource =
                assertInstanceOf(DriverManagerDataSource.class, config.dataSource());

        assertEquals(
                "jdbc:postgresql://localhost:5434/student_management_system",
                dmDataSource.getUrl());
        assertEquals("env_user", dmDataSource.getUsername());
        assertEquals("env_secret", dmDataSource.getPassword());
    }

    @Test
    void dataSourceThrowsWhenUsernameMissing() {
        StandardEnvironment environment = environmentWith(Map.of());
        Map<String, String> env = Map.of("DB_PASSWORD", "env_secret");

        AppConfig config = new AppConfig(environment, env::get);

        IllegalStateException ex = assertThrows(IllegalStateException.class, config::dataSource);
        assertTrue(ex.getMessage().contains("DB_USERNAME"));
        assertFalse(ex.getMessage().contains("env_secret"));
    }

    @Test
    void dataSourceThrowsWhenPasswordMissingOrBlank() {
        StandardEnvironment environment = environmentWith(Map.of("db.password", "   "));
        Map<String, String> env =
                Map.of(
                        "DB_USERNAME", "env_user",
                        "DB_PASSWORD", " ");

        AppConfig config = new AppConfig(environment, env::get);

        IllegalStateException ex = assertThrows(IllegalStateException.class, config::dataSource);
        assertTrue(ex.getMessage().contains("DB_PASSWORD"));
        assertFalse(ex.getMessage().contains("env_user"));
    }

    @Test
    void springContextInitializesWithoutDatabasePropertiesFileOnClasspath() {
        try (AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext()) {
            context.getEnvironment()
                    .getPropertySources()
                    .addFirst(
                            new MapPropertySource(
                                    "test",
                                    Map.of(
                                            "db.url",
                                            "jdbc:postgresql://localhost:5434/context_db",
                                            "db.username",
                                            "ctx_user",
                                            "db.password",
                                            "ctx_secret")));
            context.register(AppConfig.class);
            context.refresh();

            DriverManagerDataSource dmDataSource =
                    assertInstanceOf(
                            DriverManagerDataSource.class, context.getBean(DataSource.class));
            assertEquals("jdbc:postgresql://localhost:5434/context_db", dmDataSource.getUrl());
            assertEquals("ctx_user", dmDataSource.getUsername());
            assertEquals("ctx_secret", dmDataSource.getPassword());
        }
    }

    private static StandardEnvironment environmentWith(Map<String, Object> properties) {
        StandardEnvironment environment = new StandardEnvironment();
        environment
                .getPropertySources()
                .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment
                .getPropertySources()
                .remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        if (!properties.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("test", properties));
        }
        return environment;
    }
}
