package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.AuditLogEntry;
import com.rahul.jodaan.model.MentorApprovalRequest;
import com.rahul.jodaan.model.MentorReview;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.Chart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** College analytics and campus account management for the signed-in administrator. */
public class AdminController {

    @FXML private ScrollPane adminScroll;
    @FXML private VBox insightsBox;
    @FXML private BarChart<Number, String> skillsBarChart;
    @FXML private PieChart typesPieChart;
    @FXML private BarChart<Number, String> branchBarChart;
    @FXML private LineChart<String, Number> applicationsLineChart;
    @FXML private BarChart<Number, String> sourceBarChart;
    @FXML private BarChart<Number, String> featureImportanceChart;
    @FXML private Label adminOpStatus;
    @FXML private Button importRosterBtn;
    @FXML private TextField studentFilter;
    @FXML private VBox mentorApprovalsBox;
    @FXML private VBox studentsControlBox;
    @FXML private VBox paymentsOverviewBox;
    @FXML private VBox reviewModerationBox;
    @FXML private VBox auditLogBox;

    private List<User> students = List.of();

    @FXML
    public void initialize() {
        User admin = currentAdmin();
        if (admin == null) return;

        adminOpStatus.setText("Student rosters will be imported for " + admin.getCollegeName() + ".");
        studentFilter.textProperty().addListener((property, oldText, newText) -> renderStudents());
        loadInsights();
        loadBarChart(skillsBarChart, AppContext.analytics().getMostDemandedSkills());
        loadBarChart(branchBarChart, AppContext.analytics().getMentorDemandByBranch());
        loadBarChart(sourceBarChart, AppContext.sources().countImportedBySource());
        loadTypesPieChart();
        loadApplicationsLineChart();
        loadFeatureImportanceChart();
        loadTrustGateOperations();
    }

    private User currentAdmin() {
        User user = AppContext.auth().getCurrentUser();
        try {
            AppContext.trustGate().requireAdmin(user);
        } catch (SecurityException denied) {
            adminScroll.setContent(label("Sign in as a college administrator to view this page.", "soft-box", "body-text"));
            return null;
        }
        return user;
    }

    @FXML
    private void showOperations() {
        adminScroll.setVvalue(adminScroll.getVmax());
        importRosterBtn.requestFocus();
    }

    private void loadInsights() {
        for (String insight : AppContext.analytics().generateEcosystemGapInsights()) {
            insightsBox.getChildren().add(label("•  " + insight, "body-text"));
        }
        int duplicates = AppContext.sources().countDuplicateSnapshots();
        if (duplicates > 0) {
            insightsBox.getChildren().add(label("Duplicate listings merged across sources   " + duplicates, "card-subtitle"));
        }
    }

    private void loadBarChart(BarChart<Number, String> chart, Map<String, ? extends Number> data) {
        if (data.isEmpty()) {
            showEmptyChart(chart);
            return;
        }
        XYChart.Series<Number, String> series = new XYChart.Series<>();
        data.forEach((category, count) -> series.getData().add(new XYChart.Data<>(count, category)));
        chart.setPrefHeight(Math.max(280, data.size() * 28 + 64));
        chart.getData().add(series);
    }

    private void loadTypesPieChart() {
        AppContext.analytics().getOpportunityTypesDistribution().forEach((type, count) ->
                typesPieChart.getData().add(new PieChart.Data(type + " (" + count + ")", count)));
        if (typesPieChart.getData().isEmpty()) showEmptyChart(typesPieChart);
    }

    private void loadApplicationsLineChart() {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        AppContext.analytics().getApplicationsOverTime().forEach((date, count) ->
                series.getData().add(new XYChart.Data<>(date, count)));
        if (series.getData().isEmpty()) showEmptyChart(applicationsLineChart);
        else applicationsLineChart.getData().add(series);
    }

    private void loadFeatureImportanceChart() {
        Map<String, Double> factors = new LinkedHashMap<>();
        AppContext.avsarRank().getRandomForestMetrics().getFeatureImportances().entrySet().stream()
                .limit(6).forEach(e -> factors.put(e.getKey().replace('_', ' '), Math.round(e.getValue() * 1000.0) / 10.0));
        loadBarChart(featureImportanceChart, factors);
    }

