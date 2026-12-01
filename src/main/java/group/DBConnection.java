package group;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DBConnection {

    static final String URL = "jdbc:mysql://mysql-26ea90b1-myatoothar5-1f5f.c.aivencloud.com:10007/defaultdb?sslMode=REQUIRED";
    private static final String USER = System.getenv("DB_USER");
    private static final String PASSWORD = System.getenv("DB_PASSWORD");

//    static final String URL = "jdbc:mysql://localhost:3306/project_copy";
//    static final String USER = "root";
//    static final String PASSWORD = "694737";

    private static volatile HikariDataSource dataSource;

    private static HikariDataSource getDataSource() {
        if (dataSource == null) {
            synchronized (DBConnection.class) {
                if (dataSource == null) {
                    HikariConfig config = new HikariConfig();
                    config.setJdbcUrl(URL);
                    config.setUsername(USER);
                    config.setPassword(PASSWORD);
                    config.setMaximumPoolSize(6);
                    config.setMinimumIdle(1);
                    config.setConnectionTimeout(10_000);
                    config.setIdleTimeout(300_000);
                    config.setMaxLifetime(900_000);
                    config.setPoolName("LibraryLMS-Pool");
                    dataSource = new HikariDataSource(config);
                }
            }
        }
        return dataSource;
    }

    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    public static void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
