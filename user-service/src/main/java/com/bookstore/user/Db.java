package com.bookstore.user;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

// Creates MySQL connection pool
public final class Db {
    private final HikariDataSource dataSource;

    public Db(Config config) {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl("jdbc:mysql://%s:%s/%s?allowPublicKeyRetrieval=true&serverTimezone=UTC".formatted(
                config.get("MYSQL_HOST", "127.0.0.1"),
                config.get("MYSQL_PORT", "3307"),
                config.get("MYSQL_DATABASE", "bookstore")));
        hc.setUsername(config.require("MYSQL_USER"));
        hc.setPassword(config.require("MYSQL_PASSWORD"));
        hc.setMaximumPoolSize(10);
        this.dataSource = new HikariDataSource(hc);
    }

    public Connection connection() throws SQLException {
        return dataSource.getConnection();
    }

    public void close() {
        dataSource.close();
    }
}
