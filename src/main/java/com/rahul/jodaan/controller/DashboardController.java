package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.*;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.*;
import javafx.animation.*;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.*;

/** Ranked recommendations and shortcuts for the signed-in account. */
public class DashboardController {
    private static final PseudoClass TRACKED = PseudoClass.getPseudoClass("tracked");
    @FXML private ScrollPane dashboardRoot;
    @FXML private StackPane heroCarouselContainer;
    @FXML private StackPane heroArtworkLayer;
    @FXML private VBox heroText;
    @FXML private VBox heroHeading;
    @FXML private VBox heroInfo;
    @FXML private Label heroEyebrow;
    @FXML private Label heroOppTitle;
    @FXML private Label heroOrgMeta;
    @FXML private FlowPane heroBadgesRow;
    @FXML private Label heroSummary;
    @FXML private Button heroSaveBtn;
    @FXML private Button heroDetailsBtn;
    @FXML private HBox carouselControls;
    @FXML private StackPane playbackControl;
    @FXML private Circle slideProgress;
    @FXML private Button pauseButton;
    @FXML private Label slideCounter;
    @FXML private VBox rowsContainer;
    @FXML private Label simulatorBannerSubtitle;
    @FXML private StackPane collegeMarqueeContainer;
    @FXML private Label syncLabel;

    private final Map<Integer, List<Button>> saveButtons = new HashMap<>();
    private Map<Integer, AvsarRankPrediction> predictions;
    private List<MatchRecommendation> featured;
    private int currentSlide;
    private boolean personalized;
    private Timeline autoplay;
    private boolean paused;
    private ObservableValue<Boolean> windowFocused;
    private Timeline slideTransition;

