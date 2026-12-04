package com.bookstore.manager;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Fmt;
import com.bookstore.client.Models;
import com.bookstore.client.Ui;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Sales summary and best-selling books for a period. */
final class ReportsView extends BorderPane {
    private record Report(Models.SalesSummary summary, List<Models.BestSeller> bestSellers) {
    }

    private static final String ALL_TIME = "All time";
    private static final String TODAY = "Today";
    private static final String LAST_7 = "Last 7 days";
    private static final String LAST_30 = "Last 30 days";
    private static final String THIS_MONTH = "This month";
    private static final String CUSTOM = "Custom range";
    private static final String ALL_ORDERS = "All orders";
    private static final int TOP_BOOKS = 10;

    private final ApiClient api;

    private final ComboBox<String> preset = new ComboBox<>(
            FXCollections.observableArrayList(ALL_TIME, TODAY, LAST_7, LAST_30, THIS_MONTH, CUSTOM));
    private final DatePicker from = new DatePicker();
    private final DatePicker to = new DatePicker();
    private final ComboBox<String> paymentFilter =
            new ComboBox<>(FXCollections.observableArrayList(ALL_ORDERS, "Pending", "Paid"));
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Label status = new Label();

    private final Label orderCount = statValue();
    private final Label totalRevenue = statValue();
    private final Label paidRevenue = statValue();
    private final Label pendingRevenue = statValue();

    private final TableView<Models.BestSeller> table = new TableView<>();
    private final BarChart<Number, String> chart;

    private final AtomicLong runSeq = new AtomicLong();
    private boolean applyingPreset;

    ReportsView(ApiClient api) {
        this.api = api;

        NumberAxis copies = new NumberAxis();
        copies.setLabel("Copies sold");
        copies.setMinorTickVisible(false);
        chart = new BarChart<>(copies, new CategoryAxis());
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setTitle("Best sellers");

        setTop(buildControls());
        SplitPane split = new SplitPane(buildTable(), chart);
        split.setDividerPositions(0.5);
        VBox center = new VBox(12, buildTiles(), split);
        center.setPadding(new Insets(0, 14, 0, 14));
        VBox.setVgrow(split, Priority.ALWAYS);
        setCenter(center);

        status.setPadding(new Insets(6, 14, 6, 14));
        setBottom(status);

        preset.setValue(ALL_TIME);
        paymentFilter.setValue(ALL_ORDERS);
        run();
    }

    private static Label statValue() {
        Label label = new Label("—");
        label.getStyleClass().add("stat-value");
        return label;
    }

    private VBox buildControls() {
        preset.setOnAction(e -> applyPreset());
        from.setPrefWidth(140);
        to.setPrefWidth(140);
        from.valueProperty().addListener((obs, old, now) -> markCustom());
        to.valueProperty().addListener((obs, old, now) -> markCustom());
        Button runButton = new Button("Run report");
        runButton.getStyleClass().add("primary");
        runButton.setOnAction(e -> run());
        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        Label note = new Label("Dates are UTC days, both inclusive");
        note.getStyleClass().add("muted");

        HBox row = new HBox(10, new Label("Period"), preset, new Label("From"), from, new Label("To"), to,
                new Label("Payment"), paymentFilter, runButton, busy);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(6, row, note);
        box.setPadding(new Insets(12, 14, 12, 14));
        return box;
    }

    private HBox buildTiles() {
        HBox tiles = new HBox(12,
                tile("Orders", orderCount), tile("Total sales", totalRevenue),
                tile("Paid", paidRevenue), tile("Awaiting payment", pendingRevenue));
        tiles.getChildren().forEach(t -> HBox.setHgrow(t, Priority.ALWAYS));
        return tiles;
    }

