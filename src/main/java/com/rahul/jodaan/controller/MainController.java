package com.rahul.jodaan.controller;

import com.rahul.jodaan.MainApp;
import com.rahul.jodaan.model.NotificationItem;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.JodaanLogo;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.io.IOException;
import java.util.List;

public class MainController {
    private static MainController instance;
    private static String pendingOpportunityTypeFilter;

    @FXML private HBox navigation;
    @FXML private Rectangle navIndicator;
    @FXML private Pane navLogo;
    @FXML private StackPane contentArea;
    @FXML private StackPane toastLayer;
    @FXML private Label toastLabel;
    @FXML private Button navDashboard;
    @FXML private Button navOpportunities;
    @FXML private Button navHackathons;
    @FXML private Button navInternships;
    @FXML private Button navMentors;
    @FXML private Button navResources;
    @FXML private Button navPortfolio;
    @FXML private MenuButton moreMenuBtn;
    @FXML private MenuItem adminItem;
    @FXML private MenuItem dashboardItem;
    @FXML private MenuItem opportunitiesItem;
    @FXML private MenuItem hackathonItem;
    @FXML private MenuItem internshipItem;
    @FXML private MenuItem mentorsItem;
    @FXML private MenuItem resourcesItem;
    @FXML private MenuItem portfolioItem;
    @FXML private Button searchButton;
    @FXML private Button notificationBtn;
    @FXML private Button avatarButton;

