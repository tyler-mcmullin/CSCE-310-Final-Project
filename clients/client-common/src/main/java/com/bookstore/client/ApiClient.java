package com.bookstore.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Talks to the user, book and order services. Every call is asynchronous and returns a
 * CompletableFuture, so no network wait ever happens on the UI thread. Failures complete the
 * future with an {@link ApiException}.
 */
public final class ApiClient {
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Gson gson = new Gson();
    private final ServiceUrls urls;
    private final AtomicReference<Models.LoginResult> session = new AtomicReference<>();
    private volatile Runnable onSessionExpired = () -> { };

    public ApiClient(ServiceUrls urls) {
        this.urls = urls;
    }

    /** Called (on a background thread) when the server rejects the token of a logged-in user. */
    public void setOnSessionExpired(Runnable callback) {
        this.onSessionExpired = callback;
    }

    public Models.LoginResult session() {
        return session.get();
    }

    // ---- user service ----

    public CompletableFuture<Models.LoginResult> login(String username, String password) {
        return request("POST", urls.user(), "/login", Map.of("username", username, "password", password), false, false)
                .thenApply(json -> {
                    Models.LoginResult result = gson.fromJson(json, Models.LoginResult.class);
                    session.set(result);
                    return result;
                });
    }

    public CompletableFuture<Void> register(String username, String email, String password) {
        Map<String, String> body = Map.of("username", username, "email", email, "password", password);
        return request("POST", urls.user(), "/register", body, false, false).thenApply(json -> null);
    }

    /** Ends the session on the server. The local session is cleared even if the call fails. */
    public CompletableFuture<Void> logout() {
        return request("POST", urls.user(), "/logout", null, true, false).handle((json, error) -> {
            session.set(null);
            return null;
        });
    }

    public CompletableFuture<Models.Profile> me() {
        return request("GET", urls.user(), "/me", null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.Profile.class));
    }

    // ---- book service ----

    /** An empty query lists all books. */
    public CompletableFuture<List<Models.Book>> searchBooks(String query) {
        String path = "/books?limit=100&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        return request("GET", urls.book(), path, null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.BookSearchResponse.class).books());
    }

    public CompletableFuture<Models.BookDetailResponse> getBook(String bookId) {
        return request("GET", urls.book(), "/books/" + bookId, null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.BookDetailResponse.class));
    }

    public CompletableFuture<Models.Review> addReview(String bookId, int rating, String comment) {
        Map<String, Object> body = Map.of("rating", rating, "comment", comment);
        return request("POST", urls.book(), "/books/" + bookId + "/reviews", body, true, true)
                .thenApply(json -> gson.fromJson(json, Models.Review.class));
    }

    // ---- order service ----

    public CompletableFuture<Models.Order> placeOrder(List<Models.OrderRequestItem> items) {
        return request("POST", urls.order(), "/orders", Map.of("items", items), true, true)
                .thenApply(json -> gson.fromJson(json, Models.Order.class));
    }

    public CompletableFuture<List<Models.Order>> myOrders() {
        return request("GET", urls.order(), "/orders?limit=200", null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.OrderListResponse.class).orders());
    }

    /** The bill as a printable HTML page. */
    public CompletableFuture<String> getBill(int orderId) {
        return request("GET", urls.order(), "/orders/" + orderId + "/bill", null, true, true);
    }

    // ---- manager functions ----

    public CompletableFuture<Models.Book> addBook(String title, String author, double price, int stock) {
        Map<String, Object> body = Map.of("title", title, "author", author, "price", price, "stock", stock);
        return request("POST", urls.book(), "/books", body, true, true)
                .thenApply(json -> gson.fromJson(json, Models.Book.class));
    }

    public CompletableFuture<Models.Book> updateBook(String bookId, String title, String author, double price,
                                                     int stock) {
        Map<String, Object> body = Map.of("title", title, "author", author, "price", price, "stock", stock);
        return request("PUT", urls.book(), "/books/" + bookId, body, true, true)
                .thenApply(json -> gson.fromJson(json, Models.Book.class));
    }

    /** All orders, newest first. Dates are inclusive UTC days. Any filter may be null. */
    public CompletableFuture<List<Models.Order>> managerOrders(LocalDate from, LocalDate to, String status) {
        return request("GET", urls.order(), "/manager/orders?limit=500" + filters(from, to, status), null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.OrderListResponse.class).orders());
    }

    /** Status is "Pending" or "Paid". */
    public CompletableFuture<Models.Order> updateOrderStatus(int orderId, String status) {
        return request("PUT", urls.order(), "/manager/orders/" + orderId + "/status", Map.of("status", status),
                true, true).thenApply(json -> gson.fromJson(json, Models.Order.class));
    }

    public CompletableFuture<Models.SalesSummary> salesSummary(LocalDate from, LocalDate to, String status) {
        return request("GET", urls.order(), "/manager/reports/summary?x=1" + filters(from, to, status), null,
                true, true).thenApply(json -> gson.fromJson(json, Models.SalesSummary.class));
    }

    public CompletableFuture<List<Models.BestSeller>> bestSellers(LocalDate from, LocalDate to, String status,
                                                                  int limit) {
        String path = "/manager/reports/best-sellers?limit=" + limit + filters(from, to, status);
        return request("GET", urls.order(), path, null, true, true)
                .thenApply(json -> gson.fromJson(json, Models.BestSellersResponse.class).books());
    }

    private static String filters(LocalDate from, LocalDate to, String status) {
        StringBuilder sb = new StringBuilder();
        if (from != null) {
            sb.append("&from=").append(from);
        }
        if (to != null) {
            sb.append("&to=").append(to);
        }
        if (status != null) {
            sb.append("&status=").append(URLEncoder.encode(status, StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    // ---- plumbing ----

    private CompletableFuture<String> request(String method, String baseUrl, String path, Object body,
                                              boolean authenticated, boolean signalExpiry) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(REQUEST_TIMEOUT);
        if (body != null) {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(gson.toJson(body)));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        Models.LoginResult current = session.get();
        if (authenticated && current != null) {
            builder.header("Authorization", "Bearer " + current.token());
        }

        return http.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> {
                    if (error != null) {
                        throw new ApiException(0, "Cannot reach the server. Check that the services are running.");
                    }
                    int status = response.statusCode();
                    if (status >= 400) {
                        // getAndSet makes sure only the first of several simultaneous 401s reports the expiry.
                        if (status == 401 && signalExpiry && session.getAndSet(null) != null) {
                            onSessionExpired.run();
                        }
                        throw new ApiException(status, errorMessage(response.body(), status));
                    }
                    return response.body();
                });
    }

    private static String errorMessage(String body, int status) {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            if (json.has("error")) {
                return json.get("error").getAsString();
            }
        } catch (JsonParseException | IllegalStateException e) {
            // not a JSON error body; fall through to the generic message
        }
        return "Request failed (HTTP " + status + ")";
    }
}
