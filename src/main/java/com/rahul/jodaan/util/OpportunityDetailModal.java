package com.rahul.jodaan.util;

import com.rahul.jodaan.controller.MainController;
import com.rahul.jodaan.model.AvsarRankPrediction;
import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunityEligibility;
import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.awt.Desktop;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** Listing details, eligibility, Scam Shield, and local application tracking. */
public final class OpportunityDetailModal {

    private OpportunityDetailModal() {}

    public static void show(MatchRecommendation rec, Runnable onStatusChanged) {
        if (rec == null || rec.getOpportunity() == null) return;
        Opportunity opp = rec.getOpportunity();
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        AvsarRankPrediction pred = AppContext.avsarRank().predict(profile, opp);
        ScamResult scam = AppContext.scamShield().analyze(
                opp.getTitle() + " " + opp.getDescription(), opp.getOrganization(),
                String.valueOf(opp.getFeeAmount()), opp.getContactEmail(), "");

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.setTitle(cleanTitle(opp));
        modal.setMinWidth(480);
        modal.setMinHeight(360);

        VBox body = new VBox(16);
        body.setPadding(new Insets(18, 24, 20, 24));
        Label risk = label("Scam Shield  ·  " + scam.getRiskLevel() + " risk  ·  " + scam.getRiskScore() + "/100",
                switch (scam.getRiskLevel()) {
                    case "High" -> "badge-danger";
                    case "Medium" -> "badge-warning";
                    default -> "badge-success";
                });
        body.getChildren().add(risk);
        if (pred.isScamOverride()) {
            body.getChildren().add(label("Do not pay fees or share an OTP. Verify this offer independently.", "body-text"));
        }
        String summary = opp.getHinglishSummary();
        if (summary != null && !summary.isBlank() && !summary.equals(opp.getTitle())) {
            body.getChildren().add(label(summary, "body-text"));
        }
        if (opp.getDescription() != null && !opp.getDescription().isBlank() && !opp.getDescription().equals(summary)) {
            body.getChildren().add(label(opp.getDescription(), "card-subtitle"));
        }

        OpportunityEligibility eligibility = AppContext.liveSync().getRepository().findEligibilityForOpportunity(opp.getId());
        if (eligibility == null || !eligibility.isManualOverride()) eligibility = AppContext.eligibility().extract(opp);
        body.getChildren().add(eligibilityBox(opp, profile, eligibility));

        VBox rank = new VBox(6);
        rank.getStyleClass().add("soft-box");
        ProgressBar score = new ProgressBar(pred.getPriorityScore() / 100.0);
        score.setMaxWidth(Double.MAX_VALUE);
        score.setPrefHeight(6);
        rank.getChildren().addAll(label("AvsarRank  ·  " + pred.getPriorityScore() + "/100  ·  " + pred.getDisplayLabel(), "card-title"), score);
        for (String reason : pred.getReasons()) rank.getChildren().add(label(reason, "card-subtitle"));
        body.getChildren().add(rank);

        if (profile != null) {
            VBox match = new VBox(5, label("Your match  ·  " + rec.getMatchScore() + "%", "card-title"));
            for (String reason : rec.getReasons()) match.getChildren().add(label(reason, "card-subtitle"));
            body.getChildren().add(match);
        }
        if (!opp.getRequiredSkills().isEmpty()) {
            FlowPane skills = new FlowPane(6, 6);
            for (String skill : opp.getRequiredSkills()) {
                boolean missing = rec.getMissingSkills().contains(skill);
                skills.getChildren().add(label(missing ? "Learn " + skill : skill, missing ? "badge-warning" : "skill-chip"));
            }
            body.getChildren().addAll(label("Skills", "card-title"), skills);
        }

        String documents = eligibility.getDocumentsRequired();
        boolean listed = documents != null && !documents.isBlank() && !"UNKNOWN".equalsIgnoreCase(documents);
        VBox checklist = new VBox(6, label(listed ? "Documents mentioned" : "Suggested documents", "card-title"));
        String[] items = listed ? documents.split(",") : new String[]{"Resume or CV (PDF)", "College ID", "Portfolio or GitHub link"};
        for (String item : items) checklist.getChildren().add(new CheckBox(item.strip()));
        body.getChildren().add(checklist);

        ScrollPane scroll = new ScrollPane(new VBox(header(opp, pred), body));
        scroll.setFitToWidth(true);
        scroll.setMinHeight(0);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox root = new VBox(scroll, footer(modal, opp, pred, onStatusChanged));
        Scene scene = new Scene(root, 680, Math.min(720, Screen.getPrimary().getVisualBounds().getHeight() - 80));
        scene.getStylesheets().add(OpportunityDetailModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        modal.setScene(scene);
        modal.showAndWait();
    }

    private static StackPane header(Opportunity opp, AvsarRankPrediction pred) {
        StackPane art = new StackPane();
        art.setMinSize(0, 164);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(art.widthProperty());
        clip.heightProperty().bind(art.heightProperty());
        art.setClip(clip);
        ImageView image = new ImageView();
        image.setManaged(false);
        image.fitWidthProperty().bind(art.widthProperty());
        image.setPreserveRatio(true);
        image.layoutYProperty().bind(art.heightProperty().subtract(Bindings.createDoubleBinding(
                () -> image.getLayoutBounds().getHeight(), image.layoutBoundsProperty())).divide(2));
        AppContext.opportunityImages().bindPosterImage(image, opp, false);

        HBox badges = new HBox(8, label(opp.getType(), "badge-neutral"));
        if (opp.isLive()) {
            badges.getChildren().add(label("Live", "badge-success"));
        }
        badges.getChildren().add(label(opp.isClosed() ? "Closed" : DateFormatter.deadlineBadgeText(opp.getDeadline()),
                opp.isClosed() ? "badge-danger" : "badge-warning"));
        Label title = label(cleanTitle(opp), "section-title");
        Label source = label(opp.getOrganization() + "  ·  " + opp.getLocation() + "  ·  " + pred.getSourceName(), "body-text");
        title.setStyle("-fx-text-fill: -jd-cream;");
        source.setStyle("-fx-text-fill: -jd-cream;");
        VBox titles = new VBox(5, title, source);
        titles.setMinWidth(0);
        HBox.setHgrow(titles, Priority.ALWAYS);
        HBox titleRow = new HBox(14, AppContext.opportunityImages().createLogoTileNode(opp, 52), titles);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        VBox text = new VBox(12, badges, titleRow);
        text.setAlignment(Pos.BOTTOM_LEFT);
        text.setPadding(new Insets(24));
        text.setStyle("-fx-background-color: linear-gradient(to top, rgba(42,28,18,0.94), rgba(42,28,18,0.66));");
        art.getChildren().addAll(image, text);
        return art;
    }

    private static VBox eligibilityBox(Opportunity opp, StudentProfile profile, OpportunityEligibility eligibility) {
        var check = AppContext.eligibility().evaluateStudentEligibility(profile, eligibility, opp);
        String heading = switch (check.status()) {
            case "ELIGIBLE" -> "Eligible";
            case "NOT_ELIGIBLE" -> "Not eligible";
            case "PARTIALLY_ELIGIBLE" -> "Partially eligible";
            default -> "Eligibility unclear";
        };
        VBox box = new VBox(6, label(heading, "card-title"));
        box.getStyleClass().add("soft-box");
        List<String> criteria = new ArrayList<>();
        addCriterion(criteria, "Branches", eligibility.getEligibleBranches());
        addCriterion(criteria, "Years", eligibility.getEligibleYears());
        if (opp.getMinYear() > 0 && opp.getMaxYear() >= opp.getMinYear() && (opp.getMinYear() > 1 || opp.getMaxYear() < 4)) {
            criteria.add("Year " + opp.getMinYear() + "–" + opp.getMaxYear());
        }
        addCriterion(criteria, "Degree", eligibility.getDegree());
        addCriterion(criteria, "Experience", eligibility.getExperienceText());
        if (eligibility.getMinCgpa() != null) criteria.add("Minimum CGPA " + eligibility.getMinCgpa());
        if (!criteria.isEmpty()) box.getChildren().add(label(String.join("  ·  ", criteria), "body-text"));
        for (String reason : check.reasons()) box.getChildren().add(label(reason, "card-subtitle"));
        if (eligibility.isManualOverride()) {
            box.getChildren().add(label("Reviewed manually", "muted-text"));
        } else if (!eligibility.getEvidenceList().isEmpty()) {
            var evidence = eligibility.getEvidenceList().get(0);
            box.getChildren().add(label("Extraction confidence " + Math.round(eligibility.getConfidenceScore() * 100)
                    + "%  ·  " + evidence.getFieldName() + "  ·  " + evidence.getEvidenceSnippet(), "muted-text"));
        }
        return box;
    }

    private static void addCriterion(List<String> criteria, String name, String value) {
        if (value != null && !value.isBlank() && !"UNKNOWN".equalsIgnoreCase(value)) criteria.add(name + "  " + value);
    }

    private static VBox footer(Stage modal, Opportunity opp, AvsarRankPrediction pred, Runnable refresh) {
        User user = AppContext.auth().getCurrentUser();
        boolean signedIn = user != null && !user.isGuest();
        boolean applied = "APPLIED".equals(opp.getApplicationStatus());
        boolean saved = "SAVED".equals(opp.getApplicationStatus());
        Label hint = label(opp.isClosed() ? "Applications have closed."
                : !signedIn ? "Sign in to save opportunities and track applications."
                : !opp.isLive() ? "Demo listing. Changes are saved only in Jodaan."
                : "Apply on the organizer’s site, then update your status here.", "card-subtitle");

        FlowPane actions = new FlowPane(8, 8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button close = new Button("Close");
        close.setCancelButton(true);
        close.getStyleClass().add("secondary-button");
        close.setOnAction(e -> modal.close());
        actions.getChildren().add(close);
        String url = AppContext.imports().isValidHttpUrl(opp.getApplyUrl()) ? opp.getApplyUrl() : opp.getSourceUrl();
        boolean hasLink = opp.isLive() && AppContext.imports().isValidHttpUrl(url);
        if (signedIn) {
            AppContext.liveSync().getRepository().recordStudentFeedback(user.getId(), opp.getId(), "VIEW", pred.getPriorityClass());
            if (!applied && !opp.isClosed()) {
                Button save = new Button(saved ? "Saved" : "Save");
                save.getStyleClass().add("secondary-button");
                save.setDisable(saved);
                save.setOnAction(e -> track(modal, opp, user, false, hint, refresh));
                actions.getChildren().add(save);
            }
            if (!opp.isClosed() || applied) {
                Button apply = new Button(applied ? "Applied" : "Mark as applied");
                apply.getStyleClass().add(hasLink ? "secondary-button" : "primary-button");
                apply.setDisable(applied);
                apply.setOnAction(e -> track(modal, opp, user, true, hint, refresh));
                actions.getChildren().add(apply);
            }
        }
        VBox footer = new VBox(10, hint, actions);
        footer.setPadding(new Insets(14, 20, 16, 20));
        footer.setStyle("-fx-background-color: -jd-cream; -fx-border-color: -jd-line; -fx-border-width: 1 0 0 0;");
        if (hasLink) {
            Button source = new Button("Open listing ↗");
            source.getStyleClass().add("primary-button");
            source.setOnAction(e -> {
                if (signedIn) {
                    AppContext.liveSync().getRepository().recordStudentFeedback(user.getId(), opp.getId(), "APPLY_CLICK", pred.getPriorityClass());
                }
                try {
                    Desktop.getDesktop().browse(URI.create(url.trim()));
                } catch (Exception ex) {
                    hint.setText("Couldn’t open the browser. Copy this link to open it manually.");
                    TextField copy = new TextField(url.trim());
                    copy.setEditable(false);
                    footer.getChildren().add(1, copy);
                    copy.requestFocus();
                    copy.selectAll();
                    source.setDisable(true);
                }
            });
            actions.getChildren().add(source);
        }
        return footer;
    }

    private static void track(Stage modal, Opportunity opp, User user, boolean apply, Label hint, Runnable refresh) {
        if (opp.isClosed()) {
            hint.setText("Applications have closed.");
            return;
        }
        try {
            if (apply) AppContext.opportunities().applyToOpportunity(user.getId(), opp.getId());
            else AppContext.opportunities().saveOpportunity(user.getId(), opp.getId());
        } catch (RuntimeException ex) {
            hint.setText("Couldn’t save the change. Try again.");
            return;
        }
        opp.setApplicationStatus(apply ? "APPLIED" : "SAVED");
        modal.close();
        if (refresh != null) refresh.run();
        if (MainController.getInstance() != null) {
            MainController.getInstance().showToast((apply ? "Marked as applied · " : "Saved · ") + cleanTitle(opp));
        }
    }

    private static String cleanTitle(Opportunity opp) {
        return opp.getTitle().replace("[DEMO]", "").strip();
    }

    private static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        return label;
    }
}
