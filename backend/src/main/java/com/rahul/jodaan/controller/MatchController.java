package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.MatchRequest;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.FlowCard;
import com.rahul.jodaan.util.MentorProfileModal;
import com.rahul.jodaan.util.MyBookingsAndSlotsModal;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Editorial Mentor & Team Marketplace screen with goal chips, 3/2-column responsive cards,
 * 4:3 soft-gradient initials visual header, and mentor detail modal.
 */
public class MatchController {

    private static final String[] GOAL_OPTIONS = {
            "All Goals", "Internship guidance", "DSA help",
            "GenAI project", "Hackathon team", "UI design", "Resume review"
    };

    private static final String[] CARD_GRADIENTS = {
            "linear-gradient(to bottom right, -jd-cream, -jd-butter)",
            "linear-gradient(to bottom right, -jd-cream, #C9D9C0)",
            "linear-gradient(to bottom right, -jd-cream, #EDBEA5)",
            "linear-gradient(to bottom right, -jd-cream, #DCC6AA)"
    };

    private static final String[] AVATAR_COLORS = {
            "-jd-cocoa", "-jd-good", "#904326", "-jd-warn"
    };

    @FXML private ScrollPane rootScroll;
    @FXML private Button myBookingsButton;
    @FXML private Button manageSlotsButton;
    @FXML private Label introLabel;
    @FXML private FlowPane filters;
    @FXML private Button clearFilters;
    @FXML private VBox mentorSection;
    @FXML private VBox teammateSection;
    @FXML private FlowPane goalChipsPane;
    @FXML private ComboBox<String> mentorTypeFilter;
    @FXML private ComboBox<String> mentorPriceFilter;
    @FXML private ComboBox<String> mentorLangFilter;
    @FXML private FlowPane mentorsGrid;
    @FXML private FlowPane teammatesGrid;
    @FXML private Label teammatesHeading;
    @FXML private VBox requestsContainer;
    @FXML private Label requestFeedbackLabel;

    private String selectedGoal = "All Goals";
    private double currentCardWidth = 310;
    private boolean resetting;

    @FXML
    public void initialize() {
        User user = AppContext.auth().getCurrentUser();
        boolean student = MyBookingsAndSlotsModal.canViewStudentBookings(user);
        boolean mentor = MyBookingsAndSlotsModal.canManageSessions(user);
        setShown(manageSlotsButton, mentor);
        for (Node element : List.of(myBookingsButton, filters, goalChipsPane, mentorSection, teammateSection)) {
            setShown(element, student);
        }
        if (!student) {
            introLabel.setText(mentor ? "Manage your availability and check your session requests."
                    : "Personalized recommendations are available to students with an active profile.");
            if (user != null) loadRequests(user.getId());
            return;
        }
        String requested = AppContext.consumeRequestedMentorGoal();
        if (requested != null) {
            selectedGoal = requested;
        }
        boolean focusTeam = AppContext.consumeFocusTeammates();
        if (focusTeam && teammatesHeading != null) {
            teammatesHeading.setText("Hackathon teammates — recommended for you");
        }

        mentorsGrid.widthProperty().addListener((obs, o, newW) -> {
            double w = newW.doubleValue();
            if (w > 200) {
                int cols = w >= 820 ? 3 : 2;
                double cardW = Math.floor((w - (cols - 1) * 20.0 - 4.0) / cols);
                if (cardW != currentCardWidth) {
                    currentCardWidth = Math.max(250, cardW);
                    updateCardWidths(mentorsGrid);
                    updateCardWidths(teammatesGrid);
                }
            }
        });

        if (mentorTypeFilter != null) {
            mentorTypeFilter.getItems().setAll("All Mentor Types", "Verified Faculty Mentor", "Verified Alumni Mentor", "Verified Industry Mentor", "Senior Student Mentor");
            mentorTypeFilter.getSelectionModel().selectFirst();
            mentorTypeFilter.setOnAction(e -> refreshAll());
        }
        if (mentorPriceFilter != null) {
            mentorPriceFilter.getItems().setAll("All Pricing", "Free Only", "Paid Only");
            mentorPriceFilter.getSelectionModel().selectFirst();
            mentorPriceFilter.setOnAction(e -> refreshAll());
        }
        if (mentorLangFilter != null) {
            mentorLangFilter.getItems().setAll("All Languages", "Hinglish", "English", "Hindi");
            mentorLangFilter.getSelectionModel().selectFirst();
            mentorLangFilter.setOnAction(e -> refreshAll());
        }

        buildGoalChips();
        refreshAll();
    }

    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    @FXML
    private void resetFilters() {
        resetting = true;
        selectedGoal = GOAL_OPTIONS[0];
        for (ComboBox<String> filter : List.of(mentorTypeFilter, mentorPriceFilter, mentorLangFilter)) {
            filter.getSelectionModel().selectFirst();
        }
        resetting = false;
        buildGoalChips();
        refreshAll();
    }