    private void showEmptyChart(Chart chart) {
        VBox card = (VBox) chart.getParent();
        Label empty = label("No data yet", "muted-text");
        empty.setAlignment(Pos.CENTER);
        empty.setPrefHeight(chart.getPrefHeight());
        card.getChildren().set(card.getChildren().indexOf(chart), empty);
    }

    private void loadTrustGateOperations() {
        if (currentAdmin() == null) return;
        mentorApprovalsBox.getChildren().clear();
        for (MentorApprovalRequest request : AppContext.trustGate().getAllMentorApprovalRequests()) {
            mentorApprovalsBox.getChildren().add(mentorRow(request));
        }
        showIfEmpty(mentorApprovalsBox, "No mentor applications yet.");

        students = AppContext.trustGate().getAllStudentsForAdmin();
        renderStudents();

        paymentsOverviewBox.getChildren().clear();
        for (PaymentRecord p : AppContext.mentorBooking().getAllPayments()) {
            paymentsOverviewBox.getChildren().add(label(p.getTransactionId() + "  ·  " + p.getStudentName()
                    + " → " + p.getMentorName() + "  ·  ₹" + p.getAmountInr() + "  ·  " + p.getStatus()
                    + "  ·  Refund " + p.getRefundStatus(), "soft-box", "body-text"));
        }
        showIfEmpty(paymentsOverviewBox, "No payments yet.");

        reviewModerationBox.getChildren().clear();
        for (MentorReview review : AppContext.mentorBooking().getAllReviewsForModeration()) {
            Button toggle = action(review.isHidden() ? "Restore" : "Hide", "compact-secondary-button");
            toggle.setOnAction(e -> update(admin -> AppContext.mentorBooking().moderateReviewHidden(
                    admin, review.getId(), review.getMentorId(), !review.isHidden()),
                    review.isHidden() ? "Review restored." : "Review hidden."));
            reviewModerationBox.getChildren().add(row(review.getStudentDisplayName() + "  ·  " + review.getRating() + "/5"
                    + (review.isHidden() ? "  ·  Hidden" : ""), review.getReviewText(), toggle));
        }
        showIfEmpty(reviewModerationBox, "No mentor reviews yet.");

        auditLogBox.getChildren().clear();
        for (AuditLogEntry a : AppContext.trustGate().getRecentAuditLogs(25)) {
            auditLogBox.getChildren().add(label(a.getCreatedAt().replace('T', ' ') + "  ·  " + a.getAction()
                    + " by " + a.getActorName() + "  ·  " + a.getTargetType() + " " + a.getTargetId()
                    + "  ·  " + a.getDetails(), "card-subtitle"));
        }
        showIfEmpty(auditLogBox, "No activity yet.");
    }

    private HBox mentorRow(MentorApprovalRequest request) {
        String name = request.getApplicantName();
        int id = request.getId();
        String status = request.getStatus();
        Button approve = action("Approve", "primary-button");
        approve.setDisable("APPROVED".equals(status));
        approve.setOnAction(e -> update(admin -> AppContext.trustGate().approveMentorRequest(
                admin, id, "Verified by College Admin/TPO"), "Approved " + name + "."));

        Button reject = action("Reject", "danger-button");
        reject.setDisable("REJECTED".equals(status));
        reject.setOnAction(e -> {
            TextInputDialog dialog = new TextInputDialog();
            dialog.initOwner(adminScroll.getScene().getWindow());
            dialog.getDialogPane().getStylesheets().addAll(adminScroll.getScene().getStylesheets());
            dialog.setTitle("Reject mentor application");
            dialog.setHeaderText("Why are you rejecting " + name + "’s application?");
            dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty()
                    .bind(dialog.getEditor().textProperty().map(String::isBlank));
            dialog.showAndWait().ifPresent(reason -> update(admin ->
                    AppContext.trustGate().rejectMentorRequest(admin, id, reason.strip()), "Rejected " + name + "’s application."));
        });

        Button suspend = action("Suspend", "compact-secondary-button");
        suspend.setDisable(!"APPROVED".equals(status));
        suspend.setOnAction(e -> {
            if (confirm("Suspend " + name + "?", "This mentor will lose access to their account and leave the approved mentor list.")) {
                update(admin -> AppContext.trustGate().suspendMentorRequest(admin, id, "Suspended by Admin"),
                        "Suspended " + name + ".");
            }
        });

        String details = request.getMentorType() + "  ·  " + request.getCollegeEmail();
        if (request.getDepartment() != null && !request.getDepartment().isBlank()) details += "  ·  " + request.getDepartment();
        if (request.getEmployeeId() != null && !request.getEmployeeId().isBlank()) details += "  ·  ID " + request.getEmployeeId();
        if (request.getProofDetails() != null && !request.getProofDetails().isBlank()) details += "\n" + request.getProofDetails();
        if (request.getReviewReason() != null && !request.getReviewReason().isBlank()) {
            details += "\nReview note • " + request.getReviewReason();
        }
        return row(name + "  ·  " + status.replace('_', ' '), details, approve, reject, suspend);
    }

