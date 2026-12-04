package com.bookstore.manager;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** The catalog from the manager's side: find books, edit price and stock, add new titles. */
final class BooksView extends BorderPane {
    private record Form(String title, String author, double price, int stock) {
    }

    private final ApiClient api;

    private final TextField searchField = new TextField();
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label resultCount = new Label();
    private final Label status = new Label();
    private final TableView<Models.Book> table = new TableView<>();

    private final TextField titleField = new TextField();
    private final TextField authorField = new TextField();
    private final TextField priceField = new TextField();
    private final TextField stockField = new TextField();
    private final Label formHeading = new Label();
    private final Label formStatus = new Label();
    private final Button save = new Button("Save changes");
    private final Button addNew = new Button("Add as new book");
    private final Button newBook = new Button("New book");

    private final AtomicLong searchSeq = new AtomicLong();
    private boolean updatingRow;

    BooksView(ApiClient api) {
        this.api = api;

        setTop(buildSearchBar());
        SplitPane split = new SplitPane(buildTable(), buildForm());
        split.setDividerPositions(0.64);
        setCenter(split);

        status.setPadding(new Insets(6, 14, 6, 14));
        setBottom(status);

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (!updatingRow) {
                fillForm(now);
            }
        });
        fillForm(null);
        search();
    }

    private HBox buildSearchBar() {
        searchField.setPromptText("Search by title or author");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.setOnAction(e -> search());
        Button searchButton = new Button("Search");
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
        stock.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().stock())));
        stock.setStyle("-fx-alignment: CENTER-RIGHT;");
        stock.setPrefWidth(80);
        TableColumn<Models.Book, String> rating = new TableColumn<>("Rating");
        rating.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ratingCount() == 0
                ? "—" : String.format("%.1f (%d)", c.getValue().avgRating(), c.getValue().ratingCount())));
        rating.setPrefWidth(90);

        table.getColumns().addAll(List.of(title, author, price, stock, rating));
        return table;
    }

    private VBox buildForm() {
        formHeading.getStyleClass().add("heading");
        titleField.setPromptText("Title");
        authorField.setPromptText("Author");
        priceField.setPromptText("e.g. 24.99");
        stockField.setPromptText("Copies available");

        save.getStyleClass().add("primary");
        save.setOnAction(e -> saveChanges());
        addNew.setOnAction(e -> addBook());
        newBook.setOnAction(e -> {
            table.getSelectionModel().clearSelection();
            titleField.requestFocus();
        });
        HBox buttons = new HBox(8, save, addNew, newBook);
        buttons.setAlignment(Pos.CENTER_LEFT);
        formStatus.setWrapText(true);

        VBox form = new VBox(10, formHeading, field("Title", titleField), field("Author", authorField),
                field("Price (USD)", priceField), field("Copies in stock", stockField), buttons, formStatus);
        form.getStyleClass().add("panel");
        form.setMinWidth(300);
        return form;
    }

    private static VBox field(String caption, Node input) {
        Label label = new Label(caption);
        label.getStyleClass().add("field-label");
        return new VBox(4, label, input);
    }

    /** Fills the form from a book, or clears it for a new one. */
    private void fillForm(Models.Book book) {
        boolean editing = book != null;
        formHeading.setText(editing ? "Edit book" : "New book");
        titleField.setText(editing ? book.title() : "");
        authorField.setText(editing ? book.author() : "");
        priceField.setText(editing ? String.format("%.2f", book.price()) : "");
        stockField.setText(editing ? String.valueOf(book.stock()) : "");
        save.setDisable(!editing);
        setFormStatus("", false);
    }

    void search() {
        long seq = searchSeq.incrementAndGet();
        busy.setVisible(true);
        Ui.run(api.searchBooks(searchField.getText().trim()), books -> {
            if (seq != searchSeq.get()) {
                return;
            }
            busy.setVisible(false);
            table.setItems(FXCollections.observableArrayList(books));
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

    private void saveChanges() {
        Models.Book selected = table.getSelectionModel().getSelectedItem();
        Form form = readForm();
        if (selected == null || form == null) {
            return;
        }
        setBusyForm(true);
        Ui.run(api.updateBook(selected.id(), form.title(), form.author(), form.price(), form.stock()), updated -> {
            setBusyForm(false);
            replaceRow(updated);
            setFormStatus("Saved.", false);
        }, error -> {
            setBusyForm(false);
            setFormStatus(error, true);
        });
    }

    private void addBook() {
        Form form = readForm();
        if (form == null) {
            return;
        }
        setBusyForm(true);
        Ui.run(api.addBook(form.title(), form.author(), form.price(), form.stock()), created -> {
            setBusyForm(false);
            table.getItems().add(0, created);
            table.getSelectionModel().select(0);
            setFormStatus("Added \"" + created.title() + "\".", false);
        }, error -> {
            setBusyForm(false);
            setFormStatus(error, true);
        });
    }

    /** Swaps in the saved version of a book. Replacing an item drops its selection, so select it again. */
    private void replaceRow(Models.Book updated) {
        ObservableList<Models.Book> items = table.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id().equals(updated.id())) {
                updatingRow = true;
                try {
                    items.set(i, updated);
                    table.getSelectionModel().select(i);
                } finally {
                    updatingRow = false;
                }
                return;
            }
        }
    }

    /** The form's values, or null (after showing a message) if something is invalid. */
    private Form readForm() {
        String title = titleField.getText().trim();
        String author = authorField.getText().trim();
        if (title.isEmpty() || author.isEmpty()) {
            setFormStatus("Title and author are required.", true);
            return null;
        }
        if (title.length() > 255 || author.length() > 255) {
            setFormStatus("Title and author can be at most 255 characters.", true);
            return null;
        }
        BigDecimal price;
        try {
            price = new BigDecimal(priceField.getText().trim());
        } catch (NumberFormatException e) {
            setFormStatus("Price must be a number such as 24.99.", true);
            return null;
        }
        if (price.signum() < 0 || price.compareTo(BigDecimal.valueOf(10000)) > 0 || price.scale() > 2) {
            setFormStatus("Price must be between 0 and 10000, with at most 2 decimals.", true);
            return null;
        }
        int stock;
        try {
            stock = Integer.parseInt(stockField.getText().trim());
        } catch (NumberFormatException e) {
            setFormStatus("Copies in stock must be a whole number.", true);
            return null;
        }
        if (stock < 0 || stock > 100000) {
            setFormStatus("Copies in stock must be between 0 and 100000.", true);
            return null;
        }
        return new Form(title, author, price.doubleValue(), stock);
    }

    private void setBusyForm(boolean isBusy) {
        save.setDisable(isBusy || table.getSelectionModel().getSelectedItem() == null);
        addNew.setDisable(isBusy);
        newBook.setDisable(isBusy);
    }

    private void setFormStatus(String text, boolean isError) {
        formStatus.getStyleClass().removeAll("error", "success");
        formStatus.getStyleClass().add(isError ? "error" : "success");
        formStatus.setText(text);
    }

    private void showStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