    @FXML
    private void handleOpenMyBookings() {
        MyBookingsAndSlotsModal.showStudentBookings();
    }

    @FXML
    private void handleOpenMentorManager() {
        MyBookingsAndSlotsModal.showMentorManager();
    }

    private void updateCardWidths(FlowPane grid) {
        for (javafx.scene.Node n : grid.getChildren()) {
            if (n instanceof VBox box) {
                box.setPrefWidth(currentCardWidth);
                box.setMaxWidth(currentCardWidth);
            }
        }
    }

    private void buildGoalChips() {
        goalChipsPane.getChildren().clear();
        for (String goal : GOAL_OPTIONS) {
            Button chip = new Button(goal);
            chip.getStyleClass().add("goal-chip");
            if (goal.equalsIgnoreCase(selectedGoal)) {
                chip.getStyleClass().add("goal-chip-active");
            }
            chip.setOnAction(e -> {
                selectedGoal = goal;
                buildGoalChips();
                refreshAll();
            });
            AnimationUtil.attachButtonFeedback(chip);
            goalChipsPane.getChildren().add(chip);
        }
    }

    private void refreshAll() {
        if (resetting) return;
        User user = AppContext.auth().getCurrentUser();
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        if (user == null) return;

        mentorsGrid.getChildren().clear();
        teammatesGrid.getChildren().clear();

        if (profile == null) return;
        clearFilters.setDisable("All Goals".equals(selectedGoal) && mentorTypeFilter.getSelectionModel().getSelectedIndex() == 0
                && mentorPriceFilter.getSelectionModel().getSelectedIndex() == 0 && mentorLangFilter.getSelectionModel().getSelectedIndex() == 0);

        List<MatchRecommendation> mentors = new ArrayList<>(AppContext.mentors().recommendMentors(profile));
        List<MatchRecommendation> teammates = new ArrayList<>(AppContext.mentors().recommendTeammates(profile));

        if (!"All Goals".equals(selectedGoal)) {
            mentors.removeIf(rec -> !matchesGoal(rec, selectedGoal));
            teammates.removeIf(rec -> !matchesGoal(rec, selectedGoal));

            String key = selectedGoal.toLowerCase(Locale.ROOT);
            mentors.sort(Comparator.comparingInt((MatchRecommendation r) -> goalBoost(r, key) + r.getMatchScore()).reversed());
            teammates.sort(Comparator.comparingInt((MatchRecommendation r) -> goalBoost(r, key) + r.getMatchScore()).reversed());
        }

        int idx = 0;
        String typeF = mentorTypeFilter != null ? mentorTypeFilter.getValue() : "All Mentor Types";
        String priceF = mentorPriceFilter != null ? mentorPriceFilter.getValue() : "All Pricing";
        String langF = mentorLangFilter != null ? mentorLangFilter.getValue() : "All Languages";

        for (MatchRecommendation rec : mentors) {
            Mentor rich = rec.getMentor();
            if (typeF != null && !"All Mentor Types".equals(typeF) && !typeF.equalsIgnoreCase(rich.getMentorType())) continue;
            if ("Free Only".equals(priceF) && rich.getPriceInr() > 0) continue;
            if ("Paid Only".equals(priceF) && rich.getPriceInr() <= 0) continue;
            if (langF != null && !"All Languages".equals(langF) && (rich.getLanguage() == null
                    || !rich.getLanguage().toLowerCase(Locale.ROOT).contains(langF.toLowerCase(Locale.ROOT)))) continue;
            mentorsGrid.getChildren().add(buildMentorCard(user.getId(), rec, idx++));
        }

        int teamLimit = Math.min(6, teammates.size());
        for (int i = 0; i < teamLimit; i++) {
            teammatesGrid.getChildren().add(buildTeammateCard(user.getId(), teammates.get(i), i));
        }

        if (mentorsGrid.getChildren().isEmpty()) emptyMessage(mentorsGrid, "No mentors match these filters. Try another goal or reset filters.");
        if (teammatesGrid.getChildren().isEmpty()) emptyMessage(teammatesGrid, "No teammate matches for this goal. Try a different goal.");
        AnimationUtil.staggerCards(mentorsGrid.getChildren());
        AnimationUtil.staggerCards(teammatesGrid.getChildren());
        loadRequests(user.getId());
    }