    @FXML
    public void initialize() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null) return;
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        personalized = profile != null;
        List<MatchRecommendation> ranked = AppContext.opportunities()
                .getRankedOpportunities(user.getId(), profile, false).stream()
                .filter(rec -> !rec.getOpportunity().isClosed()).toList();
        predictions = AppContext.avsarRank().predictAll(profile, ranked);
        List<MatchRecommendation> picks = ranked.stream()
                .filter(rec -> !predictions.get(rec.getTargetId()).isScamOverride())
                .filter(rec -> !"NOT_ELIGIBLE".equals(rec.getOpportunity().getEligibilityStatus()))
                .sorted(Comparator.comparingInt((MatchRecommendation rec) ->
                        predictions.get(rec.getTargetId()).getPriorityScore()).reversed())
                .toList();
        featured = picks.stream().limit(5).toList();
        setupCarousel();
        buildRows(picks, profile);
        int liveCount = AppContext.liveSync().getRepository().countLiveOpportunities();
        String lastSync = AppContext.liveSync().getRepository().getLatestGlobalSyncTime();
        syncLabel.setText(liveCount == 0 ? "Showing demo listings. Sync sources to find live opportunities."
                : liveCount + " cached live listings" + (lastSync == null ? "" : "   ·   Last sync " + lastSync));
        collegeMarqueeContainer.getChildren().add(new CollegeMarquee(name ->
                MainController.getInstance().showToast(name)));
        if (simulatorBannerSubtitle != null && user != null) {
            var activePlans = AppContext.learningPlans().getActivePlansForStudent(user.getId());
            if (!activePlans.isEmpty()) {
                var topPlan = activePlans.getFirst();
                simulatorBannerSubtitle.setText("Active plan: " + topPlan.getSkillName() + " (" + topPlan.getCompletionPercent()
                        + "% complete, target " + DateFormatter.formatDisplay(topPlan.getTargetDate()) + ") — "
                        + activePlans.size() + " active " + (activePlans.size() == 1 ? "plan" : "plans") + ".");
            }
        }
    }

    @FXML
    private void showAvsarSimulator() {
        if (MainController.getInstance() != null) {
            MainController.getInstance().showAvsarSimulator();
        }
    }

    private void setupCarousel() {
        AnimationUtil.attachButtonFeedback(heroDetailsBtn);
        carouselControls.setVisible(featured.size() > 1);
        if (featured.isEmpty()) {
            heroEyebrow.setText("OPPORTUNITIES");
            heroOppTitle.setText("No open picks right now");
            heroSummary.setText("Browse all listings or update your profile to see more matches.");
            heroSaveBtn.setVisible(false);
            heroDetailsBtn.setText("Browse opportunities");
            heroOrgMeta.setManaged(false);
            heroBadgesRow.setManaged(false);
            return;
        }
        AnimationUtil.attachParallax(heroCarouselContainer, heroArtworkLayer);
        renderHeroSlide(0);
        if (featured.size() < 2) return;
        heroCarouselContainer.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.LEFT) prevHeroSlide();
            else if (e.getCode() == KeyCode.RIGHT) nextHeroSlide();
            else return;
            e.consume();
        });
        playbackControl.setVisible(!AppContext.isReduceMotion());
        playbackControl.setManaged(playbackControl.isVisible());
        if (AppContext.isReduceMotion()) return;

        // The progress ring and advance use the same clock, including pauses.
        double length = 2 * Math.PI * slideProgress.getRadius();
        slideProgress.getStrokeDashArray().setAll(length, length);
        slideProgress.setStrokeDashOffset(length);
        autoplay = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(slideProgress.strokeDashOffsetProperty(), length)),
                new KeyFrame(Duration.seconds(8), new KeyValue(slideProgress.strokeDashOffsetProperty(), 0)));
        autoplay.setOnFinished(e -> nextHeroSlide());
        windowFocused = dashboardRoot.sceneProperty().flatMap(Scene::windowProperty)
                .flatMap(Window::focusedProperty).orElse(false);
        windowFocused.addListener((obs, was, now) -> refreshPlayback());
        heroCarouselContainer.hoverProperty().addListener((obs, was, now) -> refreshPlayback());
        heroCarouselContainer.focusWithinProperty().addListener((obs, was, now) -> refreshPlayback());
        pauseButton.focusedProperty().addListener((obs, was, now) -> refreshPlayback());
        dashboardRoot.vvalueProperty().addListener((obs, was, now) -> refreshPlayback());
        dashboardRoot.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene == null) {
                autoplay.stop();
                finishSlideTransition();
            }
        });
        updatePauseButton();
    }

    private void refreshPlayback() {
        // Never change the target of a keyboard action or rotate while the user reads a listing.
        boolean interacting = heroCarouselContainer.isHover()
                || (heroCarouselContainer.isFocusWithin() && !pauseButton.isFocused());
        if (paused || interacting || dashboardRoot.getVvalue() > 0.05
                || !windowFocused.getValue() || AppContext.isReduceMotion()) {
            autoplay.pause();
        } else {
            autoplay.play();
        }
    }

    @FXML
    private void toggleAutoplay() {
        if (autoplay == null) return;
        paused = !paused;
        updatePauseButton();
        refreshPlayback();
    }

    private void updatePauseButton() {
        pauseButton.setText(paused ? "▶" : "Ⅱ");
        pauseButton.setAccessibleText(paused ? "Resume slideshow" : "Pause slideshow");
        pauseButton.setTooltip(new Tooltip(pauseButton.getAccessibleText()));
    }

    private void renderHeroSlide(int index) {
        int direction = Integer.compare(index, currentSlide);
        currentSlide = Math.floorMod(index, featured.size());
        MatchRecommendation rec = featured.get(currentSlide);
        Opportunity opp = rec.getOpportunity();
        AvsarRankPrediction prediction = predictions.get(opp.getId());

        CoverImage image = new CoverImage();
        AppContext.opportunityImages().bindHeroImage(image.imageView(), opp);
        showArtwork(image, direction);
        String type = opp.getType().toUpperCase(Locale.ROOT);
        heroEyebrow.setText("FEATURED " + type + (opp.isLive() ? "   /   LIVE" : "   /   DEMO"));
        heroOppTitle.setText(title(opp));
        heroOppTitle.setTooltip(new Tooltip(title(opp)));
        heroOrgMeta.setText(organizationAndLocation(opp));
        String summary = opp.getHinglishSummary();
        heroSummary.setText(summary == null || summary.isBlank() ? opp.getDescription() : summary);
        heroBadgesRow.getChildren().clear();
        if (personalized) heroBadgesRow.getChildren().add(label(rec.getMatchScore() + "% match", "badge-success"));
        int risk = prediction.getScamRiskScore();
        heroBadgesRow.getChildren().addAll(
                label(DateFormatter.deadlineBadgeText(opp.getDeadline()), "badge-warning"),
                label("AvsarRank " + prediction.getPriorityScore() + "/100", "badge-neutral"),
                label(risk <= 30 ? "Low scam risk" : "Medium scam risk", risk <= 30 ? "badge-success" : "badge-warning"));
        slideCounter.setText((currentSlide + 1) + "  /  " + featured.size());
        updateSaveButton(heroSaveBtn, opp);
        if (autoplay != null) {
            autoplay.stop();
            slideProgress.setStrokeDashOffset(slideProgress.getStrokeDashArray().getFirst());
            refreshPlayback();
        }
    }

    private void showArtwork(CoverImage image, int direction) {
        finishSlideTransition();
        if (direction == 0 || AppContext.isReduceMotion() || dashboardRoot.getScene() == null) {
            heroArtworkLayer.getChildren().setAll(image);
            return;
        }

        // Keep the old photo underneath until the new one is opaque. The actions stay still.
        image.setOpacity(0);
        image.setScaleX(1.065);
        image.setScaleY(1.065);
        image.setTranslateX(18 * direction);
        heroArtworkLayer.getChildren().add(image);
        heroText.setTranslateX(10 * direction);
        slideTransition = new Timeline(
                new KeyFrame(Duration.millis(380),
                        new KeyValue(heroText.translateXProperty(), 0, AnimationUtil.GLIDE),
                        new KeyValue(image.opacityProperty(), 1, Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(640),
                        new KeyValue(image.translateXProperty(), 0, AnimationUtil.GLIDE),
                        new KeyValue(image.scaleXProperty(), 1, AnimationUtil.GLIDE),
                        new KeyValue(image.scaleYProperty(), 1, AnimationUtil.GLIDE)));
        AnimationUtil.reveal(slideTransition, heroHeading, 0, 13);
        AnimationUtil.reveal(slideTransition, heroInfo, 70, 7);
        slideTransition.setOnFinished(e -> finishSlideTransition());
        slideTransition.play();
    }

    private void finishSlideTransition() {
        if (slideTransition == null) return;
        // Settle both staggered groups, including their blur, even on rapid clicks or tab changes.
        slideTransition.pause();
        slideTransition.jumpTo(slideTransition.getTotalDuration());
        slideTransition = null;
        heroArtworkLayer.getChildren().removeFirst();
    }

    @FXML private void prevHeroSlide() { renderHeroSlide(currentSlide - 1); }
    @FXML private void nextHeroSlide() { renderHeroSlide(currentSlide + 1); }
    @FXML private void showSources() { MainController.getInstance().showSources(); }

    @FXML
    private void handleHeroDetails() {
        if (featured.isEmpty()) MainController.getInstance().showOpportunities();
        else openDetails(featured.get(currentSlide));
    }

    @FXML private void handleHeroSave() { save(featured.get(currentSlide).getOpportunity(), heroSaveBtn); }

    private void openDetails(MatchRecommendation rec) {
        OpportunityDetailModal.show(rec, () -> refreshStatus(rec.getOpportunity()));
    }

    private void save(Opportunity opp, Button source) {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest() || opp.isClosed() || tracked(opp)) return;
        try {
            AppContext.opportunities().saveOpportunity(user.getId(), opp.getId());
            opp.setApplicationStatus("SAVED");
            refreshStatus(opp);
            AnimationUtil.pop(source.getGraphic());
            MainController.getInstance().showToast("Saved · " + title(opp));
        } catch (RuntimeException ex) {
            MainController.getInstance().showToast("Couldn’t save this opportunity. Try again.");
        }
    }

    private void refreshStatus(Opportunity opp) {
        if (!featured.isEmpty() && featured.get(currentSlide).getTargetId() == opp.getId()) updateSaveButton(heroSaveBtn, opp);
        saveButtons.getOrDefault(opp.getId(), List.of()).forEach(button -> updateSaveButton(button, opp));
    }

    private boolean tracked(Opportunity opp) {
        return "SAVED".equals(opp.getApplicationStatus()) || "APPLIED".equals(opp.getApplicationStatus());
    }

    private void updateSaveButton(Button button, Opportunity opp) {
        button.setText("APPLIED".equals(opp.getApplicationStatus()) ? "Applied" : tracked(opp) ? "Saved" : "Save");
        button.setAccessibleText(button.getText() + " " + title(opp));
        button.pseudoClassStateChanged(TRACKED, tracked(opp));
        button.setDisable(tracked(opp) || opp.isClosed() || AppContext.auth().getCurrentUser().isGuest());
    }

    private Button saveButton(Opportunity opp) {
        Button button = new Button();
        SVGPath bookmark = new SVGPath();
        bookmark.setContent("M1 1 H10 V13 L5.5 10 L1 13 Z");
        bookmark.getStyleClass().add("nav-glyph");
        button.setGraphic(bookmark);
        button.setGraphicTextGap(6);
        button.getStyleClass().add("compact-secondary-button");
        saveButtons.computeIfAbsent(opp.getId(), id -> new ArrayList<>()).add(button);
        updateSaveButton(button, opp);
        button.setOnAction(e -> save(opp, button));
        return button;
    }

    private void buildRows(List<MatchRecommendation> picks, StudentProfile profile) {
        if (!picks.isEmpty()) {
            List<Node> top = new ArrayList<>();
            for (int i = 0; i < Math.min(10, picks.size()); i++) top.add(poster(picks.get(i), i + 1));
            addRow(personalized ? "Top picks for you" : "Top opportunities", top,
                    () -> MainController.getInstance().showOpportunities());

            addCategory(picks, "Internships", "Internship");
            addCategory(picks, "Hackathons", "Hackathon");
            addCategory(picks, "Competitions", "Competition");
            addCategory(picks, "Jobs", "Job");
            addCategory(picks, "Scholarships", "Scholarship");
            addCategory(picks, "Government schemes", "Govt Scheme");
            addCategory(picks, "Research", "Research");
            addCategory(picks, "Workshops", "Workshop");
        }
        if (profile != null) {
            List<Node> mentors = AppContext.mentors().recommendMentors(profile).stream()
                    .limit(8).map(rec -> mentorCard(rec.getMentor())).toList();
            addRow("Recommended mentors", mentors, () -> MainController.getInstance().showMentorTeam());
        }
    }

    private void addCategory(List<MatchRecommendation> picks, String heading, String type) {
        List<MatchRecommendation> matches = picks.stream()
                .filter(rec -> type.equalsIgnoreCase(rec.getOpportunity().getType())).limit(8).toList();
        if (matches.isEmpty()) return;
        addRow(heading, matches.stream().map(this::listing).toList(),
                () -> MainController.getInstance().showOpportunitiesByType(type));
    }

    private Node poster(MatchRecommendation rec, int rank) {
        Opportunity opp = rec.getOpportunity();
        CoverImage art = new CoverImage();
        AppContext.opportunityImages().bindPosterImage(art.imageView(), opp, false);
        Region shade = new Region();
        shade.getStyleClass().add("pick-scrim");
        HBox badges = new HBox(label("#" + rank, "pick-rank"), spacer(), label(opp.getType(), "pick-type"));
        Region space = new Region();
        VBox.setVgrow(space, Priority.ALWAYS);
        Label name = label(title(opp), "pick-title");
        name.setWrapText(true);
        name.setMaxHeight(42);
        Label score = label(personalized ? rec.getMatchScore() + "% match"
                : "AvsarRank " + predictions.get(opp.getId()).getPriorityScore(), "pick-score");
        HBox meta = new HBox(score, spacer(), label(DateFormatter.deadlineBadgeText(opp.getDeadline()), "pick-label"));
        VBox caption = new VBox(5, badges, space, name, meta);
        caption.getStyleClass().add("pick-caption");
        caption.setPadding(new Insets(14));
        StackPane poster = new StackPane(art, shade, caption);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(poster.widthProperty());
        clip.heightProperty().bind(poster.heightProperty());
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        poster.setClip(clip);
        return card(poster, 166, title(opp), () -> openDetails(rec));
    }

    private Node listing(MatchRecommendation rec) {
        Opportunity opp = rec.getOpportunity();
        CoverImage photo = new CoverImage();
        AppContext.opportunityImages().bindPosterImage(photo.imageView(), opp, false);
        long days = DateFormatter.daysUntil(opp.getDeadline());
        String pillText;
        String pillClass;
        if (opp.isClosed() || days < 0) {
            pillText = "Closed";
            pillClass = "badge-danger";
        } else if (days == 0) {
            pillText = "Expires today";
            pillClass = "badge-danger";
        } else if (days <= 3) {
            pillText = "Expires in " + days + (days == 1 ? " day" : " days");
            pillClass = "badge-danger";
        } else if (days <= 5) {
            pillText = "Expires in " + days + " days";
            pillClass = "badge-warning";
        } else if (opp.isLive()) {
            pillText = "Live";
            pillClass = "badge-success";
        } else if (days != Long.MAX_VALUE) {
            pillText = "Expires in " + days + " days";
            pillClass = "listing-source";
        } else {
            pillText = "Open";
            pillClass = "listing-source";
        }
        Label source = label(pillText, pillClass);
        StackPane cover = new StackPane(photo, source);
        cover.setAlignment(Pos.TOP_LEFT);
        StackPane.setMargin(source, new Insets(10));
        cover.setMinHeight(116);
        cover.setMaxHeight(116);
        // Round only the two outer corners where the photograph meets the card border.
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(cover.widthProperty());
        clip.heightProperty().bind(cover.heightProperty().add(15));
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        cover.setClip(clip);

        Label name = label(title(opp), "pick-title");
        name.setWrapText(true);
        name.setMaxHeight(42);
        String pay = opp.getStipendOrPrize();
        String meta = organizationAndLocation(opp)
                + (pay != null && !pay.isBlank() ? "  ·  " + pay : "");
        Label detail = label(meta, "card-subtitle");
        detail.setTooltip(new Tooltip(meta));
        Region space = new Region();
        VBox.setVgrow(space, Priority.ALWAYS);
        String date = DateFormatter.deadlineBadgeText(opp.getDeadline());
        HBox footer = new HBox(8, label(date, "badge-warning"), spacer(), saveButton(opp));
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox info = new VBox(4, name, detail, space, footer);
        info.setPadding(new Insets(10, 14, 12, 14));
        VBox.setVgrow(info, Priority.ALWAYS);
        VBox listing = new VBox(cover, info);
        listing.getStyleClass().add("listing-card");
        return card(listing, 244, title(opp) + " · " + meta + " · " + date + " · " + source.getText(),
                () -> openDetails(rec));
    }

    private Node mentorCard(Mentor mentor) {
        Label avatar = label(CinematicArtwork.initials(mentor.getName().replaceFirst("^(Er|Dr|Prof)\\.\\s+", "")), "avatar-circle");
        HBox top = new HBox(12, avatar, label(mentor.getName(), "pick-title"));
        top.setAlignment(Pos.CENTER_LEFT);
        Label skills = label(mentor.getExpertise(), "card-subtitle");
        skills.setWrapText(true);
        skills.setMaxHeight(40);
        Label rating = label("★ " + mentor.getRating() + "   ·   " + mentor.getPriceDisplay(), "pick-score");
        VBox card = new VBox(12, top, skills, rating);
        card.setPadding(new Insets(16));
        return card(card, 162, mentor.getName(), () -> MentorProfileModal.show(mentor.getId(), null));
    }

    private Region card(Region card, int height, String title, Runnable action) {
        card.setPrefHeight(height);
        card.setMinSize(Region.USE_PREF_SIZE, height);
        card.setMaxSize(Region.USE_PREF_SIZE, height);
        card.getStyleClass().add("poster-card");
        card.setAccessibleRole(AccessibleRole.BUTTON);
        card.setAccessibleText("View " + title);
        card.setFocusTraversable(true);
        Tooltip.install(card, new Tooltip(title));
        card.setOnMouseClicked(e -> {
            if (e.getButton() != MouseButton.PRIMARY || !e.isStillSincePress()) return;
            for (Node n = e.getPickResult().getIntersectedNode(); n != null && n != card; n = n.getParent()) {
                if (n instanceof ButtonBase) return;
            }
            action.run();
        });
        card.setOnKeyPressed(e -> {
            if (card.isFocused() && (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE)) {
                e.consume();
                action.run();
            }
        });
        AnimationUtil.attachHoverLift(card, null);
        return card;
    }

    private void addRow(String heading, List<Node> cards, Runnable browse) {
        if (cards.isEmpty()) return;
        HBox track = new HBox(16);
        track.getChildren().setAll(cards);
        track.setPadding(new Insets(5, 2, 5, 2));
        ScrollPane scroll = new ScrollPane(track);
        scroll.setMinWidth(0);
        // Keep whole cards visible at rest, including after a window resize.
        var cardWidth = Bindings.createDoubleBinding(() -> {
            double width = scroll.getWidth() - track.getPadding().getLeft() - track.getPadding().getRight();
            if (width <= 0) return 294.0;
            double gap = track.getSpacing();
            int count = Math.clamp((int) ((width + gap) / (278 + gap)), 1, cards.size());
            return Math.floor((width - gap * (count - 1)) / count);
        }, scroll.widthProperty());
        for (Node card : cards) ((Region) card).prefWidthProperty().bind(cardWidth);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(((Region) cards.getFirst()).getPrefHeight() + 10);
        Button viewAll = new Button("View all");
        viewAll.getStyleClass().add("row-link");
        viewAll.setOnAction(e -> browse.run());
        Button back = rowArrow("‹", heading, scroll, track, -1);
        Button next = rowArrow("›", heading, scroll, track, 1);
        HBox header = new HBox(10, label(heading, "row-title"), spacer(), viewAll, back, next);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("row-header");
        rowsContainer.getChildren().add(new VBox(8, header, scroll));
    }

    private Button rowArrow(String text, String heading, ScrollPane scroll, HBox track, int direction) {
        Button arrow = new Button(text);
        arrow.setAccessibleText((direction == 1 ? "Next " : "Previous ") + heading);
        arrow.getStyleClass().add("carousel-arrow-btn");
        arrow.visibleProperty().bind(track.widthProperty().greaterThan(scroll.widthProperty().add(1)));
        arrow.managedProperty().bind(arrow.visibleProperty());
        arrow.disableProperty().bind(direction == 1 ? scroll.hvalueProperty().greaterThanOrEqualTo(0.999)
                : scroll.hvalueProperty().lessThanOrEqualTo(0.001));
        arrow.setOnAction(e -> {
            double overflow = track.getWidth() - scroll.getViewportBounds().getWidth();
            if (overflow <= 0) return;
            double stride = track.getChildren().getFirst().getLayoutBounds().getWidth() + track.getSpacing();
            double target = Math.clamp(scroll.getHvalue() + direction * stride / overflow, 0, 1);
            if (AppContext.isReduceMotion()) scroll.setHvalue(target);
            else new Timeline(new KeyFrame(Duration.millis(310),
                    new KeyValue(scroll.hvalueProperty(), target, AnimationUtil.GLIDE))).play();
        });
        return arrow;
    }

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    private String title(Opportunity opp) { return opp.getTitle().replace("[DEMO]", "").strip(); }

    private String organizationAndLocation(Opportunity opp) {
        String org = Objects.toString(opp.getOrganization(), "").strip();
        String place = Objects.toString(opp.getLocation(), "").strip();
        if (opp.isRemote()) {
            if (place.isEmpty() || place.equalsIgnoreCase("Online") || org.endsWith(place.split("/", 2)[0].strip())) {
                place = "Remote";
            } else if (!place.toLowerCase(Locale.ROOT).contains("remote")) {
                place += " · Remote";
            }
        }
        if (org.isEmpty()) return place;
        return place.isEmpty() || org.endsWith(place) ? org : org + "  ·  " + place;
    }
}
