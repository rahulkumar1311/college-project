package com.rahul.jodaan.controller;

import com.rahul.jodaan.MainApp;
import com.rahul.jodaan.model.Achievement;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.DateFormatter;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Proof portfolio timeline, verification and NAAC/NBA evidence export. */
public class PortfolioController {

    @FXML private Label intro;
    @FXML private Button signIn;
    @FXML private FlowPane columns;
    @FXML private VBox leftColumn;
    @FXML private VBox form;
    @FXML private TextField titleField;
    @FXML private ComboBox<String> typeCombo;
    @FXML private TextField orgField;
    @FXML private DatePicker datePicker;
    @FXML private TextField proofField;
    @FXML private Label formFeedback;
    @FXML private Label timelineTitle;
    @FXML private VBox timelineBox;
    @FXML private VBox summaryCard;
    @FXML private Button personalSummary;
    @FXML private Button collegeSummary;
    @FXML private TextArea summaryArea;
    @FXML private Label exportFeedback;
    private boolean showingCollege;

    @FXML
    public void initialize() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest()) {
            intro.setText("Sign in to add achievements and export your portfolio.");
            columns.setVisible(false);
            columns.setManaged(false);
            signIn.setVisible(true);
            signIn.setManaged(true);
            return;
        }
        columns.widthProperty().addListener((observable, oldWidth, newWidth) -> resizeColumns(newWidth.doubleValue()));
        resizeColumns(950);
        if (AppContext.auth().isAdmin()) {
            intro.setText("Review student submissions and export the NAAC/NBA evidence summary.");
            form.setManaged(false);
            form.setVisible(false);
            personalSummary.setVisible(false);
            personalSummary.setManaged(false);
            showingCollege = true;
        }

        typeCombo.getItems().setAll("Hackathon", "Project", "Internship", "Coding", "Certificate", "Workshop");
        typeCombo.getSelectionModel().selectFirst();
        datePicker.setValue(LocalDate.now());
        datePicker.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date == null || date.isAfter(LocalDate.now()));
            }
        });
        loadTimeline();
        refreshSummary();
    }

    private void resizeColumns(double width) {
        boolean stack = width < 860;
        double available = Math.floor(width - columns.getHgap());
        double left = Math.floor(available * 0.55);
        leftColumn.setPrefWidth(stack ? width : left);
        summaryCard.setPrefWidth(stack ? width : available - left);
    }

    @FXML
    private void handleSignIn() {
        AppContext.auth().logout();
        MainApp.showLoginScreen();
    }

    private void loadTimeline() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest()) return;
        boolean admin = AppContext.auth().isAdmin();
        List<Achievement> records = admin ? AppContext.portfolio().getAllAchievements()
                : AppContext.portfolio().getAchievementsForUser(user.getId());

        timelineTitle.setText((admin ? "Student submissions" : "Proof timeline") + " (" + records.size() + ")");
        timelineBox.getChildren().clear();
        if (records.isEmpty()) {
            Label empty = new Label("No achievements yet.");
            empty.getStyleClass().add("card-subtitle");
            timelineBox.getChildren().add(empty);
        }
        for (Achievement achievement : records) timelineBox.getChildren().add(buildAchievementCard(achievement, admin));
    }

    private HBox buildAchievementCard(Achievement a, boolean admin) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("soft-box");

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);
        info.setMinWidth(0);
        Label title = new Label(a.getTitle());
        title.setWrapText(true);
        title.getStyleClass().add("body-text");
        Label meta = new Label((admin ? a.getUserName() + " • " + a.getBranch() + "\n" : "")
                + a.getType() + " • " + a.getOrganization() + " • " + DateFormatter.formatDisplay(a.getAchievementDate())
                + (a.getProofUrl() != null && !a.getProofUrl().isBlank() ? "\nProof • " + a.getProofUrl() : ""));
        meta.setWrapText(true);
        meta.getStyleClass().add("card-subtitle");
        info.getChildren().addAll(title, meta);

        Label status = new Label(a.isVerified() ? "Verified" : "Pending");
        status.getStyleClass().add(a.isVerified() ? "badge-success" : "badge-warning");
        VBox actions = new VBox(8, status);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMinWidth(Region.USE_PREF_SIZE);
        if (admin) {
            Button verify = new Button(a.isVerified() ? "Undo verification" : "Verify");
            verify.getStyleClass().add("compact-secondary-button");
            verify.setOnAction(e -> {
                if (!AppContext.auth().isAdmin()) return;
                try {
                    AppContext.portfolio().setVerified(a.getId(), !a.isVerified());
                } catch (RuntimeException ex) {
                    feedback(status, "Update failed", true);
                    return;
                }
                loadTimeline();
                refreshSummary();
            });
            actions.getChildren().add(verify);
        }
        row.getChildren().addAll(info, actions);
        return row;
    }

    private void feedback(Label label, String message, boolean error) {
        label.setText(message);
        label.getStyleClass().setAll("label", error ? "badge-danger" : "badge-success");
        label.setVisible(true);
        label.setManaged(true);
    }

    @FXML
    private void handleAddAchievement() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest() || AppContext.auth().isAdmin()) return;
        if (titleField.getText().isBlank() || orgField.getText().isBlank()) {
            feedback(formFeedback, "Enter a title and an organization or event.", true);
            (titleField.getText().isBlank() ? titleField : orgField).requestFocus();
            return;
        }
        LocalDate date = datePicker.getValue();
        if (date == null || date.isAfter(LocalDate.now())) {
            feedback(formFeedback, "Choose today or an earlier date.", true);
            datePicker.requestFocus();
            return;
        }
        Achievement a = new Achievement();
        a.setUserId(user.getId());
        a.setTitle(titleField.getText().trim());
        a.setType(typeCombo.getValue());
        a.setOrganization(orgField.getText().trim());
        a.setAchievementDate(date.toString());
        a.setProofUrl(proofField.getText().trim());
        a.setVerified(false);
        try {
            AppContext.portfolio().addAchievement(a);
        } catch (RuntimeException ex) {
            feedback(formFeedback, "Could not save this achievement. Please try again.", true);
            return;
        }
        titleField.clear();
        orgField.clear();
        proofField.clear();
        datePicker.setValue(LocalDate.now());
        feedback(formFeedback, "Achievement added. Awaiting verification.", false);
        loadTimeline();
        refreshSummary();
    }

    @FXML
    private void handleGenerateStudentSummary() {
        showingCollege = false;
        refreshSummary();
    }

    @FXML
    private void handleGenerateCollegeSummary() {
        showingCollege = true;
        refreshSummary();
    }

    private void refreshSummary() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest()) return;
        exportFeedback.setVisible(false);
        exportFeedback.setManaged(false);
        Button selected = showingCollege ? collegeSummary : personalSummary;
        Button other = showingCollege ? personalSummary : collegeSummary;
        selected.getStyleClass().setAll("button", "goal-chip", "goal-chip-active");
        other.getStyleClass().setAll("button", "goal-chip");
        if (showingCollege) {
            summaryArea.setText(AppContext.portfolio().generateCollegeEvidenceSummary());
        } else {
            List<Achievement> list = AppContext.portfolio().getAchievementsForUser(user.getId());
            summaryArea.setText(AppContext.portfolio().generateStudentPortfolioSummary(AppContext.auth().getCurrentProfile(), list));
        }
        summaryArea.positionCaret(0);
    }

    @FXML
    private void handleExportTxt() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Jodaan summary");
        chooser.setInitialFileName(showingCollege ? "jodaan_college_evidence.txt" : "jodaan_portfolio_summary.txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text files", "*.txt"));
        File file = chooser.showSaveDialog(summaryArea.getScene().getWindow());
        if (file == null) return;
        try {
            AppContext.portfolio().exportSummaryToFile(file.toPath(), summaryArea.getText());
            feedback(exportFeedback, "Exported " + file.getName(), false);
        } catch (IOException e) {
            feedback(exportFeedback, "Could not export the summary. Choose another location and try again.", true);
        }
    }
}
