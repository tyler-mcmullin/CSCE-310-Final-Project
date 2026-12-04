package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Downloads an order's bill and opens it in the system browser, from where it can be printed. */
final class BillOpener {
    private final ApiClient api;
    private final Consumer<String> openUrl;

    BillOpener(ApiClient api, Consumer<String> openUrl) {
        this.api = api;
        this.openUrl = openUrl;
    }

    void open(int orderId, Consumer<String> onError) {
        Ui.run(api.getBill(orderId), html -> {
            try {
                Path file = Files.createTempFile("bookstore-bill-" + orderId + "-", ".html");
                Files.writeString(file, html, StandardCharsets.UTF_8);
                file.toFile().deleteOnExit();
                openUrl.accept(file.toUri().toString());
            } catch (IOException e) {
                onError.accept("Could not open the bill: " + e.getMessage());
            }
        }, onError);
    }
}
