package com.aman.studentmanagementsystem.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aman.studentmanagementsystem.dao.StudentDAO;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;

class AppConfigTest {

    private static final String TEST_URL_PREFIX = "jdbc:tracking-hikari-test://";

    static {
        try {
            DriverManager.registerDriver(new TrackingJdbcDriver());
        } catch (SQLException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @BeforeEach
    void resetCounters() {
        TrackingJdbcDriver.reset();
    }

    @Test
    void dataSourceBeanIsBoundedHikariDataSource() {
        try (AnnotationConfigApplicationContext context = createContext(defaultTestProperties())) {
            DataSource dataSource = context.getBean(DataSource.class);
            HikariDataSource hikari = assertInstanceOf(HikariDataSource.class, dataSource);

            assertEquals(5, hikari.getMaximumPoolSize());
            assertEquals(1, hikari.getMinimumIdle());
            assertTrue(
                    hikari.getConnectionTimeout() > 0 && hikari.getConnectionTimeout() <= 30_000L);
            assertEquals(TrackingJdbcDriver.class.getName(), hikari.getDriverClassName());
            assertEquals(
                    TEST_URL_PREFIX + "localhost/student_management_system", hikari.getJdbcUrl());
            assertEquals("testuser", hikari.getUsername());
            assertEquals("testpass", hikari.getPassword());
            assertFalse(hikari.isClosed());

            JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);
            assertSame(hikari, jdbcTemplate.getDataSource());
            assertInstanceOf(StudentDAO.class, context.getBean(StudentDAO.class));
        }
    }

    @Test
    void contextShutdownClosesHikariPoolAndPhysicalConnections() {
        HikariDataSource hikari;

        try (AnnotationConfigApplicationContext context = createContext(defaultTestProperties())) {
            hikari = assertInstanceOf(HikariDataSource.class, context.getBean(DataSource.class));
            JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);

            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            assertEquals(1, result);
            assertFalse(hikari.isClosed());
            assertTrue(TrackingJdbcDriver.PHYSICAL_CONNECTIONS_CREATED.get() >= 1);
        }

        assertTrue(hikari.isClosed());
        assertEquals(
                TrackingJdbcDriver.PHYSICAL_CONNECTIONS_CREATED.get(),
                TrackingJdbcDriver.PHYSICAL_CONNECTIONS_CLOSED.get());
    }

    @Test
    void repeatedQueriesReusePooledConnection() {
        try (AnnotationConfigApplicationContext context = createContext(defaultTestProperties())) {
            HikariDataSource hikari =
                    assertInstanceOf(HikariDataSource.class, context.getBean(DataSource.class));
            JdbcTemplate jdbcTemplate = context.getBean(JdbcTemplate.class);

            int queryCount = 20;
            for (int i = 0; i < queryCount; i++) {
                Integer value = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
                assertEquals(1, value);
            }

            int createdConnections = TrackingJdbcDriver.PHYSICAL_CONNECTIONS_CREATED.get();
            assertEquals(queryCount, TrackingJdbcDriver.QUERIES_EXECUTED.get());
            assertTrue(
                    createdConnections >= 1 && createdConnections <= hikari.getMinimumIdle() + 1,
                    "Expected at most "
                            + (hikari.getMinimumIdle() + 1)
                            + " physical connections for "
                            + queryCount
                            + " sequential queries, but created "
                            + createdConnections);
            assertEquals(0, TrackingJdbcDriver.PHYSICAL_CONNECTIONS_CLOSED.get());
        }
    }

    @Test
    void failsFastWhenRequiredPropertyIsMissing() {
        Map<String, Object> properties = defaultTestProperties();
        properties.put("db.password", "   ");

        BeanCreationException exception =
                assertThrows(
                        BeanCreationException.class,
                        () -> {
                            try (AnnotationConfigApplicationContext ignored =
                                    createContext(properties)) {
                                // Should fail during refresh
                            }
                        });

        assertTrue(hasCauseMessageContaining(exception, "db.password"));
    }

    @Test
    void failsFastWhenDatabaseIsUnreachable() {
        Map<String, Object> properties = defaultTestProperties();
        properties.put("db.url", TEST_URL_PREFIX + "fail");

        BeanCreationException exception =
                assertThrows(
                        BeanCreationException.class,
                        () -> {
                            try (AnnotationConfigApplicationContext ignored =
                                    createContext(properties)) {
                                // Should fail during HikariPool initialization
                            }
                        });

        assertTrue(hasCauseMessageContaining(exception, "Simulated unreachable database"));
    }