    private final PauseTransition toastDelay = new PauseTransition(Duration.seconds(3));
    private final KeyCombination searchShortcut = new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN);
    private ButtonBase activeView;
    private ButtonBase highlighted;
    private Timeline navSlide;

    @FXML
    public void initialize() {
        instance = this;
        navLogo.getChildren().setAll(JodaanLogo.create(32));
        navIndicator.yProperty().bind(navigation.heightProperty().subtract(8));
        navSlide = new Timeline(new KeyFrame(Duration.millis(300),
                new KeyValue(navIndicator.translateXProperty(), 0, AnimationUtil.GLIDE),
                new KeyValue(navIndicator.scaleXProperty(), 1, AnimationUtil.GLIDE)));
        for (Button shortcut : List.of(navDashboard, navOpportunities, navHackathons, navInternships,
                navMentors, navResources, navPortfolio)) {
            shortcut.managedProperty().bind(shortcut.visibleProperty());
        }
        // Desktop (>=1220): all links. Laptop/Tablet-L (900-1219): collapse Hackathons & Internships.
        // Tablet-P (680-899): also collapse Resources & Portfolio. Mobile (<680): collapse all into More menu.
        navHackathons.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(1220));
        navInternships.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(1220));
        navResources.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(900));
        navPortfolio.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(900));
        navDashboard.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(680));
        navOpportunities.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(680));
        navMentors.visibleProperty().bind(navigation.widthProperty().greaterThanOrEqualTo(680));

        dashboardItem.visibleProperty().bind(navDashboard.visibleProperty().not());
        opportunitiesItem.visibleProperty().bind(navOpportunities.visibleProperty().not());
        hackathonItem.visibleProperty().bind(navHackathons.visibleProperty().not());
        internshipItem.visibleProperty().bind(navInternships.visibleProperty().not());
        mentorsItem.visibleProperty().bind(navMentors.visibleProperty().not());
        resourcesItem.visibleProperty().bind(navResources.visibleProperty().not());
        portfolioItem.visibleProperty().bind(navPortfolio.visibleProperty().not());

        navigation.widthProperty().addListener((obs, oldW, newW) -> {
            boolean compact = newW.doubleValue() < 760;
            if (compact) {
                if (!navigation.getStyleClass().contains("nav-compact")) navigation.getStyleClass().add("nav-compact");
                navigation.setSpacing(6);
            } else {
                navigation.getStyleClass().remove("nav-compact");
                navigation.setSpacing(16);
            }
            updateActiveNav(false);
        });
        searchButton.setTooltip(new Tooltip("Search opportunities (" + searchShortcut.getDisplayText() + ")"));
        navigation.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (oldScene != null) oldScene.getAccelerators().remove(searchShortcut);
            if (scene == null) {
                toastDelay.stop();
                resetNavSlide();
                if (instance == this) instance = null;
            } else {
                scene.getAccelerators().put(searchShortcut, this::searchOpportunities);
            }
        });
        toastDelay.setOnFinished(e -> toastLayer.setVisible(false));
        toastLayer.managedProperty().bind(toastLayer.visibleProperty());

        refreshHeader();
        User user = AppContext.auth().getCurrentUser();
        if (AppContext.auth().isAdmin()) showAdmin();
        else if (user != null && "MENTOR".equalsIgnoreCase(user.getRole())) showProfile();
        else showDashboard();
    }

    public static MainController getInstance() { return instance; }

    public static String consumePendingOpportunityTypeFilter() {
        String val = pendingOpportunityTypeFilter;
        pendingOpportunityTypeFilter = null;
        return val;
    }

    public void refreshHeader() {
        User user = AppContext.auth().getCurrentUser();
        adminItem.setVisible(user != null && user.isActive() && AppContext.auth().isAdmin());
        if (user == null) return;
        avatarButton.setText(user.getInitials());
        avatarButton.setTooltip(new Tooltip(user.getName() + " · Profile and settings"));
        long unread = AppContext.users().findNotificationsForUser(user.getId()).stream().filter(n -> !n.isRead()).count();
        notificationBtn.setText(unread == 0 ? "" : String.valueOf(unread));
        notificationBtn.setAccessibleText("Notifications, " + unread + " unread");
        notificationBtn.setTooltip(new Tooltip(notificationBtn.getAccessibleText()));
    }

    @FXML public void showDashboard() { loadView("Dashboard", navDashboard); }
    @FXML public void showOpportunities() { showOpportunitiesByType(null); }
    @FXML public void showHackathons() { showOpportunitiesByType("Hackathon"); }
    @FXML public void showInternships() { showOpportunitiesByType("Internship"); }
    @FXML public void showSources() { loadView("OpportunitySources", moreMenuBtn); }
    @FXML public void showAvsarSimulator() { loadView("AvsarSimulator", moreMenuBtn); }
    @FXML public void showScamShield() { loadView("ScamShield", moreMenuBtn); }
    @FXML public void showMentorTeam() { loadView("MentorTeam", navMentors); }
    @FXML public void showResources() { loadView("Resources", navResources); }
    @FXML public void showPortfolio() { loadView("Portfolio", navPortfolio); }
    @FXML public void showProfile() { loadView("Profile", avatarButton); }

    public void showOpportunitiesByType(String type) {
        pendingOpportunityTypeFilter = type;
        loadView("Opportunities", navOpportunities);
        setOpportunityCategory(type);
    }

    void setOpportunityCategory(String type) {
        activeView = "Hackathons".equalsIgnoreCase(type) || "Hackathon".equalsIgnoreCase(type) ? navHackathons
                : "Internships".equalsIgnoreCase(type) || "Internship".equalsIgnoreCase(type) ? navInternships : navOpportunities;
        updateActiveNav(true);
    }

    @FXML
    private void searchOpportunities() {
        if (activeView != navOpportunities && activeView != navHackathons && activeView != navInternships) {
            showOpportunities();
        }
        if (contentArea.getChildren().getFirst() instanceof ScrollPane pane) {
            pane.setVvalue(pane.getVmin());
            // The scroll pane's skin may not have attached its content yet on first navigation.
            TextField field = (TextField) pane.getContent().lookup("#searchField");
            Platform.runLater(() -> {
                if (field == null || field.getScene() == null) return;
                field.requestFocus();
                field.selectAll();
            });
        }
    }

    @FXML
    public void showAdmin() {
        if (AppContext.auth().isAdmin() && AppContext.auth().getCurrentUser().isActive()) {
            loadView("AdminInsights", moreMenuBtn);
        }
    }

    @FXML
    private void handleShowNotifications() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null) return;
        List<NotificationItem> items = AppContext.users().findNotificationsForUser(user.getId());
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(navigation.getScene().getWindow());
        alert.getDialogPane().getStylesheets().addAll(navigation.getScene().getStylesheets());
        alert.setTitle("Jodaan");
        alert.setHeaderText("Notifications");
        if (items.isEmpty()) {
            alert.setContentText("You have no notifications yet.");
        } else {
            StringBuilder content = new StringBuilder();
            for (NotificationItem item : items) {
                content.append(item.isRead() ? "" : "New · ").append(item.getTitle()).append(" · ")
                        .append(item.getCreatedAt()).append("\n").append(item.getMessage()).append("\n\n");
            }
            TextArea list = new TextArea(content.toString().strip());
            list.setEditable(false);
            list.setWrapText(true);
            list.setPrefRowCount(12);
            alert.getDialogPane().setContent(list);
        }
        alert.showAndWait();
        if (items.stream().anyMatch(n -> !n.isRead())) {
            AppContext.users().markNotificationsRead(user.getId());
            refreshHeader();
        }
    }

    @FXML
    private void handleLogout() {
        AppContext.auth().logout();
        MainApp.showLoginScreen();
    }

    public void showToast(String message) {
        toastLabel.setText(message);
        if (!toastLayer.isVisible()) {
            toastLayer.setVisible(true);
            AnimationUtil.slideToastIn(toastLayer);
        }
        toastDelay.playFromStart();
    }

    private void loadView(String name, ButtonBase activeButton) {
        try {
            Node view = FXMLLoader.load(getClass().getResource("/com/rahul/jodaan/view/" + name + ".fxml"));
            toastDelay.stop();
            toastLayer.setVisible(false);
            contentArea.getChildren().setAll(view);
            AnimationUtil.fadeIn(view, 260);
            activeView = activeButton;
            updateActiveNav(true);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load view " + name, e);
        }
    }

    private void updateActiveNav(boolean animate) {
        if (activeView == null) return;
        ButtonBase selected = activeView.isVisible() ? activeView : navOpportunities;
        if (selected == highlighted) return;
        if (highlighted != null) highlighted.getStyleClass().remove("nav-item-active");
        highlighted = selected;
        selected.getStyleClass().add("nav-item-active");

        // Capture the visible position, even when another tab was clicked mid-slide.
        var previous = navIndicator.getBoundsInParent();
        resetNavSlide();
        // Both button groups sit directly inside the navigation bar. Bind the final
        // position so resizing, including a change of shortcut visibility, stays aligned.
        navIndicator.widthProperty().bind(selected.widthProperty().multiply(0.64));
        navIndicator.xProperty().bind(selected.getParent().layoutXProperty().add(selected.layoutXProperty())
                .add(selected.widthProperty().subtract(navIndicator.widthProperty()).divide(2)));
        if (animate && !AppContext.isReduceMotion() && navigation.getScene() != null
                && previous.getWidth() > 0 && navIndicator.getWidth() > 0) {
            navIndicator.setTranslateX(previous.getCenterX() - navIndicator.getBoundsInParent().getCenterX());
            navIndicator.setScaleX(previous.getWidth() / navIndicator.getWidth());
            navSlide.playFromStart();
        }
    }

    private void resetNavSlide() {
        navSlide.stop();
        navIndicator.setTranslateX(0);
        navIndicator.setScaleX(1);
    }
}
