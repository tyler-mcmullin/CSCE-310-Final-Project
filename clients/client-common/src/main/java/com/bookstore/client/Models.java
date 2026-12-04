package com.bookstore.client;

import java.util.List;

/** Data shapes returned by the services. Field names match the JSON keys. */
public final class Models {
    private Models() {
    }

    public record LoginResult(String token, int userId, String username, String role) {
    }

    public record Profile(int id, String username, String email, String role, String createdAt) {
    }

    public record Book(String id, String title, String author, double price, int stock,
                       double avgRating, int ratingCount) {
    }

    public record Review(String id, int userId, String username, int rating, String comment, String createdAt) {
    }

    public record BookSearchResponse(int count, List<Book> books) {
    }

    public record BookDetailResponse(Book book, List<Review> reviews) {
    }

    public record OrderItem(String bookId, String title, String author, double price, int quantity,
                            double lineTotal) {
    }

    public record Order(int id, int userId, String username, String email, String status, double total,
                        String createdAt, List<OrderItem> items) {
    }

    public record OrderListResponse(int count, List<Order> orders) {
    }

    /** One line of a new order. Prices are never sent: the server uses the book's real price. */
    public record OrderRequestItem(String bookId, int quantity) {
    }

    public record SalesSummary(int orderCount, double totalRevenue, double paidRevenue, double pendingRevenue) {
    }

    public record BestSeller(String bookId, String title, String author, int copiesSold, double revenue) {
    }

    public record BestSellersResponse(int count, List<BestSeller> books) {
    }
}
