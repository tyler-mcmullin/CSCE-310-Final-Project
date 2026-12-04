package com.bookstore.manager;

import com.bookstore.client.ApiClient;
import com.bookstore.client.BillOpener;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.function.Consumer;

/** The signed-in manager window: orders, books and reports. */
final class MainView extends BorderPane {
    MainView(ApiClient api, Consumer<String> openUrl, Runnable onLogout) {
        OrdersView orders = new OrdersView(api, new BillOpener(api, openUrl));
        BooksView books = new BooksView(api);
        ReportsView reports = new ReportsView(api);

        Tab ordersTab = new Tab("Orders", orders);
        Tab booksTab = new Tab("Books", books);
        Tab reportsTab = new Tab("Reports", reports);
        TabPane tabs = new TabPane(ordersTab, booksTab, reportsTab);
        tabs.getTabs().forEach(t -> t.setClosable(false));
        // New orders arrive while the manager works, so reload whenever a tab is opened.
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == ordersTab) {
                orders.refresh();
            } else if (now == reportsTab) {
                reports.run();
            } else if (now == booksTab) {
                books.search();
            }
        });

        Label title = new Label("Online Bookstore · Manager");
        title.getStyleClass().add("heading");
        Label who = new Label("Signed in as " + api.session().username());
        Button logout = new Button("Log out");
        logout.setOnAction(e -> onLogout.run());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topBar = new HBox(14, title, spacer, who, logout);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-bar");

        setTop(topBar);
        setCenter(tabs);
    }
}
