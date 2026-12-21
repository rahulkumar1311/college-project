package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.NaiveBayesClassifier;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.ValidationUtil;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Checks the current offer and keeps saved checks scoped to the signed-in account.
 */
public class ScamShieldController {

    // Accept both Indian and international digit grouping, including pasted rupee amounts.
    private static final Pattern AMOUNT = Pattern.compile(
            "(?i)(?:(?:₹|Rs\\.?|INR)\\s*)?(?:\\d+|\\d{1,3}(?:,\\d{3})+|\\d{1,2}(?:,\\d{2})+,\\d{3})(?:\\.\\d{1,2})?");

    @FXML private TextArea messageArea;
    @FXML private TextField orgField;
    @FXML private TextField feeField;
    @FXML private TextField emailField;
    @FXML private TextField salaryField;
    @FXML private Button checkRiskBtn;
    @FXML private Label inputError;

    @FXML private Label riskLevelBadge;
    @FXML private Label riskScoreLabel;
    @FXML private Label mlProbLabel;
    @FXML private ProgressBar riskProgressBar;
    @FXML private VBox reasonsBox;
    @FXML private Label mlInfoLabel;
    @FXML private VBox historyBox;
    private boolean hasResult;

    @FXML
    public void initialize() {
        AnimationUtil.attachButtonFeedback(checkRiskBtn);
        inputError.managedProperty().bind(inputError.visibleProperty());
        for (TextInputControl input : List.of(messageArea, orgField, feeField, emailField, salaryField)) {
            input.textProperty().addListener((observable, previous, current) -> {
                inputError.setVisible(false);
                if (hasResult) resetAssessment();
            });
        }
        resetAssessment();
        populateMlModelInfo();
        loadHistory();
    }

    private void populateMlModelInfo() {
        NaiveBayesClassifier nb = AppContext.scamShield().getClassifier();
        mlInfoLabel.setText(String.format(
                "Naive Bayes (Laplace smoothing + log probabilities) • %s • Split: %d train / %d test • Precision: %.1f%% | Recall: %.1f%% | F1: %.1f%%",
                nb.getDatasetSource(),
                nb.getTrainSize(), nb.getTestSize(),
                nb.getPrecision() * 100, nb.getRecall() * 100, nb.getF1Score() * 100
        ));
    }

    @FXML
    private void loadFakeDemo() {
        messageArea.setText("Congratulations! Guaranteed Google/MNC Internship with Rs 45,000 stipend! " +
                "No interview required. Pay Rs 1,570 registration and training enrolment fee via UPI immediately to confirm your seat.");
        orgField.setText("FastTrack Career Hub");
        feeField.setText("1570");
        emailField.setText("fasttrack.hr99@gmail.com");
        salaryField.setText("45000");
        handleCheckRisk();
    }

    @FXML
    private void loadRealDemo() {
        messageArea.setText("6-week paid Java and GenAI summer internship at BharatTech Labs Patna. " +
                "Technical interview and GitHub review required. Zero registration fee, stipend Rs 12,000/month.");
        orgField.setText("BharatTech Labs");
        feeField.setText("0");
        emailField.setText("careers@bharattechlabs.in");
        salaryField.setText("12000");
        handleCheckRisk();
    }

    @FXML
    private void handleCheckRisk() {
        String text = messageArea.getText();
        if (text == null || text.isBlank()) {
            showError(messageArea, "Paste an offer message or choose an example above.");
            return;
        }
        if (!validAmount(feeField) || !validAmount(salaryField)) return;
        String email = emailField.getText().strip();
        if (!email.isEmpty() && !ValidationUtil.isValidEmail(email)) {
            showError(emailField, "Enter a contact email such as hr@example.com or leave it blank.");
            return;
        }

        inputError.setVisible(false);
        User user = AppContext.auth().getCurrentUser();
        String organization = orgField.getText().strip();
        String fee = feeField.getText();
        String salary = salaryField.getText();
        if (user == null || user.isGuest()) {
            displayResult(AppContext.scamShield().analyze(text, organization, fee, email, salary));
            return;
        }
        try {
            displayResult(AppContext.scamShield().analyzeAndSave(user.getId(), text, organization, fee, email, salary));
        } catch (RuntimeException ex) {
            if (!(ex.getCause() instanceof java.sql.SQLException)) throw ex;
            displayResult(AppContext.scamShield().analyze(text, organization, fee, email, salary));
            inputError.setText("This check could not be saved to your history.");
            inputError.setVisible(true);
            return;
        }
        loadHistory();
    }

