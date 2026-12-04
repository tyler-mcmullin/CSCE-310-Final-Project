package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.List;

/** The customer's account details and a summary of their orders. */
final class ProfileView extends VBox {
    private record Data(Models.Profile profile, List<Models.Order> orders) {
    }

    private final ApiClient api;
    private final Label username = value();
    private final Label email = value();
    private final Label since = value();
    private final Label ordersPlaced = value();
    private final Label totalSpent = value();
    private final Label paidOrders = value();
    private final Label pendingOrders = value();
    private final Label status = new Label();

    ProfileView(ApiClient api) {
        this.api = api;
        getStyleClass().add("panel");
        setPadding(new Insets(20));
        setSpacing(16);

        Label accountHeading = new Label("Your account");
        accountHeading.getStyleClass().add("heading");
        Label activityHeading = new Label("Your activity");
        activityHeading.getStyleClass().add("heading");

        GridPane account = grid();
        addRow(account, 0, "Username", username);
        addRow(account, 1, "Email", email);
        addRow(account, 2, "Member since", since);

        GridPane activity = grid();
        addRow(activity, 0, "Orders placed", ordersPlaced);
        addRow(activity, 1, "Total spent", totalSpent);
        addRow(activity, 2, "Paid orders", paidOrders);
        addRow(activity, 3, "Awaiting payment", pendingOrders);

        getChildren().addAll(accountHeading, account, activityHeading, activity, status);
    }

    private static Label value() {
        return new Label("—");
    }

    private static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(8);
        return grid;
    }

    private static void addRow(GridPane grid, int row, String name, Label value) {
        Label label = new Label(name);
        label.getStyleClass().add("muted");
        grid.add(label, 0, row);
        grid.add(value, 1, row);
    }

    /** Reloads the account and order summary. Called whenever the tab is opened. */
    void refresh() {
        Ui.run(api.me().thenCombine(api.myOrders(), Data::new), data -> {
            Models.Profile p = data.profile();
            username.setText(p.username());
            email.setText(p.email());
            since.setText(Fmt.dateTime(p.createdAt() == null ? null : p.createdAt().replace(' ', 'T') + "Z"));

            List<Models.Order> orders = data.orders();
            ordersPlaced.setText(String.valueOf(orders.size()));
            totalSpent.setText(Fmt.money(orders.stream().mapToDouble(Models.Order::total).sum()));
            paidOrders.setText(String.valueOf(orders.stream().filter(o -> "Paid".equals(o.status())).count()));
            pendingOrders.setText(String.valueOf(orders.stream().filter(o -> "Pending".equals(o.status())).count()));
            status.setText("");
        }, error -> {
            status.getStyleClass().add("error");
            status.setText(error);
        });
    }
}