    private static VBox tile(String caption, Label value) {
        Label label = new Label(caption);
        label.getStyleClass().add("muted");
        VBox card = new VBox(2, label, value);
        card.getStyleClass().add("stat-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private TableView<Models.BestSeller> buildTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("No sales in this period."));

        TableColumn<Models.BestSeller, String> rank = new TableColumn<>("#");
        rank.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(table.getItems().indexOf(c.getValue()) + 1)));
        rank.setPrefWidth(40);
        rank.setSortable(false);
        TableColumn<Models.BestSeller, String> title = new TableColumn<>("Title");
        title.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        title.setPrefWidth(240);
        TableColumn<Models.BestSeller, String> author = new TableColumn<>("Author");
        author.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().author()));
        author.setPrefWidth(150);
        TableColumn<Models.BestSeller, String> sold = new TableColumn<>("Copies sold");
        sold.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().copiesSold())));
        sold.setStyle("-fx-alignment: CENTER-RIGHT;");
        sold.setPrefWidth(90);
        TableColumn<Models.BestSeller, String> revenue = new TableColumn<>("Revenue");
        revenue.setCellValueFactory(c -> new ReadOnlyStringWrapper(Fmt.money(c.getValue().revenue())));
        revenue.setStyle("-fx-alignment: CENTER-RIGHT;");
        revenue.setPrefWidth(100);

        table.getColumns().addAll(List.of(rank, title, author, sold, revenue));
        return table;
    }

    private void applyPreset() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate start = null;
        LocalDate end = null;
        switch (preset.getValue()) {
            case TODAY -> { start = today; end = today; }
            case LAST_7 -> { start = today.minusDays(6); end = today; }
            case LAST_30 -> { start = today.minusDays(29); end = today; }
            case THIS_MONTH -> { start = today.withDayOfMonth(1); end = today; }
            case ALL_TIME -> { }
            default -> { return; } // Custom range: leave the dates as they are
        }
        applyingPreset = true;
        try {
            from.setValue(start);
            to.setValue(end);
        } finally {
            applyingPreset = false;
        }
        run();
    }

    private void markCustom() {
        if (!applyingPreset) {
            preset.setValue(CUSTOM);
        }
    }

    private String statusOrNull() {
        String value = paymentFilter.getValue();
        return value == null || ALL_ORDERS.equals(value) ? null : value;
    }

    /** Runs the report for the chosen period. Called when the tab is opened and when the filters change. */
    void run() {
        LocalDate start = from.getValue();
        LocalDate end = to.getValue();
        if (start != null && end != null && start.isAfter(end)) {
            showStatus("The start date is after the end date.", true);
            return;
        }
        long seq = runSeq.incrementAndGet();
        busy.setVisible(true);
        String payment = statusOrNull();
        Ui.run(api.salesSummary(start, end, payment)
                        .thenCombine(api.bestSellers(start, end, payment, TOP_BOOKS), Report::new),
                report -> {
                    if (seq != runSeq.get()) {
                        return;
                    }
                    busy.setVisible(false);
                    show(report);
                    showStatus("", false);
                }, error -> {
                    if (seq != runSeq.get()) {
                        return;
                    }
                    busy.setVisible(false);
                    showStatus(error, true);
                });
    }

    private void show(Report report) {
        Models.SalesSummary s = report.summary();
        orderCount.setText(String.valueOf(s.orderCount()));
        totalRevenue.setText(Fmt.money(s.totalRevenue()));
        paidRevenue.setText(Fmt.money(s.paidRevenue()));
        pendingRevenue.setText(Fmt.money(s.pendingRevenue()));

        table.setItems(FXCollections.observableArrayList(report.bestSellers()));

        // A horizontal bar chart lists its first category at the bottom, so add the books in reverse.
        XYChart.Series<Number, String> series = new XYChart.Series<>();
        List<Models.BestSeller> books = report.bestSellers();
        for (int i = books.size() - 1; i >= 0; i--) {
            Models.BestSeller book = books.get(i);
            String name = book.title().length() > 28 ? book.title().substring(0, 27) + "…" : book.title();
            series.getData().add(new XYChart.Data<>(book.copiesSold(), (i + 1) + ". " + name));
        }
        chart.getData().setAll(List.of(series));
    }

    private void showStatus(String text, boolean isError) {
        status.getStyleClass().removeAll("error", "success");
        status.getStyleClass().add(isError ? "error" : "success");
        status.setText(text);
    }
}