    private void emptyMessage(FlowPane grid, String message) {
        Label empty = new Label(message);
        empty.getStyleClass().addAll("soft-box", "body-text");
        empty.setWrapText(true);
        grid.getChildren().add(empty);
    }

    private boolean matchesGoal(MatchRecommendation rec, String goal) {
        String hay = (rec.getTitle() + " " + rec.getSubtitle() + " " + String.join(" ", rec.getReasons())).toLowerCase(Locale.ROOT);
        if (rec.getMentor() != null) {
            hay += " " + String.join(" ", rec.getMentor().getSkills()).toLowerCase(Locale.ROOT);
            hay += (" " + rec.getMentor().getTopics() + " " + rec.getMentor().getMentorType()).toLowerCase(Locale.ROOT);
        }
        if (rec.getTeammate() != null) {
            hay += " " + String.join(" ", rec.getTeammate().getHaveSkills()).toLowerCase(Locale.ROOT)
                   + " " + String.join(" ", rec.getTeammate().getNeedSkills()).toLowerCase(Locale.ROOT)
                   + " " + (rec.getTeammate().getGoal() == null ? "" : rec.getTeammate().getGoal().toLowerCase(Locale.ROOT));
        }

        return switch (goal) {
            case "Internship guidance" -> hay.contains("intern") || hay.contains("backend") || hay.contains("cloud") || hay.contains("spring");
            case "DSA help" -> hay.contains("dsa") || hay.contains("java") || hay.contains("coding") || hay.contains("python");
            case "GenAI project" -> hay.contains("genai") || hay.contains("ai") || hay.contains("machine learning") || hay.contains("rag") || hay.contains("research");
            case "Hackathon team" -> hay.contains("hackathon") || hay.contains("react") || hay.contains("ui") || hay.contains("iot") || hay.contains("android");
            case "UI design" -> hay.contains("ui") || hay.contains("figma") || hay.contains("design") || hay.contains("react");
            case "Resume review" -> hay.contains("resume") || hay.contains("alumni") || hay.contains("placement") || hay.contains("interview");
            default -> true;
        };
    }

    private int goalBoost(MatchRecommendation rec, String goalLower) {
        String hay = (rec.getTitle() + " " + rec.getSubtitle() + " " + String.join(" ", rec.getReasons())).toLowerCase(Locale.ROOT);
        if (rec.getMentor() != null) {
            hay += " " + String.join(" ", rec.getMentor().getSkills()).toLowerCase(Locale.ROOT);
        }
        if (rec.getTeammate() != null) {
            hay += " " + String.join(" ", rec.getTeammate().getHaveSkills()).toLowerCase(Locale.ROOT);
        }
        int boost = 0;
        for (String token : goalLower.split("[\\s/]+")) {
            if (token.length() >= 2 && hay.contains(token)) boost += 25;
        }
        return boost;
    }

