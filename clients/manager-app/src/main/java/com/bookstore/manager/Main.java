package com.bookstore.manager;

import com.bookstore.client.ApiClient;
import com.bookstore.client.ServiceUrls;
import com.bookstore.client.Ui;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {
    private ApiClient api;
    private Scene scene;

    @Override
    public void start(Stage stage) {
        api = new ApiClient(ServiceUrls.load());
        api.setOnSessionExpired(() -> Platform.runLater(() -> showLogin("Your session has ended. Please log in again.")));

        scene = new Scene(new LoginView(api, this::showMain, null), 1150, 760);
        scene.getStylesheets().add(getClass().getResource("/bookstore.css").toExternalForm());

        stage.setTitle("Online Bookstore - Manager");
        stage.setMinWidth(950);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.show();
    }

    private void showLogin(String notice) {
        scene.setRoot(new LoginView(api, this::showMain, notice));
    }

    private void showMain() {
        scene.setRoot(new MainView(api, getHostServices()::showDocument, this::logout));
    }

    private void logout() {
        Ui.run(api.logout(), done -> showLogin(null), error -> showLogin(null));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
