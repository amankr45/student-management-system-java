package StudentManagementSystem.v3;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:postgresql://localhost:5434/student_management_system";

    private static String getEnvOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }

    private static String getRequiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Required environment variable '" + name + "' is not set.");
        }
        return value;
    }

    public static Connection getConnection() {
        String url = getEnvOrDefault("DB_URL", DEFAULT_URL);
        String user = getRequiredEnv("DB_USERNAME");
        String password = getRequiredEnv("DB_PASSWORD");
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new RuntimeException("Database Connection Failed", e);
        }
    }
}
