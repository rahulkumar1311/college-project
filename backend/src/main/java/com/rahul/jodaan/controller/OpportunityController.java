package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.AvsarRankPrediction;
import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.CoverImage;
import com.rahul.jodaan.util.DateFormatter;
import com.rahul.jodaan.util.OpportunityDetailModal;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Opportunity browser. Reuse predictions and rendered cards when changing filters. */
public class OpportunityController {

    private static final int PAGE_SIZE = 12;
    private static final List<String> CATEGORIES = List.of(
            "All", "Hackathons", "Internships", "Jobs", "Scholarships", "Competitions", "Research", "Workshops", "Govt schemes");

    @FXML private FlowPane categoryTabsPane;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> sourceFilter;
    @FXML private ComboBox<String> branchFilter;
    @FXML private ComboBox<String> remoteFilter;
    @FXML private ComboBox<String> statusFilter;
    @FXML private ComboBox<String> sortCombo;
    @FXML private CheckBox eligibleOnlyCheck;
    @FXML private CheckBox hideExpiredCheck;
    @FXML private CheckBox hideScamCheck;
    @FXML private Label countLabel;
    @FXML private FlowPane posterGrid;
    @FXML private VBox emptyState;
    @FXML private Label emptyHint;
    @FXML private StackPane moreRow;
    @FXML private Button moreButton;

    private String activeCategory = "All";
    private boolean resetting;
    private boolean personalized;
    private List<MatchRecommendation> allRecommendations;
    private List<MatchRecommendation> results;
    private Map<Integer, AvsarRankPrediction> predictions;
    private final Map<Integer, VBox> cards = new HashMap<>();
    private DoubleBinding cardWidth;

    @FXML
    public void initialize() {
        User user = AppContext.auth().getCurrentUser();
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        boolean signedIn = user != null && !user.isGuest();
        personalized = profile != null;
        eligibleOnlyCheck.setVisible(personalized);
        eligibleOnlyCheck.setManaged(personalized);
        statusFilter.setVisible(signedIn);
        statusFilter.setManaged(signedIn);

        sourceFilter.getItems().setAll("All sources", "Live only", "Demo only");
        branchFilter.getItems().setAll("All branches", "CSE", "IT", "ECE", "EE", "EEE", "ME", "CE", "AI/ML", "Data Science");
        remoteFilter.getItems().setAll("All modes", "Remote", "On-site");
        statusFilter.getItems().setAll("All statuses", "Saved", "Applied");
        sortCombo.getItems().setAll("Sort by AvsarRank", "Nearest deadline");
        if (personalized) sortCombo.getItems().add("Match score");
        for (ComboBox<String> combo : filters()) {
            combo.getSelectionModel().selectFirst();
            combo.setOnAction(e -> applyFilters());
        }
        for (CheckBox check : List.of(eligibleOnlyCheck, hideExpiredCheck, hideScamCheck)) {
            check.getStyleClass().add("filter-switch");
            if (!AppContext.isReduceMotion()) check.getStyleClass().add("animated");
            check.setOnAction(e -> applyFilters());
        }
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilters());
        emptyState.managedProperty().bind(emptyState.visibleProperty());
        moreRow.managedProperty().bind(moreRow.visibleProperty());
        posterGrid.managedProperty().bind(posterGrid.visibleProperty());

        cardWidth = Bindings.createDoubleBinding(() -> {
            double width = posterGrid.getWidth();
            double gap = posterGrid.getHgap();
            int columns = Math.max(1, Math.min(3, (int) ((width + gap) / (310 + gap))));
            return width > 0 ? Math.floor((width - (columns - 1) * gap) / columns) : 350.0;
        }, posterGrid.widthProperty());

