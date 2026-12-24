package com.aman.studentmanagementsystem.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@ComponentScan("com.aman.studentmanagementsystem")
@PropertySource(value = "classpath:database.properties", ignoreResourceNotFound = true)
public class AppConfig {

    private static final int MAX_POOL_SIZE = 5;
    private static final int MIN_IDLE = 1;
    private static final long CONNECTION_TIMEOUT_MS = 10_000L;
    private static final long IDLE_TIMEOUT_MS = 300_000L;
    private static final long MAX_LIFETIME_MS = 1_800_000L;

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

    @Bean(destroyMethod = "close")
    public DataSource dataSource() {
        return new HikariDataSource(buildHikariConfig());
    }

    HikariConfig buildHikariConfig() {
        String driver = resolveSetting("DB_DRIVER", "db.driver", DEFAULT_DRIVER);
        String url = resolveSetting("DB_URL", "db.url", DEFAULT_URL);
        String username = requireSetting("DB_USERNAME", "db.username");
        String password = requireSetting("DB_PASSWORD", "db.password");

        HikariConfig config = new HikariConfig();
        config.setDriverClassName(driver);
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);

        config.setPoolName("student-management-hikari-pool");
        config.setMaximumPoolSize(MAX_POOL_SIZE);
        config.setMinimumIdle(MIN_IDLE);
        config.setConnectionTimeout(CONNECTION_TIMEOUT_MS);
        config.setIdleTimeout(IDLE_TIMEOUT_MS);
        config.setMaxLifetime(MAX_LIFETIME_MS);

        return config;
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
