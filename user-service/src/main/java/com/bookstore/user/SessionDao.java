package com.bookstore.user;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Active logins. A token is only valid while its session row exists and has not expired. */
public final class SessionDao {
    private final Db db;

    public SessionDao(Db db) {
        this.db = db;
    }

    /** Expiry is computed by the database so all time comparisons use one clock. */
    public void create(String jti, int userId, int lifetimeMinutes) throws SQLException {
        String sql = "INSERT INTO sessions (jti, user_id, expires_at) "
                + "VALUES (?, ?, DATE_ADD(NOW(), INTERVAL ? MINUTE))";
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, jti);
            ps.setInt(2, userId);
            ps.setInt(3, lifetimeMinutes);
            ps.executeUpdate();
        }
    }

    public Optional<User> findActiveUser(String jti) throws SQLException {
        String sql = "SELECT " + UserDao.COLUMNS + " FROM sessions s JOIN users u ON u.id = s.user_id "
                + "WHERE s.jti = ? AND s.expires_at > NOW()";
        try (Connection c = db.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, jti);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(UserDao.map(rs)) : Optional.empty();
            }
        }
    }

    public void delete(String jti) throws SQLException {
        try (Connection c = db.connection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM sessions WHERE jti = ?")) {
            ps.setString(1, jti);
            ps.executeUpdate();
        }
    }

    public int purgeExpired() throws SQLException {
        try (Connection c = db.connection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM sessions WHERE expires_at <= NOW()")) {
            return ps.executeUpdate();
        }
    }
}