        for (String category : CATEGORIES) {
            Button tab = new Button(category);
            tab.getStyleClass().add("goal-chip");
            tab.setOnAction(e -> {
                selectCategory(category);
                applyFilters();
            });
            categoryTabsPane.getChildren().add(tab);
        }
        selectCategory(categoryFor(MainController.consumePendingOpportunityTypeFilter()));
        allRecommendations = AppContext.opportunities().getRankedOpportunities(signedIn ? user.getId() : 0, profile, false);
        predictions = AppContext.avsarRank().predictAll(profile, allRecommendations);
        applyFilters();
        AnimationUtil.staggerCards(posterGrid.getChildren());
    }

    private List<ComboBox<String>> filters() {
        return List.of(sourceFilter, branchFilter, remoteFilter, statusFilter, sortCombo);
    }

    private static String categoryFor(String type) {
        for (String category : CATEGORIES) {
            if (category.equalsIgnoreCase(type) || category.equalsIgnoreCase(type + "s")) return category;
        }
        return "All";
    }

    private void selectCategory(String category) {
        activeCategory = category;
        if (categoryTabsPane.getScene() != null && MainController.getInstance() != null) {
            MainController.getInstance().setOpportunityCategory(category);
        }
        for (var node : categoryTabsPane.getChildren()) {
            node.getStyleClass().remove("goal-chip-active");
            if (category.equals(((Button) node).getText())) node.getStyleClass().add("goal-chip-active");
        }
    }

    @FXML
    private void resetFilters() {
        resetting = true;
        searchField.clear();
        filters().forEach(combo -> combo.getSelectionModel().selectFirst());
        eligibleOnlyCheck.setSelected(false);
        hideExpiredCheck.setSelected(true);
        hideScamCheck.setSelected(false);
        selectCategory("All");
        resetting = false;
        applyFilters();
        searchField.requestFocus();
    }

    private void applyFilters() {
        if (resetting || allRecommendations == null) return;
        String query = searchField.getText() == null ? "" : searchField.getText().strip().toLowerCase(Locale.ROOT);
        Comparator<MatchRecommendation> sort = switch (sortCombo.getValue()) {
            case "Nearest deadline" -> Comparator.comparingLong(r -> DateFormatter.daysUntil(r.getOpportunity().getDeadline()));
            case "Match score" -> Comparator.comparingInt(MatchRecommendation::getMatchScore).reversed();
            default -> Comparator.comparingInt((MatchRecommendation r) -> predictions.get(r.getTargetId()).getPriorityScore()).reversed();
        };
        results = allRecommendations.stream()
                .filter(rec -> matchesFilters(rec.getOpportunity(), query))
                .sorted(Comparator.comparing((MatchRecommendation r) -> r.getOpportunity().isClosed()).thenComparing(sort))
                .toList();

        int count = results.size();
        countLabel.setText(count + (count == 1 ? " result" : " results"));
        emptyHint.setText(allRecommendations.isEmpty() ? "Check back after the next sync."
                : "Try a different search, reset filters or turn off Hide expired to see older listings.");
        emptyState.setVisible(results.isEmpty());
        posterGrid.setVisible(!results.isEmpty());
        posterGrid.getChildren().clear();
        showMore();
    }

    private boolean matchesFilters(Opportunity opp, String query) {
        if (hideExpiredCheck.isSelected() && opp.isClosed()) return false;
        if (hideScamCheck.isSelected() && predictions.get(opp.getId()).isScamOverride()) return false;
        if (eligibleOnlyCheck.isSelected() && !"ELIGIBLE".equals(opp.getEligibilityStatus())) return false;
        if (!"All".equals(activeCategory) && !activeCategory.equals(categoryFor(opp.getType()))) return false;
        if ("Live only".equals(sourceFilter.getValue()) && !opp.isLive()) return false;
        if ("Demo only".equals(sourceFilter.getValue()) && opp.isLive()) return false;
        if ("Remote".equals(remoteFilter.getValue()) && !opp.isRemote()) return false;
        if ("On-site".equals(remoteFilter.getValue()) && opp.isRemote()) return false;
        if (!"All statuses".equals(statusFilter.getValue())
                && !statusFilter.getValue().equalsIgnoreCase(opp.getApplicationStatus())) return false;
        if (!"All branches".equals(branchFilter.getValue())
                && !AppContext.opportunities().isBranchEligible(branchFilter.getValue(), opp.getEligibleBranches())) return false;
        if (query.isEmpty()) return true;
        return (opp.getTitle() + " " + opp.getOrganization() + " " + String.join(" ", opp.getRequiredSkills())
                + " " + opp.getLocation() + " " + opp.getType()).toLowerCase(Locale.ROOT).contains(query);
    }

    @FXML
    private void showMore() {
        int start = posterGrid.getChildren().size();
        int end = Math.min(start + PAGE_SIZE, results.size());
        for (MatchRecommendation rec : results.subList(start, end)) {
            posterGrid.getChildren().add(cards.computeIfAbsent(rec.getTargetId(), id -> buildPosterTile(rec)));
        }
        moreRow.setVisible(end < results.size());
        moreButton.setText("Show more (" + (results.size() - end) + " remaining)");
    }

    private VBox buildPosterTile(MatchRecommendation rec) {
        Opportunity opp = rec.getOpportunity();
        AvsarRankPrediction pred = predictions.get(opp.getId());
        VBox tile = new VBox();
        tile.getStyleClass().add("poster-card");
        tile.prefWidthProperty().bind(cardWidth);
        tile.setMinWidth(0);

        StackPane visual = new StackPane();
        visual.setMinSize(0, 160);
        visual.setPrefHeight(160);
        visual.setMaxHeight(160);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(visual.widthProperty());
        clip.heightProperty().bind(visual.heightProperty());
        clip.setArcWidth(26);
        clip.setArcHeight(26);
        visual.setClip(clip);

        CoverImage poster = new CoverImage();
        AppContext.opportunityImages().bindPosterImage(poster.imageView(), opp, false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        String date = opp.isClosed() ? "Closed" : DateFormatter.deadlineBadgeText(opp.getDeadline());
        HBox badges = new HBox(6, badge(opp.getType(), "badge-neutral"));
        if (opp.isLive()) {
            badges.getChildren().add(badge("Live", "badge-success"));
        }
        badges.getChildren().addAll(spacer, badge(date, opp.isClosed() || DateFormatter.daysUntil(opp.getDeadline()) <= 5 ? "badge-danger" : "badge-neutral"));

        Region mid = new Region();
        VBox.setVgrow(mid, Priority.ALWAYS);
        Label title = badge(opp.getTitle().replace("[DEMO]", "").strip(), "card-title");
        title.setWrapText(true);
        title.setMaxHeight(52);
        VBox caption = new VBox(badges, mid, title);
        caption.getStyleClass().add("poster-caption");
        visual.getChildren().addAll(poster, caption);

        Label org = badge(opp.getOrganization(), "opportunity-org");
        Label source = badge((opp.isRemote() ? "Remote" : opp.getLocation()) + "  ·  " + pred.getSourceName(), "muted-text");
        VBox organization = new VBox(2, org, source);
        organization.setMinWidth(0);
        HBox.setHgrow(organization, Priority.ALWAYS);
        StackPane logo = AppContext.opportunityImages().createLogoTileNode(opp, 38);
        HBox meta = new HBox(10, logo, organization);
        meta.setAlignment(Pos.CENTER_LEFT);
        if (personalized) meta.getChildren().add(badge(rec.getMatchScore() + "% match", "badge-neutral"));

        String style = switch (pred.getPriorityClass()) {
            case AvsarRankPrediction.APPLY_NOW -> "badge-success";
            case AvsarRankPrediction.CONSIDER -> "badge-warning";
            default -> "badge-danger";
        };
        String rank = pred.isScamOverride() ? "High scam risk" : "AvsarRank  " + pred.getPriorityScore() + "/100";
        FlowPane skills = new FlowPane(5, 5);
        opp.getRequiredSkills().stream().limit(3).forEach(s -> skills.getChildren().add(badge(s, "skill-chip")));
        if (opp.getRequiredSkills().size() > 3) {
            skills.getChildren().add(badge("+" + (opp.getRequiredSkills().size() - 3), "skill-chip"));
        }
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox actions = new HBox(6, badge(rank, style), gap);
        actions.setAlignment(Pos.CENTER_LEFT);
        if ("SAVED".equals(opp.getApplicationStatus())) actions.getChildren().add(badge("Saved", "badge-neutral"));
        if ("APPLIED".equals(opp.getApplicationStatus())) actions.getChildren().add(badge("Applied", "badge-success"));
        actions.getChildren().add(badge("Details  ›", "opportunity-org"));
        VBox info = new VBox(12, meta, skills, actions);
        info.setPadding(new Insets(14));
        tile.getChildren().addAll(visual, info);

        tile.setFocusTraversable(true);
        tile.setAccessibleRole(AccessibleRole.BUTTON);
        tile.setAccessibleText("View " + title.getText() + ", " + org.getText() + ", " + date);
        AnimationUtil.attachHoverLift(tile, poster);
        tile.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.isStillSincePress()) showDetails(rec);
        });
        tile.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                e.consume();
                showDetails(rec);
            }
        });
        return tile;
    }

    private void showDetails(MatchRecommendation rec) {
        OpportunityDetailModal.show(rec, () -> {
            int visible = posterGrid.getChildren().size();
            cards.remove(rec.getTargetId());
            applyFilters();
            while (posterGrid.getChildren().size() < visible && moreRow.isVisible()) showMore();
        });
    }

    private static Label badge(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }
}