    @Test
    void dataSourcePrefersEnvironmentVariablesOverProperties() {
        StandardEnvironment environment =
                environmentWith(
                        Map.of(
                                "db.driver", "org.postgresql.Driver",
                                "db.url", TEST_URL_PREFIX + "localhost:5434/from_properties",
                                "db.username", "prop_user",
                                "db.password", "prop_secret"));
        Map<String, String> env =
                Map.of(
                        "DB_DRIVER",
                        TrackingJdbcDriver.class.getName(),
                        "DB_URL",
                        TEST_URL_PREFIX + "db.internal:5432/from_env",
                        "DB_USERNAME",
                        "env_user",
                        "DB_PASSWORD",
                        "env_secret");

        AppConfig config = new AppConfig(environment, env::get);
        try (HikariDataSource hikari =
                assertInstanceOf(HikariDataSource.class, config.dataSource())) {
            assertEquals(TrackingJdbcDriver.class.getName(), hikari.getDriverClassName());
            assertEquals(TEST_URL_PREFIX + "db.internal:5432/from_env", hikari.getJdbcUrl());
            assertEquals("env_user", hikari.getUsername());
            assertEquals("env_secret", hikari.getPassword());
        }
    }

    @Test
    void dataSourceFallsBackToEnvironmentPropertiesWhenEnvVarsMissing() {
        StandardEnvironment environment =
                environmentWith(
                        Map.of(
                                "db.driver",
                                TrackingJdbcDriver.class.getName(),
                                "db.url",
                                TEST_URL_PREFIX + "localhost:5434/prop_db",
                                "db.username",
                                "prop_user",
                                "db.password",
                                "prop_secret"));

        AppConfig config = new AppConfig(environment, key -> null);
        try (HikariDataSource hikari =
                assertInstanceOf(HikariDataSource.class, config.dataSource())) {
            assertEquals(TrackingJdbcDriver.class.getName(), hikari.getDriverClassName());
            assertEquals(TEST_URL_PREFIX + "localhost:5434/prop_db", hikari.getJdbcUrl());
            assertEquals("prop_user", hikari.getUsername());
            assertEquals("prop_secret", hikari.getPassword());
        }
    }