    private boolean validAmount(TextField field) {
        String value = field.getText().strip();
        if (value.isEmpty() || AMOUNT.matcher(value).matches()) return true;
        String name = field == feeField ? "fee" : "monthly pay";
        showError(field, "Enter the " + name + " in rupees, such as ₹1,570 or 0, or leave it blank.");
        return false;
    }

    private void showError(TextInputControl field, String message) {
        inputError.setText(message);
        inputError.setVisible(true);
        field.requestFocus();
    }

    private void displayResult(ScamResult result) {
        hasResult = true;
        int score = result.getRiskScore();
        riskScoreLabel.setText(score + " / 100");
        mlProbLabel.setText(String.format("Model estimate · %.1f%% match with scam messages", result.getMlFakeProbability() * 100));

        riskLevelBadge.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-neutral");
        if ("Low".equalsIgnoreCase(result.getRiskLevel())) {
            riskLevelBadge.getStyleClass().add("badge-success");
            riskProgressBar.setStyle("-fx-accent: -jd-good;");
        } else if ("Medium".equalsIgnoreCase(result.getRiskLevel())) {
            riskLevelBadge.getStyleClass().add("badge-warning");
            riskProgressBar.setStyle("-fx-accent: -jd-warn;");
        } else {
            riskLevelBadge.getStyleClass().add("badge-danger");
            riskProgressBar.setStyle("-fx-accent: -jd-danger;");
        }
        riskLevelBadge.setText(result.getRiskLevel().toUpperCase(Locale.ROOT) + " RISK");
        riskProgressBar.setProgress(score / 100.0);

        reasonsBox.getChildren().clear();
        for (String r : result.getReasons()) {
            Label lbl = new Label("• " + r);
            lbl.setWrapText(true);
            lbl.setStyle("-fx-font-size: 13px;");
            reasonsBox.getChildren().add(lbl);
        }
        AnimationUtil.staggerCards(reasonsBox.getChildren());
    }

    private void loadHistory() {
        User user = AppContext.auth().getCurrentUser();
        historyBox.getChildren().clear();
        if (user == null || user.isGuest()) {
            historyBox.getChildren().add(hint("Sign in to save your checks on this device."));
            return;
        }
        List<ScamResult> history;
        try {
            history = AppContext.scamShield().getRecentHistory(user.getId());
        } catch (RuntimeException ex) {
            if (!(ex.getCause() instanceof java.sql.SQLException)) throw ex;
            historyBox.getChildren().add(hint("Your recent checks are unavailable. You can still check an offer."));
            return;
        }
        if (history.isEmpty()) {
            historyBox.getChildren().add(hint("Your last four checks will appear here."));
            return;
        }
        int limit = Math.min(4, history.size());
        for (int i = 0; i < limit; i++) {
            ScamResult r = history.get(i);
            String preview = r.getInputText().strip().replaceAll("\\s+", " ");
            if (preview.length() > 68) preview = preview.substring(0, 68) + "…";
            historyBox.getChildren().add(hint(r.getRiskLevel() + " risk · " + r.getRiskScore() + "/100   " + preview));
        }
    }

    private Label hint(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("card-subtitle");
        return label;
    }

    @FXML
    private void handleClear() {
        messageArea.clear();
        orgField.clear();
        feeField.clear();
        emailField.clear();
        salaryField.clear();
        inputError.setVisible(false);
        messageArea.requestFocus();
    }

    private void resetAssessment() {
        hasResult = false;
        riskScoreLabel.setText("— / 100");
        mlProbLabel.setText("The score combines warning signs and a model estimate.");
        riskLevelBadge.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-neutral");
        riskLevelBadge.getStyleClass().add("badge-neutral");
        riskLevelBadge.setText("READY");
        riskProgressBar.setStyle("");
        riskProgressBar.setProgress(0);
        reasonsBox.getChildren().setAll(hint("Choose Check risk to see which parts of the offer need a closer look."));
    }
}
