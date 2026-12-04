package com.bookstore.customer;

import com.bookstore.client.ApiClient;
import com.bookstore.client.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Log in or create an account. */
final class LoginView extends StackPane {
    private final ApiClient api;
    private final Runnable onLoggedIn;

    private final Label heading = new Label();
    private final TextField username = new TextField();
    private final TextField email = new TextField();
    private final PasswordField password = new PasswordField();
    private final VBox emailBox;
    private final Button submit = new Button();
    private final Hyperlink toggle = new Hyperlink();
    private final Label message = new Label();
    private final ProgressIndicator busy = new ProgressIndicator();
    private boolean registering;

    LoginView(ApiClient api, Runnable onLoggedIn, String notice) {
        this.api = api;
        this.onLoggedIn = onLoggedIn;
        getStyleClass().add("login-root");

        Label title = new Label("Online Bookstore");
        title.getStyleClass().add("app-title");
        heading.getStyleClass().add("heading");

        username.setPromptText("Username");
        email.setPromptText("you@example.com");
        password.setPromptText("Password");
        emailBox = field("Email", email);

        submit.getStyleClass().add("primary");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(e -> submit());
        toggle.setOnAction(e -> {
            setMode(!registering);
            message.setText("");
        });

        busy.setPrefSize(20, 20);
        busy.setVisible(false);
        message.setWrapText(true);
        HBox status = new HBox(8, busy, message);
        status.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, title, heading, field("Username", username), emailBox, field("Password", password),
                submit, status, toggle);
        card.getStyleClass().add("card");
        card.setMaxWidth(380);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
        getChildren().add(card);
        setPadding(new Insets(24));

        setMode(false);
        if (notice != null) {
            showMessage(notice, false);
        }
    }

    private static VBox field(String labelText, javafx.scene.Node input) {
        Label label = new Label(labelText);
        label.getStyleClass().add("field-label");
        return new VBox(4, label, input);
    }

    private void setMode(boolean register) {
        this.registering = register;
        heading.setText(register ? "Create an account" : "Log in");
        submit.setText(register ? "Create account" : "Log in");
        toggle.setText(register ? "Already have an account? Log in" : "New here? Create an account");
        emailBox.setVisible(register);
        emailBox.setManaged(register);
    }

    private void submit() {
        String name = username.getText().trim();
        String pass = password.getText();
        if (name.isEmpty() || pass.isEmpty()) {
            showMessage("Enter a username and password.", true);
            return;
        }
        setBusy(true);
        if (registering) {
            String mail = email.getText().trim();
            if (mail.isEmpty()) {
                setBusy(false);
                showMessage("Enter your email address.", true);
                return;
            }
            Ui.run(api.register(name, mail, pass), ok -> {
                setBusy(false);
                setMode(false);
                password.clear();
                showMessage("Account created. You can log in now.", false);
            }, error -> {
                setBusy(false);
                showMessage(error, true);
            });
        } else {
            Ui.run(api.login(name, pass), result -> {
                if (!"customer".equals(result.role())) {
                    api.logout();
                    setBusy(false);
                    showMessage("This app is for customers. Managers should use the manager app.", true);
                    return;
                }
                setBusy(false);
                onLoggedIn.run();
            }, error -> {
                setBusy(false);
                showMessage(error, true);
            });
        }
    }

    private void setBusy(boolean isBusy) {
        busy.setVisible(isBusy);
        submit.setDisable(isBusy);
        toggle.setDisable(isBusy);
    }

    private void showMessage(String text, boolean isError) {
        message.getStyleClass().removeAll("error", "success");
        message.getStyleClass().add(isError ? "error" : "success");
        message.setText(text);
    }
}
