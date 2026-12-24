package com.aman.studentmanagementsystem.config;

import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration
@ComponentScan("com.aman.studentmanagementsystem")
@PropertySource(value = "classpath:database.properties", ignoreResourceNotFound = true)
public class AppConfig {

    private static final String DEFAULT_DRIVER = "org.postgresql.Driver";
    private static final String DEFAULT_URL =
            "jdbc:postgresql://localhost:5434/student_management_system";

    private final Environment environment;
    private final Function<String, String> envProvider;

    @Autowired
    public AppConfig(Environment environment) {
        this(environment, System::getenv);
    }

    AppConfig(Environment environment, Function<String, String> envProvider) {
        this.environment = environment;
        this.envProvider = envProvider;
    }

    @Bean
    public DataSource dataSource() {
        String driver = resolveSetting("DB_DRIVER", "db.driver", DEFAULT_DRIVER);
        String url = resolveSetting("DB_URL", "db.url", DEFAULT_URL);
        String username = requireSetting("DB_USERNAME", "db.username");
        String password = requireSetting("DB_PASSWORD", "db.password");

        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(driver);
        dataSource.setUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);

        return dataSource;
    }

    private String resolveSetting(String envKey, String propertyKey, String defaultValue) {
        String envValue = envProvider.apply(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }
        String propertyValue = environment.getProperty(propertyKey);
        if (propertyValue != null && !propertyValue.isBlank()) {
            return propertyValue;
        }
        return defaultValue;
    }

    private String requireSetting(String envKey, String propertyKey) {
        String value = resolveSetting(envKey, propertyKey, null);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required database configuration: set environment variable "
                            + envKey
                            + " or property "
                            + propertyKey);
        }
        return value;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
