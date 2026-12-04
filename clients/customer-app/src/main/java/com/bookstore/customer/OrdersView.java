package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.BillOpener;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** The customer's order history, with the items of the selected order and its bill. */
final class OrdersView extends BorderPane {
    private final ApiClient api;
    private final BillOpener billOpener;

    private final TableView<Models.Order> orders = new TableView<>();
    private final TableView<Models.OrderItem> items = new TableView<>();
    private final Label detailHeading = new Label("Select an order to see its items");
    private final Label detailTotal = new Label();
    private final Button openBill = new Button("Open bill");
    private final Button refresh = new Button("Refresh");
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label status = new Label();
    private int selectAfterLoad = -1;

    OrdersView(ApiClient api, BillOpener billOpener) {
        this.api = api;
        this.billOpener = billOpener;

        Label heading = new Label("Order history");
        heading.getStyleClass().add("heading");
        refresh.setOnAction(e -> refresh());
        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(10, heading, busy, spacer, refresh);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(12, 14, 8, 14));
        setTop(top);

        SplitPane split = new SplitPane(buildOrdersTable(), buildDetails());
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.5);
        setCenter(split);

        status.setPadding(new Insets(6, 14, 6, 14));
        setBottom(status);
        showDetails(null);
    }

    private TableView<Models.Order> buildOrdersTable() {
        orders.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        orders.setPlaceholder(new Label("You haven't placed any orders yet."));

        TableColumn<Models.Order, String> id = new TableColumn<>("Order #");
        id.setCellValueFactory(c -> new ReadOnlyStringWrapper("#" + c.getValue().id()));
        id.setPrefWidth(80);
        TableColumn<Models.Order, String> date = new TableColumn<>("Placed");
        date.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.dateTime(c.getValue().createdAt())));
        date.setPrefWidth(200);
        TableColumn<Models.Order, String> count = new TableColumn<>("Books");
        count.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(
                c.getValue().items().stream().mapToInt(Models.OrderItem::quantity).sum())));
        count.setStyle("-fx-alignment: CENTER-RIGHT;");
        count.setPrefWidth(70);
        TableColumn<Models.Order, String> total = new TableColumn<>("Total");
        total.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().total())));
        total.setStyle("-fx-alignment: CENTER-RIGHT;");
        total.setPrefWidth(110);
        TableColumn<Models.Order, String> state = new TableColumn<>("Payment");
        state.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().status()));
        state.setPrefWidth(100);
        state.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                getStyleClass().removeAll("status-paid", "status-pending");
                if (!empty && value != null) {
                    getStyleClass().add("Paid".equals(value) ? "status-paid" : "status-pending");
                }
            }
        });

        orders.getColumns().addAll(List.of(id, date, count, total, state));
        orders.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showDetails(now));
        return orders;
    }

    private VBox buildDetails() {
        detailHeading.getStyleClass().add("heading");
        openBill.getStyleClass().add("primary");
        openBill.setOnAction(e -> {
            Models.Order order = orders.getSelectionModel().getSelectedItem();
            if (order != null) {
                billOpener.open(order.id(), msg -> showStatus(msg, true));
            }
        });

        items.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        items.setPlaceholder(new Label(""));
        TableColumn<Models.OrderItem, String> title = new TableColumn<>("Title");
        title.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        title.setPrefWidth(280);
        TableColumn<Models.OrderItem, String> author = new TableColumn<>("Author");
        author.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().author()));
        author.setPrefWidth(170);
        TableColumn<Models.OrderItem, String> price = new TableColumn<>("Price");
        price.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().price())));
        price.setStyle("-fx-alignment: CENTER-RIGHT;");
        TableColumn<Models.OrderItem, String> qty = new TableColumn<>("Qty");
        qty.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().quantity())));
        qty.setStyle("-fx-alignment: CENTER-RIGHT;");
        qty.setPrefWidth(60);
        TableColumn<Models.OrderItem, String> amount = new TableColumn<>("Amount");
        amount.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().lineTotal())));
        amount.setStyle("-fx-alignment: CENTER-RIGHT;");
        items.getColumns().addAll(List.of(title, author, price, qty, amount));
        VBox.setVgrow(items, Priority.ALWAYS);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, detailHeading, spacer, detailTotal, openBill);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(8, header, items);
        box.getStyleClass().add("panel");
        return box;
    }

    private void showDetails(Models.Order order) {
        openBill.setDisable(order == null);
        if (order == null) {
            detailHeading.setText("Select an order to see its items");
            detailTotal.setText("");
            items.getItems().clear();
            return;
        }
        detailHeading.setText("Order #" + order.id());
        detailTotal.setText("Total " + Fmt.money(order.total()));
        items.setItems(FXCollections.observableArrayList(order.items()));
    }

    /** Reloads the history. Called whenever the tab is opened. */
    void refresh() {
        busy.setVisible(true);
        Models.Order selected = orders.getSelectionModel().getSelectedItem();
        int keep = selectAfterLoad >= 0 ? selectAfterLoad : (selected == null ? -1 : selected.id());
        selectAfterLoad = -1;
        Ui.run(api.myOrders(), list -> {
            busy.setVisible(false);
            orders.setItems(FXCollections.observableArrayList(list));
            list.stream().filter(o -> o.id() == keep).findFirst()
                    .ifPresent(o -> orders.getSelectionModel().select(o));
            showStatus("", false);
        }, error -> {
            busy.setVisible(false);
            showStatus(error, true);
        });
    }

    /** Reloads and selects the given order, for example right after it was placed. */
    void refreshAndSelect(int orderId) {
        selectAfterLoad = orderId;
        refresh();
    }

    private void showStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
