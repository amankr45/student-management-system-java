package com.aman.studentmanagementsystem.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class AppConfigTest {

    @Test
    void dataSourceResolvesExternalizedCredentialsAndUrl() {
        try (AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext()) {
            context.getEnvironment()
                    .getPropertySources()
                    .addFirst(
                            new MapPropertySource(
                                    "testEnv",
                                    Map.of(
                                            "DB_URL",
                                            "jdbc:postgresql://localhost:5432/test_db",
                                            "DB_USERNAME",
                                            "test_user",
                                            "DB_PASSWORD",
                                            "test_secret")));
            context.register(AppConfig.class);
            context.refresh();

            DataSource dataSource = context.getBean(DataSource.class);
            DriverManagerDataSource driverManagerDataSource =
                    assertInstanceOf(DriverManagerDataSource.class, dataSource);
            assertEquals(
                    "jdbc:postgresql://localhost:5432/test_db", driverManagerDataSource.getUrl());
            assertEquals("test_user", driverManagerDataSource.getUsername());
            assertEquals("test_secret", driverManagerDataSource.getPassword());
        }
    }

    @Test
    void dataSourceUsesDefaultUrlWhenDbUrlIsUnset() {
        try (AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext()) {
            context.getEnvironment()
                    .getPropertySources()
                    .addFirst(
                            new MapPropertySource(
                                    "testEnv",
                                    Map.of(
                                            "DB_USERNAME",
                                            "test_user",
                                            "DB_PASSWORD",
                                            "test_secret")));
            context.register(AppConfig.class);
            context.refresh();

            DriverManagerDataSource dataSource =
                    assertInstanceOf(
                            DriverManagerDataSource.class, context.getBean(DataSource.class));
            assertEquals(
                    "jdbc:postgresql://localhost:5434/student_management_system",
                    dataSource.getUrl());
            assertEquals("test_user", dataSource.getUsername());
            assertEquals("test_secret", dataSource.getPassword());
        }
    }

    @Test
    void dataSourceFailsWhenCredentialsAreMissing() {
        try (AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext()) {
            context.register(AppConfig.class);
            assertThrows(Exception.class, context::refresh);
        }
    }
}
