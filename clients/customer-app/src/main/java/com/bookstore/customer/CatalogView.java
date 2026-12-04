package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Search the catalog, read reviews, add books to the cart and write reviews. */
final class CatalogView extends BorderPane {
    private final ApiClient api;
    private final Cart cart;

    private final TextField searchField = new TextField();
    private final Button searchButton = new Button("Search");
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label resultCount = new Label();
    private final Label status = new Label();
    private final TableView<Models.Book> table = new TableView<>();

    private final Label detailTitle = new Label("Select a book");
    private final Label detailAuthor = new Label();
    private final Label detailInfo = new Label();
    private final Label detailRating = new Label();
    private final Spinner<Integer> quantity = new Spinner<>(1, 100, 1);
    private final Button addButton = new Button("Add to cart");
    private final ListView<Models.Review> reviews = new ListView<>();
    private final Spinner<Integer> ratingSpinner = new Spinner<>(1, 5, 5);
    private final TextField commentField = new TextField();
    private final Button reviewButton = new Button("Submit review");

    // Late responses must not overwrite newer ones.
    private final AtomicLong searchSeq = new AtomicLong();
    private final AtomicLong detailSeq = new AtomicLong();
    private boolean replacingRow;

    CatalogView(ApiClient api, Cart cart) {
        this.api = api;
        this.cart = cart;

        setTop(buildSearchBar());
        SplitPane split = new SplitPane(buildTable(), buildDetailPanel());
        split.setDividerPositions(0.62);
        setCenter(split);

        status.setPadding(new Insets(6, 14, 6, 14));
        setBottom(status);

        table.getSelectionModel().getSelectedItems().addListener(
                (javafx.collections.ListChangeListener<Models.Book>) change -> onSelectionChanged());
        onSelectionChanged();
        search();
    }

