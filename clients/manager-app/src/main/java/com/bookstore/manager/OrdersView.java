package com.bookstore.manager;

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
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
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

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** All customer orders: filter them, see the items, update payment status and open bills. */
final class OrdersView extends BorderPane {
    private static final String ALL_STATUSES = "All statuses";

    private final ApiClient api;
    private final BillOpener billOpener;

    private final ComboBox<String> statusFilter =
            new ComboBox<>(FXCollections.observableArrayList(ALL_STATUSES, "Pending", "Paid"));
    private final DatePicker from = new DatePicker();
    private final DatePicker to = new DatePicker();
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label summary = new Label();
    private final Label status = new Label();

    private final TableView<Models.Order> orders = new TableView<>();
    private final TableView<Models.OrderItem> items = new TableView<>();
    private final Label detailHeading = new Label();
    private final Label detailTotal = new Label();
    private final Button markPaid = new Button("Mark as paid");
    private final Button markPending = new Button("Mark as pending");
    private final Button openBill = new Button("Open bill");

    private final AtomicLong loadSeq = new AtomicLong();

    OrdersView(ApiClient api, BillOpener billOpener) {
        this.api = api;
        this.billOpener = billOpener;

        setTop(buildFilterBar());
        SplitPane split = new SplitPane(buildOrdersTable(), buildDetails());
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.55);
        setCenter(split);

        status.setPadding(new Insets(6, 14, 6, 14));
        setBottom(status);
        showDetails(null);
        refresh();
    }

    private VBox buildFilterBar() {
        statusFilter.setValue(ALL_STATUSES);
        from.setPromptText("From");
        to.setPromptText("To");
        from.setPrefWidth(140);
        to.setPrefWidth(140);
        Button apply = new Button("Apply");
        apply.getStyleClass().add("primary");
        apply.setOnAction(e -> refresh());
        Button clear = new Button("Clear filters");
        clear.setOnAction(e -> {
            statusFilter.setValue(ALL_STATUSES);
            from.setValue(null);
            to.setValue(null);
            refresh();
        });
        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        Label dates = new Label("Dates are UTC days, both inclusive");
        dates.getStyleClass().add("muted");

        HBox row = new HBox(10, new Label("Payment"), statusFilter, new Label("From"), from, new Label("To"), to,
                apply, clear, busy);
        row.setAlignment(Pos.CENTER_LEFT);
        summary.getStyleClass().add("muted");
        VBox bar = new VBox(6, row, new HBox(16, summary, dates));
        bar.setPadding(new Insets(12, 14, 8, 14));
        return bar;
    }

    private TableView<Models.Order> buildOrdersTable() {
        orders.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        orders.setPlaceholder(new Label("No orders match these filters."));

        TableColumn<Models.Order, String> id = new TableColumn<>("Order #");
        id.setCellValueFactory(c -> new ReadOnlyStringWrapper("#" + c.getValue().id()));
        id.setPrefWidth(80);
        TableColumn<Models.Order, String> customer = new TableColumn<>("Customer");
        customer.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().username()));
        customer.setPrefWidth(160);
        TableColumn<Models.Order, String> date = new TableColumn<>("Placed");
        date.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.dateTime(c.getValue().createdAt())));
        date.setPrefWidth(190);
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

        orders.getColumns().addAll(List.of(id, customer, date, count, total, state));
        orders.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showDetails(now));
        return orders;
    }

    private VBox buildDetails() {
        detailHeading.getStyleClass().add("heading");
        markPaid.getStyleClass().add("primary");
        markPaid.setOnAction(e -> changeStatus("Paid"));
        markPending.setOnAction(e -> changeStatus("Pending"));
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
        HBox header = new HBox(10, detailHeading, spacer, detailTotal, openBill, markPending, markPaid);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(8, header, items);
        box.getStyleClass().add("panel");
        return box;
    }

    private void showDetails(Models.Order order) {
        boolean none = order == null;
        openBill.setDisable(none);
        markPaid.setDisable(none || "Paid".equals(order.status()));
        markPending.setDisable(none || "Pending".equals(order.status()));
        if (none) {
            detailHeading.setText("Select an order");
            detailTotal.setText("");
            items.getItems().clear();
            return;
        }
        detailHeading.setText("Order #" + order.id() + " · " + order.username() + " (" + order.email() + ")");
        detailTotal.setText("Total " + Fmt.money(order.total()));
        items.setItems(FXCollections.observableArrayList(order.items()));
    }

    /** Reloads the list with the current filters, keeping the selected order if it is still listed. */
    void refresh() {
        Models.Order selected = orders.getSelectionModel().getSelectedItem();
        load(selected == null ? -1 : selected.id(), null);
    }

    private String statusOrNull() {
        String value = statusFilter.getValue();
        return value == null || ALL_STATUSES.equals(value) ? null : value;
    }

    /** Loads the list. A message, if given, is shown once the list has loaded. */
    private void load(int keepId, String message) {
        LocalDate start = from.getValue();
        LocalDate end = to.getValue();
        if (start != null && end != null && start.isAfter(end)) {
            showStatus("The start date is after the end date.", true);
            return;
        }
        long seq = loadSeq.incrementAndGet();
        busy.setVisible(true);
        Ui.run(api.managerOrders(start, end, statusOrNull()), list -> {
            if (seq != loadSeq.get()) {
                return;
            }
            busy.setVisible(false);
            orders.setItems(FXCollections.observableArrayList(list));
            list.stream().filter(o -> o.id() == keepId).findFirst()
                    .ifPresent(o -> orders.getSelectionModel().select(o));
            double sum = list.stream().mapToDouble(Models.Order::total).sum();
            summary.setText(list.size() + (list.size() == 1 ? " order" : " orders") + " · " + Fmt.money(sum));
            showStatus(message == null ? "" : message, false);
        }, error -> {
            if (seq != loadSeq.get()) {
                return;
            }
            busy.setVisible(false);
            showStatus(error, true);
        });
    }

    private void changeStatus(String newStatus) {
        Models.Order order = orders.getSelectionModel().getSelectedItem();
        if (order == null) {
            return;
        }
        markPaid.setDisable(true);
        markPending.setDisable(true);
        Ui.run(api.updateOrderStatus(order.id(), newStatus), updated -> {
            load(updated.id(), "Order #" + updated.id() + " is now " + updated.status() + ".");
        }, error -> {
            showDetails(order);
            showStatus(error, true);
        });
    }

    private void showStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