    private VBox buildMentorCard(int currentUserId, MatchRecommendation rec, int colorIdx) {
        Mentor m = rec.getMentor();
        VBox card = new FlowCard(12);
        card.getStyleClass().add("mentor-card");
        card.setPrefWidth(currentCardWidth);
        card.setMaxWidth(currentCardWidth);

        // Top 4:3 Soft-Gradient Visual Area with Centered Avatar & Availability Pill
        StackPane visualArea = new StackPane();
        visualArea.setPrefHeight(150);
        visualArea.setMinHeight(150);
        visualArea.setStyle("-fx-background-color: " + CARD_GRADIENTS[colorIdx % CARD_GRADIENTS.length]
                + "; -fx-background-radius: 16; -fx-padding: 12;");

        Label avatar = new Label(initials(m.getName()));
        avatar.getStyleClass().add("avatar-circle-lg");
        avatar.setStyle("-fx-background-color: " + AVATAR_COLORS[colorIdx % AVATAR_COLORS.length] + ";");

        Label availPill = new Label(m.getAvailableSlots() > 0 ? "Offers sessions" : "No open slots");
        availPill.getStyleClass().add(m.getAvailableSlots() > 0 ? "badge-success" : "badge-warning");
        StackPane.setAlignment(availPill, Pos.TOP_LEFT);

        Label scorePill = new Label(rec.getMatchScore() + "% match");
        scorePill.getStyleClass().add("badge-neutral");
        StackPane.setAlignment(scorePill, Pos.TOP_RIGHT);

        // Subtle geometric pattern rings inside visual area
        Circle ring1 = new Circle(42, Color.TRANSPARENT);
        ring1.setStyle("-fx-stroke: -jd-line;");
        ring1.setStrokeWidth(1.2);
        Circle ring2 = new Circle(58, Color.TRANSPARENT);
        ring2.setStyle("-fx-stroke: -jd-line;");
        ring2.setStrokeWidth(1.0);

        visualArea.getChildren().addAll(ring2, ring1, avatar, availPill, scorePill);

        // Identity
        VBox info = new VBox(3);
        Label name = new Label(m.getName());
        name.setWrapText(true);
        name.setStyle("-fx-font-weight: 600; -fx-font-size: 18px; -fx-text-fill: -jd-cocoa;");

        Label college = new Label("✓ " + m.getMentorType() + "\n" + m.getCollegeName());
        college.setWrapText(true);
        college.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-ink;");

        Label ratingMeta = new Label(String.format("★ %.1f (%d %s)  •  %s%n%s",
                m.getRating(), m.getTotalReviews(), m.getTotalReviews() == 1 ? "review" : "reviews", m.getPriceDisplay(),
                m.getLanguage().replaceAll(",\\s*", ", ")));
        ratingMeta.setWrapText(true);
        ratingMeta.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: -jd-good;");
        info.getChildren().addAll(name, college, ratingMeta);

        FlowPane skills = new FlowPane(6, 6);
        int skLimit = Math.min(3, m.getSkills().size());
        for (int i = 0; i < skLimit; i++) {
            Label chip = new Label(m.getSkills().get(i));
            chip.getStyleClass().add("skill-chip");
            skills.getChildren().add(chip);
        }

        VBox reasons = new VBox(3);
        int rLimit = Math.min(2, rec.getReasons().size());
        for (int i = 0; i < rLimit; i++) {
            Label rl = new Label("• " + rec.getReasons().get(i));
            rl.setWrapText(true);
            rl.getStyleClass().add("muted-text");
            reasons.getChildren().add(rl);
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button reqBtn = new Button("View profile and availability");
        reqBtn.getStyleClass().add("primary-button");
        reqBtn.setMaxWidth(Double.MAX_VALUE);
        AnimationUtil.attachButtonFeedback(reqBtn);
        reqBtn.setOnAction(e -> {
            e.consume();
            MentorProfileModal.show(m.getId(), this::refreshAll);
        });

        card.getChildren().addAll(visualArea, info, skills, reasons, spacer, reqBtn);
        AnimationUtil.attachHoverLift(card, visualArea);
        card.setOnMouseClicked(e -> {
            if (!e.isStillSincePress() || e.getButton() != javafx.scene.input.MouseButton.PRIMARY) return;
            for (Node node = e.getPickResult().getIntersectedNode(); node != null && node != card; node = node.getParent()) {
                if (node == reqBtn) return;
            }
            MentorProfileModal.show(m.getId(), this::refreshAll);
        });
        return card;
    }

    private VBox buildTeammateCard(int currentUserId, MatchRecommendation rec, int colorIdx) {
        StudentProfile peer = rec.getTeammate();
        VBox card = new FlowCard(12);
        card.getStyleClass().add("mentor-card");
        card.setPrefWidth(currentCardWidth);
        card.setMaxWidth(currentCardWidth);

        HBox top = new HBox(12);
        top.setAlignment(Pos.CENTER_LEFT);
        Label avatar = new Label(initials(peer.getUserName()));
        avatar.getStyleClass().add("avatar-circle");
        avatar.setStyle("-fx-min-width: 46; -fx-min-height: 46; -fx-max-width: 46; -fx-max-height: 46; -fx-background-color: "
                + AVATAR_COLORS[(colorIdx + 1) % AVATAR_COLORS.length] + ";");

        VBox idBox = new VBox(2);
        HBox.setHgrow(idBox, Priority.ALWAYS);
        Label name = new Label(peer.getUserName());
        name.setStyle("-fx-font-weight: 600; -fx-font-size: 17px; -fx-text-fill: -jd-cocoa;");
        Label meta = new Label(peer.getBranch() + " Year " + peer.getYear() + " • " + peer.getCollegeName());
        meta.setWrapText(true);
        meta.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;");
        idBox.getChildren().addAll(name, meta);

        Label score = new Label(rec.getMatchScore() + "%");
        score.setMinWidth(Region.USE_PREF_SIZE);
        score.getStyleClass().add("badge-success");
        top.getChildren().addAll(avatar, idBox, score);

        // Two labeled chip groups: Skills offered & Skills needed
        VBox offeredBox = new VBox(5);
        Label offLbl = new Label("Skills offered");
        offLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 600; -fx-text-fill: -jd-muted;");
        FlowPane offPane = new FlowPane(6, 6);
        for (String s : peer.getHaveSkills()) {
            Label c = new Label(s);
            c.getStyleClass().add("skill-chip");
            offPane.getChildren().add(c);
        }
        offeredBox.getChildren().addAll(offLbl, offPane);

        VBox neededBox = new VBox(5);
        Label needLbl = new Label("Skills needed");
        needLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 600; -fx-text-fill: -jd-muted;");
        FlowPane needPane = new FlowPane(6, 6);
        for (String n : peer.getNeedSkills()) {
            Label c = new Label(n);
            c.getStyleClass().add("badge-warning");
            needPane.getChildren().add(c);
        }
        neededBox.getChildren().addAll(needLbl, needPane);

        Label reason = new Label(rec.getReasons().isEmpty() ? "Complementary hackathon peer" : rec.getReasons().get(0));
        reason.setWrapText(true);
        reason.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button reqBtn = new Button("Send team request");
        reqBtn.getStyleClass().add("secondary-button");
        reqBtn.setMaxWidth(Double.MAX_VALUE);
        AnimationUtil.attachButtonFeedback(reqBtn);
        reqBtn.setOnAction(e -> promptAndSend(currentUserId, peer.getUserId(), peer.getUserName(), "Hackathon Teammate"));

        card.getChildren().addAll(top, offeredBox, neededBox, reason, spacer, reqBtn);
        AnimationUtil.attachHoverLift(card, null);
        return card;
    }

    private void openMentorDetailModal(int currentUserId, MatchRecommendation rec) {
        Mentor m = rec.getMentor();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.getDialogPane().getStylesheets().addAll(rootScroll.getScene().getStylesheets());
        dialog.setTitle(m.getName());
        dialog.setHeaderText(m.getName() + " • " + m.getCollegeName());

        VBox content = new VBox(10);
        content.setPrefWidth(440);
        content.getChildren().addAll(
                new Label("Expertise: " + m.getExpertise()),
                new Label("Language: " + m.getLanguage() + "  |  Rating: ★ " + m.getRating() + "  |  " + m.getAvailableSlots() + " slots open"),
                new Label("Skills: " + String.join(", ", m.getSkills())),
                new Label("Match reasons (" + rec.getMatchScore() + "%):\n• " + String.join("\n• ", rec.getReasons()))
        );
        for (javafx.scene.Node n : content.getChildren()) {
            if (n instanceof Label l) l.setWrapText(true);
        }

        ButtonType requestBtnType = new ButtonType("Request mentorship", ButtonType.OK.getButtonData());
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(requestBtnType, ButtonType.CLOSE);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == requestBtnType) {
            promptAndSend(currentUserId, m.getUserId(), m.getName(), "Mentor Guidance");
        }
    }

