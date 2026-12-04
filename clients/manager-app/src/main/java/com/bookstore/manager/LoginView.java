package com.bookstore.manager;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Manager login. Manager accounts are created by the system, so there is no sign-up here. */
final class LoginView extends StackPane {
    private final ApiClient api;
    private final Runnable onLoggedIn;

    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final Button submit = new Button("Log in");
    private final Label message = new Label();
    private final ProgressIndicator busy = new ProgressIndicator();

    LoginView(ApiClient api, Runnable onLoggedIn, String notice) {
        this.api = api;
        this.onLoggedIn = onLoggedIn;
        getStyleClass().add("login-root");

        Label title = new Label("Online Bookstore");
        title.getStyleClass().add("app-title");
        Label heading = new Label("Manager sign-in");
        heading.getStyleClass().add("heading");

        username.setPromptText("Username");
        password.setPromptText("Password");
        submit.getStyleClass().add("primary");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(e -> submit());

        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        message.setWrapText(true);
        HBox status = new HBox(8, busy, message);
        status.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, title, heading, field("Username", username), field("Password", password),
                submit, status);
        card.getStyleClass().add("card");
        card.setMaxWidth(380);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
        getChildren().add(card);
        setPadding(new Insets(24));

        if (notice != null) {
            showMessage(notice, false);
        }
    }

    private static VBox field(String labelText, Node input) {
        Label label = new Label(labelText);
        label.getStyleClass().add("field-label");
        return new VBox(4, label, input);
    }

    private void submit() {
        String name = username.getText().trim();
        String pass = password.getText();
        if (name.isEmpty() || pass.isEmpty()) {
            showMessage("Enter a username and password.", true);
            return;
        }
        setBusy(true);
        Ui.run(api.login(name, pass), result -> {
            if (!"manager".equals(result.role())) {
                api.logout();
                setBusy(false);
                showMessage("This app is for managers. Customers should use the customer app.", true);
                return;
            }
            setBusy(false);
            onLoggedIn.run();
        }, error -> {
            setBusy(false);
            showMessage(error, true);
        });
    }

    private void setBusy(boolean isBusy) {
        busy.setVisible(isBusy);
        submit.setDisable(isBusy);
    }

    private void showMessage(String text, boolean isError) {
        message.getStyleClass().removeAll("error", "success");
        message.getStyleClass().add(isError ? "error" : "success");
        message.setText(text);
    }
}
