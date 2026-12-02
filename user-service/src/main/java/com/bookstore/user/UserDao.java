package com.bookstore.user;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.Optional;

public final class UserDao {
    static final String COLUMNS = "u.id, u.username, u.email, u.password_hash, u.role, u.created_at";

    /** Thrown when the username or email is already taken. */
    public static final class DuplicateException extends Exception {
        DuplicateException(String message) {
            super(message);
        }
    }

    private final Db db;

    public UserDao(Db db) {
        this.db = db;
    }

    static User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getString("created_at"));
    }

    public int create(String username, String email, String passwordHash, String role)
            throws SQLException, DuplicateException {
        String sql = "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, ?)";
        try (Connection c = db.connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setString(4, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            String message = e.getMessage() == null ? "" : e.getMessage();
            throw new DuplicateException(message.contains("users.email")
                    ? "Email already registered"
                    : "Username already taken");
        }
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users u WHERE u.username = ?";
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public boolean managerExists() throws SQLException {
        String sql = "SELECT 1 FROM users WHERE role = 'manager' LIMIT 1";
        try (Connection c = db.connection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next();
        }
    }
}