    private void promptAndSend(int senderId, int receiverId, String targetName, String purpose) {
        TextInputDialog dialog = new TextInputDialog("Hi " + targetName + ", let's connect on Jodaan!");
        dialog.getDialogPane().getStylesheets().addAll(rootScroll.getScene().getStylesheets());
        dialog.setTitle("Send " + purpose + " Request");
        dialog.setHeaderText("Send a message to " + targetName);
        dialog.setContentText("Message:");
        Optional<String> result = dialog.showAndWait();
        result.ifPresent(msg -> {
            AppContext.mentors().sendMatchRequest(senderId, receiverId, purpose, msg);
            requestFeedbackLabel.setText("Request sent to " + targetName);
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast(purpose + " request sent to " + targetName);
            }
            loadRequests(senderId);
        });
    }

    private void loadRequests(int userId) {
        requestsContainer.getChildren().clear();
        List<MatchRequest> list = AppContext.mentors().getRequestsForUser(userId);
        if (list.isEmpty()) {
            requestsContainer.getChildren().add(new Label("No match requests yet."));
            return;
        }
        for (MatchRequest req : list) {
            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("soft-box");
            row.setStyle("-fx-padding: 12 16;");

            boolean isIncoming = req.getReceiverId() == userId;
            String direction = isIncoming ? "From " + req.getSenderName() : "To " + req.getReceiverName();

            VBox info = new VBox(2);
            Label title = new Label(direction + " • " + req.getPurpose());
            title.setStyle("-fx-font-weight: 600; -fx-font-size: 13.5px; -fx-text-fill: -jd-cocoa;");
            Label msg = new Label(req.getMessage() + " (" + req.getCreatedAt() + ")");
            msg.setWrapText(true);
            msg.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;");
            info.getChildren().addAll(title, msg);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label status = new Label(req.getStatus());
            status.getStyleClass().add("ACCEPTED".equals(req.getStatus()) ? "badge-success"
                    : ("DECLINED".equals(req.getStatus()) ? "badge-danger" : "badge-warning"));

            row.getChildren().addAll(info, spacer, status);

            if (isIncoming && "PENDING".equals(req.getStatus())) {
                Button accept = new Button("Accept");
                accept.getStyleClass().add("primary-button");
                accept.setOnAction(e -> {
                    AppContext.mentors().respondToRequest(req.getId(), "ACCEPTED");
                    if (MainController.getInstance() != null) {
                        MainController.getInstance().showToast("Request accepted");
                    }
                    loadRequests(userId);
                });
                Button decline = new Button("Decline");
                decline.getStyleClass().add("compact-secondary-button");
                decline.setOnAction(e -> {
                    AppContext.mentors().respondToRequest(req.getId(), "DECLINED");
                    loadRequests(userId);
                });
                row.getChildren().addAll(accept, decline);
            }
            requestsContainer.getChildren().add(row);
        }
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "JD";
        String cleaned = name.replaceFirst("^(Er\\.|Dr\\.|Prof\\.)\\s+", "").trim();
        String[] parts = cleaned.split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }
}
