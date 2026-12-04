package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.List;
import java.util.function.Consumer;

/** Review the cart, change quantities and place the order. */
final class CartView extends BorderPane {
    private final ApiClient api;
    private final Cart cart;
    private final Consumer<Models.Order> onOrderPlaced;
    private final Runnable onStockProblem;

    private final TableView<Cart.Line> table = new TableView<>();
    private final Label total = new Label();
    private final Label status = new Label();
    private final Button placeOrder = new Button("Place order");
    private final Button clear = new Button("Clear cart");
    private final ProgressIndicator busy = new ProgressIndicator();

    CartView(ApiClient api, Cart cart, Consumer<Models.Order> onOrderPlaced, Runnable onStockProblem) {
        this.api = api;
        this.cart = cart;
        this.onOrderPlaced = onOrderPlaced;
        this.onStockProblem = onStockProblem;

        table.setItems(cart.lines());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Your cart is empty. Add books from the Catalog tab."));
        table.setFocusTraversable(false);
        table.getColumns().addAll(List.of(titleColumn(), authorColumn(), priceColumn(), quantityColumn(),
                subtotalColumn(), removeColumn()));
        setCenter(table);

        total.getStyleClass().add("heading");
        total.textProperty().bind(Bindings.createStringBinding(
                () -> "Total: " + Fmt.money(cart.total()), cart.lines()));
        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        placeOrder.getStyleClass().add("primary");
        placeOrder.setOnAction(e -> placeOrder());
        placeOrder.disableProperty().bind(Bindings.isEmpty(cart.lines()));
        clear.setOnAction(e -> cart.clear());
        clear.disableProperty().bind(Bindings.isEmpty(cart.lines()));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(12, status, busy, spacer, total, clear, placeOrder);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 14, 12, 14));
        setBottom(bar);
    }

    private TableColumn<Cart.Line, String> titleColumn() {
        TableColumn<Cart.Line, String> col = new TableColumn<>("Title");
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().book().title()));
        col.setPrefWidth(280);
        return col;
    }

    private TableColumn<Cart.Line, String> authorColumn() {
        TableColumn<Cart.Line, String> col = new TableColumn<>("Author");
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().book().author()));
        col.setPrefWidth(180);
        return col;
    }

    private TableColumn<Cart.Line, String> priceColumn() {
        TableColumn<Cart.Line, String> col = new TableColumn<>("Price");
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().book().price())));
        col.setStyle("-fx-alignment: CENTER-RIGHT;");
        col.setPrefWidth(90);
        return col;
    }

    private TableColumn<Cart.Line, Integer> quantityColumn() {
        TableColumn<Cart.Line, Integer> col = new TableColumn<>("Quantity");
        col.setCellValueFactory(c -> c.getValue().quantity().asObject());
        col.setPrefWidth(110);
        col.setCellFactory(column -> new TableCell<>() {
            private final Spinner<Integer> spinner = new Spinner<>();

            {
                spinner.setPrefWidth(90);
            }

            @Override
            protected void updateItem(Integer quantity, boolean empty) {
                super.updateItem(quantity, empty);
                Cart.Line line = getTableRow() == null ? null : getTableRow().getItem();
                if (empty || line == null) {
                    setGraphic(null);
                    return;
                }
                // A fresh factory per update avoids stacking listeners on this reused cell.
                int max = Math.max(1, line.book().stock());
                SpinnerValueFactory.IntegerSpinnerValueFactory factory =
                        new SpinnerValueFactory.IntegerSpinnerValueFactory(1, max, line.quantity().get());
                factory.valueProperty().addListener((obs, old, now) -> {
                    if (now != null) {
                        line.quantity().set(now);
                    }
                });
                spinner.setValueFactory(factory);
                setGraphic(spinner);
            }
        });
        return col;
    }

    private TableColumn<Cart.Line, String> subtotalColumn() {
        TableColumn<Cart.Line, String> col = new TableColumn<>("Amount");
        col.setCellValueFactory(c -> Bindings.createStringBinding(
                () -> Fmt.money(c.getValue().subtotal()), c.getValue().quantity()));
        col.setStyle("-fx-alignment: CENTER-RIGHT;");
        col.setPrefWidth(100);
        return col;
    }

    private TableColumn<Cart.Line, Cart.Line> removeColumn() {
        TableColumn<Cart.Line, Cart.Line> col = new TableColumn<>("");
        col.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        col.setPrefWidth(90);
        col.setSortable(false);
        col.setCellFactory(column -> new TableCell<>() {
            private final Button button = new Button("Remove");

            @Override
            protected void updateItem(Cart.Line line, boolean empty) {
                super.updateItem(line, empty);
                if (empty || line == null) {
                    setGraphic(null);
                    return;
                }
                button.setOnAction(e -> cart.remove(line));
                setGraphic(button);
            }
        });
        return col;
    }

    private void placeOrder() {
        placeOrder.disableProperty().unbind();
        placeOrder.setDisable(true);
        busy.setVisible(true);
        setStatus("", false);
        Ui.run(api.placeOrder(cart.toRequest()), order -> {
            busy.setVisible(false);
            placeOrder.disableProperty().bind(Bindings.isEmpty(cart.lines()));
            cart.clear();
            onOrderPlaced.accept(order);
        }, error -> {
            busy.setVisible(false);
            placeOrder.disableProperty().bind(Bindings.isEmpty(cart.lines()));
            setStatus(error, true);
            onStockProblem.run();
        });
    }

    private void setStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
