package com.bookstore.client;

import javafx.application.Platform;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Bridges background API calls back to the JavaFX application thread. */
public final class Ui {
    private Ui() {
    }

    /** Runs onSuccess or onError on the JavaFX thread once the future completes. */
    public static <T> void run(CompletableFuture<T> future, Consumer<T> onSuccess, Consumer<String> onError) {
        future.whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null) {
                onError.accept(message(error));
            } else {
                onSuccess.accept(result);
            }
        }));
    }

    public static String message(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof ApiException) {
            return cause.getMessage();
        }
        return "Something went wrong: " + (cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName());
    }
}