    private void renderStudents() {
        studentsControlBox.getChildren().clear();
        String query = studentFilter.getText().strip().toLowerCase(Locale.ROOT);
        for (User student : students) {
            String name = student.getName();
            String details = student.getEmail() + "  ·  " + student.getCollegeName();
            if (student.getRegistrationNumber() != null && !student.getRegistrationNumber().isBlank()) {
                details += "  ·  " + student.getRegistrationNumber();
            }
            if (!(name + " " + details).toLowerCase(Locale.ROOT).contains(query)) continue;

            boolean active = student.isActive();
            Button toggle = action(active ? "Deactivate" : "Reactivate", active ? "danger-button" : "primary-button");
            toggle.setOnAction(e -> {
                if (active && !confirm("Deactivate " + name + "?", "The student will lose access until reactivated.")) return;
                update(admin -> AppContext.trustGate().setStudentActiveStatus(admin, student.getId(), !active),
                        (active ? "Deactivated " : "Reactivated ") + name + ".");
            });
            studentsControlBox.getChildren().add(row(name + (active ? "  ·  Active" : "  ·  Deactivated"), details, toggle));
        }
        showIfEmpty(studentsControlBox, query.isEmpty() ? "No student accounts yet." : "No students match this search.");
    }

    private void update(Consumer<User> change, String success) {
        User admin = currentAdmin();
        if (admin == null) return;
        try {
            change.accept(admin);
            feedback(success, false);
        } catch (RuntimeException ex) {
            feedback("Could not complete the action. " + ex.getMessage(), true);
            return;
        }
        loadTrustGateOperations();
    }

    @FXML
    private void handleImportRosterCsv() {
        User admin = currentAdmin();
        if (admin == null) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose student roster for " + admin.getCollegeName());
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = fc.showOpenDialog(adminScroll.getScene().getWindow());
        if (file == null || !confirm("Import " + file.getName() + " for " + admin.getCollegeName() + "?",
                "Existing roster entries may be updated. The first row must contain headers, followed by "
                + "registration number, full name, email, branch and year in that order.")) return;
        if (admin != currentAdmin()) return;
        try {
            int count = AppContext.trustGate().importStudentRosterCsv(admin, file.toPath(), admin.getCollegeId());
            feedback(count > 0 ? "Imported " + count + " roster entries for " + admin.getCollegeName() + "."
                    : "No valid records found. Check the CSV column order and header row.", count == 0);
        } catch (IOException | RuntimeException ex) {
            feedback("Could not import the roster. " + ex.getMessage(), true);
            return;
        }
        loadTrustGateOperations();
    }

    private boolean confirm(String heading, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK);
        alert.initOwner(adminScroll.getScene().getWindow());
        alert.getDialogPane().getStylesheets().addAll(adminScroll.getScene().getStylesheets());
        alert.setTitle("Campus operations");
        alert.setHeaderText(heading);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void feedback(String message, boolean error) {
        adminOpStatus.setStyle(error ? "-fx-text-fill: -jd-danger;" : "-fx-text-fill: -jd-good;");
        adminOpStatus.setText(message);
    }

    private static void showIfEmpty(VBox box, String message) {
        if (box.getChildren().isEmpty()) box.getChildren().add(label(message, "muted-text"));
    }

    private static HBox row(String title, String detail, Button... actions) {
        VBox text = new VBox(4, label(title, "body-text"), label(detail, "card-subtitle"));
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(10, text);
        row.getChildren().addAll(actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("soft-box");
        return row;
    }

    private static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styles);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private static Button action(String title, String style) {
        Button button = new Button(title);
        button.getStyleClass().add(style);
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }
}
