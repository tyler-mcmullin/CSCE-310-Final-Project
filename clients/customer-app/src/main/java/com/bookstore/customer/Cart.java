package com.bookstore.customer;

import com.bookstore.client.Models;
import javafx.beans.Observable;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.math.BigDecimal;
import java.util.List;

/** The books the customer has chosen but not yet ordered. Lives only in this app. */
final class Cart {
    static final class Line {
        private final Models.Book book;
        private final IntegerProperty quantity;

        Line(Models.Book book, int quantity) {
            this.book = book;
            this.quantity = new SimpleIntegerProperty(quantity);
        }

        Models.Book book() {
            return book;
        }

        IntegerProperty quantity() {
            return quantity;
        }

        BigDecimal subtotal() {
            return BigDecimal.valueOf(book.price()).multiply(BigDecimal.valueOf(quantity.get()));
        }
    }

    // The extractor makes the list fire a change when a quantity changes, so totals stay current.
    private final ObservableList<Line> lines =
            FXCollections.observableArrayList(line -> new Observable[]{line.quantity()});

    ObservableList<Line> lines() {
        return lines;
    }

    /** Adds copies of a book, never going above what is in stock. Returns how many were actually added. */
    int add(Models.Book book, int quantity) {
        for (Line line : lines) {
            if (line.book().id().equals(book.id())) {
                int before = line.quantity().get();
                int after = Math.min(before + quantity, Math.max(book.stock(), 1));
                line.quantity().set(after);
                return after - before;
            }
        }
        int added = Math.min(quantity, book.stock());
        if (added > 0) {
            lines.add(new Line(book, added));
        }
        return added;
    }

    void remove(Line line) {
        lines.remove(line);
    }

    void clear() {
        lines.clear();
    }

    int itemCount() {
        return lines.stream().mapToInt(l -> l.quantity().get()).sum();
    }

    BigDecimal total() {
        return lines.stream().map(Line::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    List<Models.OrderRequestItem> toRequest() {
        return lines.stream()
                .map(l -> new Models.OrderRequestItem(l.book().id(), l.quantity().get()))
                .toList();
    }
}