    private HBox buildSearchBar() {
        searchField.setPromptText("Search by title or author");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.setOnAction(e -> search());
        searchButton.getStyleClass().add("primary");
        searchButton.setOnAction(e -> search());
        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        resultCount.getStyleClass().add("muted");

        HBox bar = new HBox(10, searchField, searchButton, busy, resultCount);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 14, 8, 14));
        return bar;
    }

    private TableView<Models.Book> buildTable() {
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("No books match your search."));

        TableColumn<Models.Book, String> title = new TableColumn<>("Title");
        title.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        title.setPrefWidth(260);
        TableColumn<Models.Book, String> author = new TableColumn<>("Author");
        author.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().author()));
        author.setPrefWidth(170);
        TableColumn<Models.Book, String> price = new TableColumn<>("Price");
        price.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().price())));
        price.setStyle("-fx-alignment: CENTER-RIGHT;");
        price.setPrefWidth(80);
        TableColumn<Models.Book, String> stock = new TableColumn<>("In stock");
        stock.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().stock() == 0 ? "Sold out" : String.valueOf(c.getValue().stock())));
        stock.setStyle("-fx-alignment: CENTER-RIGHT;");
        stock.setPrefWidth(80);
        TableColumn<Models.Book, String> rating = new TableColumn<>("Rating");
        rating.setCellValueFactory(c -> new ReadOnlyStringWrapper(ratingText(c.getValue())));
        rating.setPrefWidth(120);

        table.getColumns().addAll(List.of(title, author, price, stock, rating));
        return table;
    }

    private VBox buildDetailPanel() {
        detailTitle.getStyleClass().add("heading");
        detailTitle.setWrapText(true);
        detailAuthor.getStyleClass().add("muted");
        detailRating.getStyleClass().add("muted");

        quantity.setPrefWidth(80);
        addButton.getStyleClass().add("primary");
        addButton.setOnAction(e -> addSelectedToCart());
        HBox addRow = new HBox(10, new Label("Quantity"), quantity, addButton);
        addRow.setAlignment(Pos.CENTER_LEFT);

        reviews.setPlaceholder(new Label("No reviews yet."));
        reviews.setCellFactory(list -> new ListCell<>() {
            {
                setWrapText(true);
                prefWidthProperty().bind(list.widthProperty().subtract(24));
            }

            @Override
            protected void updateItem(Models.Review review, boolean empty) {
                super.updateItem(review, empty);
                if (empty || review == null) {
                    setText(null);
                    return;
                }
                String text = Fmt.stars(review.rating()) + "  " + review.username()
                        + "  ·  " + Fmt.dateTime(review.createdAt());
                setText(review.comment().isBlank() ? text : text + "\n" + review.comment());
            }
        });
        VBox.setVgrow(reviews, Priority.ALWAYS);

        ratingSpinner.setPrefWidth(70);
        commentField.setPromptText("Write a review (optional)");
        HBox.setHgrow(commentField, Priority.ALWAYS);
        reviewButton.setOnAction(e -> submitReview());
        HBox reviewRow = new HBox(8, new Label("Rating"), ratingSpinner, commentField, reviewButton);
        reviewRow.setAlignment(Pos.CENTER_LEFT);

        Label reviewsHeading = new Label("Reviews");
        reviewsHeading.getStyleClass().add("heading");
        Label writeHeading = new Label("Rate this book");
        writeHeading.getStyleClass().add("field-label");

        VBox panel = new VBox(8, detailTitle, detailAuthor, detailInfo, detailRating, addRow,
                new Region(), reviewsHeading, reviews, writeHeading, reviewRow);
        panel.getStyleClass().add("panel");
        panel.setMinWidth(300);
        return panel;
    }

    /** Runs the search currently typed in the box. Also used to refresh stock after an order. */
    void search() {
        long seq = searchSeq.incrementAndGet();
        busy.setVisible(true);
        Ui.run(api.searchBooks(searchField.getText().trim()), books -> {
            if (seq != searchSeq.get()) {
                return;
            }
            busy.setVisible(false);
            ObservableList<Models.Book> items = FXCollections.observableArrayList(books);
            table.setItems(items);
            resultCount.setText(books.size() + (books.size() == 1 ? " book" : " books"));
            showStatus("", false);
        }, error -> {
            if (seq != searchSeq.get()) {
                return;
            }
            busy.setVisible(false);
            showStatus(error, true);
        });
    }

    private void onSelectionChanged() {
        if (replacingRow) {
            return;
        }
        List<Models.Book> selected = table.getSelectionModel().getSelectedItems();
        // The change event fires before getSelectedItem() is updated, so read the list itself.
        Models.Book current = selected.isEmpty() ? null : selected.get(selected.size() - 1);

        boolean anyAvailable = selected.stream().anyMatch(b -> b.stock() > 0);
        addButton.setDisable(!anyAvailable);
        addButton.setText(selected.size() > 1 ? "Add " + selected.size() + " books to cart" : "Add to cart");
        reviewButton.setDisable(current == null);

        if (current == null) {
            detailSeq.incrementAndGet();
            detailTitle.setText("Select a book");
            detailAuthor.setText("");
            detailInfo.setText("");
            detailRating.setText("");
            reviews.getItems().clear();
            return;
        }
        showBook(current);
        long seq = detailSeq.incrementAndGet();
        Ui.run(api.getBook(current.id()), detail -> {
            if (seq != detailSeq.get()) {
                return;
            }
            showBook(detail.book());
            reviews.setItems(FXCollections.observableArrayList(detail.reviews()));
            refreshRow(detail.book());
        }, error -> {
            if (seq == detailSeq.get()) {
                showStatus(error, true);
            }
        });
    }

    private void showBook(Models.Book book) {
        detailTitle.setText(book.title());
        detailAuthor.setText("by " + book.author());
        detailInfo.setText(Fmt.money(book.price()) + "  ·  "
                + (book.stock() == 0 ? "Sold out" : book.stock() + " in stock"));
        detailRating.setText(ratingText(book));
    }

    /** Swaps in fresher data (for example a new average rating) without disturbing the selection. */
    private void refreshRow(Models.Book fresh) {
        ObservableList<Models.Book> items = table.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id().equals(fresh.id())) {
                if (!items.get(i).equals(fresh)) {
                    // Replacing an item drops its selection, so put the selection back afterwards.
                    var selection = table.getSelectionModel();
                    List<Integer> selectedRows = List.copyOf(selection.getSelectedIndices());
                    replacingRow = true;
                    try {
                        items.set(i, fresh);
                        selection.clearSelection();
                        selectedRows.forEach(selection::select);
                    } finally {
                        replacingRow = false;
                    }
                }
                return;
            }
        }
    }

    private void addSelectedToCart() {
        int wanted = quantity.getValue();
        int books = 0;
        for (Models.Book book : List.copyOf(table.getSelectionModel().getSelectedItems())) {
            if (book.stock() > 0 && cart.add(book, wanted) > 0) {
                books++;
            }
        }
        if (books == 0) {
            showStatus("Nothing added: the cart already holds all the copies in stock.", true);
        } else {
            showStatus("Added " + books + (books == 1 ? " book" : " books") + " to your cart.", false);
        }
    }

    private void submitReview() {
        List<Models.Book> selected = table.getSelectionModel().getSelectedItems();
        if (selected.isEmpty()) {
            return;
        }
        Models.Book book = selected.get(selected.size() - 1);
        reviewButton.setDisable(true);
        Ui.run(api.addReview(book.id(), ratingSpinner.getValue(), commentField.getText().trim()), review -> {
            commentField.clear();
            reviewButton.setDisable(false);
            showStatus("Thanks for your review!", false);
            onSelectionChanged();
        }, error -> {
            reviewButton.setDisable(false);
            showStatus(error, true);
        });
    }

    private static String ratingText(Models.Book book) {
        return book.ratingCount() == 0
                ? "No ratings yet"
                : Fmt.stars(book.avgRating()) + String.format(" %.1f (%d)", book.avgRating(), book.ratingCount());
    }

    private void showStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
