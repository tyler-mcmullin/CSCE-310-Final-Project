package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.BillOpener;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.function.Consumer;

/** The signed-in window: catalog, cart, orders and profile. */
final class MainView extends BorderPane {
    private final BillOpener billOpener;
    private final TabPane tabs = new TabPane();
    private final CatalogView catalog;
    private final OrdersView orders;
    private final ProfileView profile;
    private final Tab ordersTab;
    private final Tab profileTab;

    MainView(ApiClient api, Consumer<String> openUrl, Runnable onLogout) {
        this.billOpener = new BillOpener(api, openUrl);
        Cart cart = new Cart();

        catalog = new CatalogView(api, cart);
        CartView cartView = new CartView(api, cart, this::orderPlaced, catalog::search);
        orders = new OrdersView(api, billOpener);
        profile = new ProfileView(api);

        Tab catalogTab = new Tab("Catalog", catalog);
        Tab cartTab = new Tab(null, cartView);
        Label cartLabel = new Label();
        cartLabel.textProperty().bind(Bindings.createStringBinding(
                () -> "Cart (" + cart.itemCount() + ")", cart.lines()));
        cartTab.setGraphic(cartLabel);
        ordersTab = new Tab("My orders", orders);
        profileTab = new Tab("Profile", profile);
        tabs.getTabs().addAll(catalogTab, cartTab, ordersTab, profileTab);
        tabs.getTabs().forEach(t -> t.setClosable(false));
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == ordersTab) {
                orders.refresh();
            } else if (now == profileTab) {
                profile.refresh();
            }
        });

        Label title = new Label("Online Bookstore");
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

    private void orderPlaced(Models.Order order) {
        catalog.search(); // stock has changed
        orders.refreshAndSelect(order.id());

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Order placed");
        alert.setHeaderText("Order #" + order.id() + " placed");
        alert.setContentText("Total: " + Fmt.money(order.total()) + "\nPayment status: " + order.status()
                + "\n\nYour bill has been generated.");
        ButtonType open = new ButtonType("Open bill");
        alert.getButtonTypes().setAll(open, ButtonType.OK);
        alert.initOwner(getScene().getWindow());

        tabs.getSelectionModel().select(ordersTab);
        alert.showAndWait().filter(button -> button == open).ifPresent(button ->
                billOpener.open(order.id(), message -> {
                    Alert error = new Alert(Alert.AlertType.ERROR, message);
                    error.initOwner(getScene().getWindow());
                    error.show();
                }));
    }
}
