package StudentManagementSystem.v3;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.function.Function;

public class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:postgresql://localhost:5434/student_management_system";

    public static Connection getConnection() {
        return getConnection(System::getenv);
    }

    static Connection getConnection(Function<String, String> envProvider) {
        String url = resolveOrDefault(envProvider, "DB_URL", DEFAULT_URL);
        String username = requireEnv(envProvider, "DB_USERNAME");
        String password = requireEnv(envProvider, "DB_PASSWORD");

        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new RuntimeException("Database Connection Failed", e);
        }
    }

    private static String resolveOrDefault(
            Function<String, String> envProvider,
            String name,
            String defaultValue
    ) {
        String value = envProvider.apply(name);
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }

    private static String requireEnv(Function<String, String> envProvider, String name) {
        String value = envProvider.apply(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required database environment variable: " + name
            );
        }
        return value;
    }
}
