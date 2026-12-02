package com.bookstore.user;

import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class Main {
    private static final int MIN_SECRET_LENGTH = 32;

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Config config = Config.load();

        String secret = config.require("JWT_SECRET");
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_LENGTH + " characters");
        }
        int expiryMinutes = config.getInt("JWT_EXPIRY_MINUTES", 1440);

        Db db = new Db(config);
        UserDao users = new UserDao(db);
        SessionDao sessions = new SessionDao(db);
        TokenService tokens = new TokenService(secret, expiryMinutes);
        Auth auth = new Auth(tokens, sessions);

        ensureManager(config, users);
        startSessionCleaner(sessions);

        String host = config.get("USER_SERVICE_HOST", "127.0.0.1");
        int port = config.getInt("USER_SERVICE_PORT", 8081);
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/", ex -> {
            Http.send(ex, 404, Map.of("error", "Not found"));
            ex.close();
        });
        server.createContext("/register", new RegisterHandler(users));
        server.createContext("/login", new LoginHandler(users, sessions, tokens, expiryMinutes));
        server.createContext("/logout", new LogoutHandler(auth, sessions));
        server.createContext("/validate", new ValidateHandler(auth));
        server.createContext("/me", new MeHandler(auth));
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(1);
            db.close();
        }));
        System.out.println("User service listening on http://" + host + ":" + port);
    }

    /** Creates the manager account from MANAGER_* settings if no manager exists yet. */
    private static void ensureManager(Config config, UserDao users) throws Exception {
        if (users.managerExists()) {
            return;
        }
        String username = config.get("MANAGER_USERNAME", null);
        String email = config.get("MANAGER_EMAIL", null);
        String password = config.get("MANAGER_PASSWORD", null);
        if (username == null || email == null || password == null) {
            System.err.println("WARNING: no manager account exists and MANAGER_USERNAME, MANAGER_EMAIL "
                    + "and MANAGER_PASSWORD are not all set, so none was created.");
            return;
        }
        try {
            Validation.username(username);
            Validation.email(email);
            Validation.password(password);
        } catch (ApiException e) {
            throw new IllegalStateException("Invalid manager settings: " + e.getMessage(), e);
        }
        users.create(username, email, PasswordHasher.hash(password), "manager");
        System.out.println("Created manager account '" + username + "'");
    }

    private static void startSessionCleaner(SessionDao sessions) {
        ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "session-cleaner");
            t.setDaemon(true);
            return t;
        });
        cleaner.scheduleAtFixedRate(() -> {
            try {
                sessions.purgeExpired();
            } catch (Exception e) {
                System.err.println("Session cleanup failed: " + e.getMessage());
            }
        }, 0, 1, TimeUnit.HOURS);
    }
}