    @Test
    void dataSourceUsesDefaultDriverAndUrlWhenOnlyCredentialsProvided() {
        StandardEnvironment environment = environmentWith(Map.of());
        Map<String, String> env =
                Map.of(
                        "DB_USERNAME", "env_user",
                        "DB_PASSWORD", "env_secret");

        AppConfig config = new AppConfig(environment, env::get);
        HikariConfig hikariConfig = config.buildHikariConfig();

        assertEquals("org.postgresql.Driver", hikariConfig.getDriverClassName());
        assertEquals(
                "jdbc:postgresql://localhost:5434/student_management_system",
                hikariConfig.getJdbcUrl());
        assertEquals("env_user", hikariConfig.getUsername());
        assertEquals("env_secret", hikariConfig.getPassword());
        assertEquals(5, hikariConfig.getMaximumPoolSize());
        assertEquals(1, hikariConfig.getMinimumIdle());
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
                                            "db.driver",
                                            TrackingJdbcDriver.class.getName(),
                                            "db.url",
                                            TEST_URL_PREFIX + "localhost:5434/context_db",
                                            "db.username",
                                            "ctx_user",
                                            "db.password",
                                            "ctx_secret")));
            context.register(AppConfig.class);
            context.refresh();

            HikariDataSource hikari =
                    assertInstanceOf(HikariDataSource.class, context.getBean(DataSource.class));
            assertEquals(TEST_URL_PREFIX + "localhost:5434/context_db", hikari.getJdbcUrl());
            assertEquals("ctx_user", hikari.getUsername());
            assertEquals("ctx_secret", hikari.getPassword());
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

    private static Map<String, Object> defaultTestProperties() {
        Map<String, Object> props = new HashMap<>();
        props.put("db.driver", TrackingJdbcDriver.class.getName());
        props.put("db.url", TEST_URL_PREFIX + "localhost/student_management_system");
        props.put("db.username", "testuser");
        props.put("db.password", "testpass");
        return props;
    }

    private static AnnotationConfigApplicationContext createContext(
            Map<String, Object> properties) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource("test-db-props", properties));
        context.register(AppConfig.class);
        context.refresh();
        return context;
    }

    private static boolean hasCauseMessageContaining(
            Throwable throwable, String expectedSubstring) {
        Throwable current = throwable;
        while (current != null) {
            if (current.getMessage() != null && current.getMessage().contains(expectedSubstring)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    public static class TrackingJdbcDriver implements Driver {

        static final AtomicInteger PHYSICAL_CONNECTIONS_CREATED = new AtomicInteger();
        static final AtomicInteger PHYSICAL_CONNECTIONS_CLOSED = new AtomicInteger();
        static final AtomicInteger QUERIES_EXECUTED = new AtomicInteger();

        static void reset() {
            PHYSICAL_CONNECTIONS_CREATED.set(0);
            PHYSICAL_CONNECTIONS_CLOSED.set(0);
            QUERIES_EXECUTED.set(0);
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            if (url.contains("fail")) {
                throw new SQLException("Simulated unreachable database");
            }
            PHYSICAL_CONNECTIONS_CREATED.incrementAndGet();
            return createConnectionProxy();
        }

        @Override
        public boolean acceptsURL(String url) {
            return url != null && url.startsWith(TEST_URL_PREFIX);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
            return new DriverPropertyInfo[0];
        }

        @Override
        public int getMajorVersion() {
            return 1;
        }

        @Override
        public int getMinorVersion() {
            return 0;
        }

        @Override
        public boolean jdbcCompliant() {
            return false;
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            throw new SQLFeatureNotSupportedException();
        }

        private static Connection createConnectionProxy() {
            AtomicBoolean closed = new AtomicBoolean(false);
            AtomicBoolean autoCommit = new AtomicBoolean(true);

            return (Connection)
                    Proxy.newProxyInstance(
                            TrackingJdbcDriver.class.getClassLoader(),
                            new Class<?>[] {Connection.class},
                            (proxy, method, args) ->
                                    switch (method.getName()) {
                                        case "close" -> {
                                            if (closed.compareAndSet(false, true)) {
                                                PHYSICAL_CONNECTIONS_CLOSED.incrementAndGet();
                                            }
                                            yield null;
                                        }
                                        case "isClosed" -> closed.get();
                                        case "isValid" -> !closed.get();
                                        case "getAutoCommit" -> autoCommit.get();
                                        case "setAutoCommit" -> {
                                            autoCommit.set((Boolean) args[0]);
                                            yield null;
                                        }
                                        case "getTransactionIsolation" ->
                                                Connection.TRANSACTION_READ_COMMITTED;
                                        case "getNetworkTimeout" -> 0;
                                        case "isReadOnly" -> false;
                                        case "getCatalog" -> "student_management_system";
                                        case "getSchema" -> "public";
                                        case "createStatement" ->
                                                createStatementProxy(Statement.class);
                                        case "prepareStatement" ->
                                                createStatementProxy(PreparedStatement.class);
                                        case "isWrapperFor" -> false;
                                        case "equals" -> proxy == args[0];
                                        case "hashCode" -> System.identityHashCode(proxy);
                                        case "toString" ->
                                                "TrackingConnection@"
                                                        + System.identityHashCode(proxy);
                                        default -> defaultValue(method.getReturnType());
                                    });
        }

        private static Object createStatementProxy(Class<?> statementInterface) {
            AtomicBoolean closed = new AtomicBoolean(false);

            return Proxy.newProxyInstance(
                    TrackingJdbcDriver.class.getClassLoader(),
                    new Class<?>[] {statementInterface},
                    (proxy, method, args) ->
                            switch (method.getName()) {
                                case "executeQuery" -> {
                                    QUERIES_EXECUTED.incrementAndGet();
                                    yield createSingleIntResultSetProxy();
                                }
                                case "executeUpdate" -> {
                                    QUERIES_EXECUTED.incrementAndGet();
                                    yield 1;
                                }
                                case "execute" -> {
                                    QUERIES_EXECUTED.incrementAndGet();
                                    yield true;
                                }
                                case "close" -> {
                                    closed.set(true);
                                    yield null;
                                }
                                case "isClosed" -> closed.get();
                                case "equals" -> proxy == args[0];
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "toString" ->
                                        "TrackingStatement@" + System.identityHashCode(proxy);
                                default -> defaultValue(method.getReturnType());
                            });
        }

        private static ResultSet createSingleIntResultSetProxy() {
            AtomicBoolean hasNext = new AtomicBoolean(true);
            ResultSetMetaData metaData =
                    (ResultSetMetaData)
                            Proxy.newProxyInstance(
                                    TrackingJdbcDriver.class.getClassLoader(),
                                    new Class<?>[] {ResultSetMetaData.class},
                                    (proxy, method, args) ->
                                            switch (method.getName()) {
                                                case "getColumnCount" -> 1;
                                                case "getColumnLabel", "getColumnName" -> "col1";
                                                default -> defaultValue(method.getReturnType());
                                            });

            return (ResultSet)
                    Proxy.newProxyInstance(
                            TrackingJdbcDriver.class.getClassLoader(),
                            new Class<?>[] {ResultSet.class},
                            (proxy, method, args) ->
                                    switch (method.getName()) {
                                        case "next" -> hasNext.getAndSet(false);
                                        case "getInt" -> 1;
                                        case "getObject" -> 1;
                                        case "wasNull" -> false;
                                        case "getMetaData" -> metaData;
                                        case "equals" -> proxy == args[0];
                                        case "hashCode" -> System.identityHashCode(proxy);
                                        case "toString" ->
                                                "TrackingResultSet@"
                                                        + System.identityHashCode(proxy);
                                        default -> defaultValue(method.getReturnType());
                                    });
        }

        private static Object defaultValue(Class<?> returnType) {
            if (!returnType.isPrimitive()) {
                return null;
            }
            if (returnType == boolean.class) {
                return false;
            }
            if (returnType == byte.class) {
                return (byte) 0;
            }
            if (returnType == short.class) {
                return (short) 0;
            }
            if (returnType == int.class) {
                return 0;
            }
            if (returnType == long.class) {
                return 0L;
            }
            if (returnType == float.class) {
                return 0.0f;
            }
            if (returnType == double.class) {
                return 0.0d;
            }
            if (returnType == char.class) {
                return '\0';
            }
            return null;
        }
    }
}
