package com.rahul.jodaan.controller;

import com.rahul.jodaan.MainApp;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.RoleProfileService;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.CoverImage;
import com.rahul.jodaan.util.JodaanLogo;
import com.rahul.jodaan.util.TrustGateModal;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.Subscription;

import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LoginController {
    private static final Logger LOG = Logger.getLogger(LoginController.class.getName());

    @FXML private GridPane loginRoot;
    @FXML private ColumnConstraints photoCol;
    @FXML private ColumnConstraints formCol;
    @FXML private Pane logoContainer;
    @FXML private StackPane campusPhoto;
    @FXML private HBox campusKicker;
    @FXML private Label campusHeadline;
    @FXML private Label campusTagline;
    @FXML private Label campusCopy;
    @FXML private VBox loginCard;
    @FXML private HBox rememberedChipBox;
    @FXML private Label remInitialsLbl;
    @FXML private Label remNameLbl;
    @FXML private Label remEmailLbl;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisibleField;
    @FXML private Button togglePassBtn;
    @FXML private Button loginBtn;
    @FXML private Label statusLabel;
    @FXML private HBox demoBar;

    private RoleProfileService.RememberedUser remembered;
    private Subscription introVisibility = Subscription.EMPTY;
    private final Consumer<User> openWorkspace;

    public LoginController() {
        this(user -> {
            MainApp.showMainLayout();
            AppContext.roleProfile().saveRememberedUser(user);
        });
    }

    LoginController(Consumer<User> openWorkspace) {
        this.openWorkspace = openWorkspace;
    }

    @FXML
    public void initialize() {
        logoContainer.getChildren().setAll(JodaanLogo.create(38));
        if (loginRoot != null && photoCol != null && formCol != null) {
            loginRoot.widthProperty().addListener((obs, ov, nv) -> applyLoginBreakpoint(nv.doubleValue()));
            applyLoginBreakpoint(loginRoot.getWidth());
        }
        CoverImage photo = new CoverImage();
        photo.setImage(AppContext.opportunityImages().loadLocalOrFallback(
                "/com/rahul/jodaan/images/posters/hero-mentor.png", "Mentors"));
        campusPhoto.getChildren().addFirst(photo);
        AnimationUtil.attachParallax(campusPhoto, photo);
        AnimationUtil.attachButtonFeedback(loginBtn);
        if (!AppContext.isReduceMotion()) prepareIntro();
        passwordVisibleField.textProperty().bindBidirectional(passwordField.textProperty());
        passwordField.setOnAction(e -> handleCredentialLogin());
        passwordVisibleField.setOnAction(e -> handleCredentialLogin());
        emailField.setOnAction(e -> activePassword().requestFocus());
        statusLabel.visibleProperty().bind(statusLabel.textProperty().isNotEmpty());
        statusLabel.managedProperty().bind(statusLabel.visibleProperty());
        emailField.textProperty().addListener(obs -> statusLabel.setText(""));
        passwordField.textProperty().addListener(obs -> statusLabel.setText(""));
        demoBar.managedProperty().bind(demoBar.visibleProperty());
        demoBar.setVisible(AppContext.trustGate().getOtpService().isDemoMode());

        remembered = AppContext.roleProfile().loadRememberedUser();
        rememberedChipBox.managedProperty().bind(rememberedChipBox.visibleProperty());
        if (remembered != null) {
            remInitialsLbl.setText(remembered.initials());
            remNameLbl.setText(remembered.name());
            remEmailLbl.setText(remembered.maskedEmail());
            rememberedChipBox.setVisible(true);
        }
        Platform.runLater(emailField::requestFocus);
    }

    private void prepareIntro() {
        // Wait for the actual window so startup and layout time don't consume the animation.
        introVisibility = campusPhoto.sceneProperty().flatMap(Scene::windowProperty)
                .flatMap(Window::showingProperty).orElse(false).subscribe((previous, showing) -> {
                    if (!showing) return;
                    if (!AppContext.isReduceMotion()) playIntro();
                });
    }

    // The opening wipe covers only the photo. The form is ready for input immediately.
    Timeline playIntro() {
        introVisibility.unsubscribe();
        Timeline intro = new Timeline();
        Label base = new Label("Jodaan");
        base.setOpacity(0.16);
        Label ink = new Label(base.getText());
        Scale fill = new Scale(0, 1);
        clipForReveal(ink, fill);
        Pane mark = new Pane(JodaanLogo.create(76, intro));
        mark.setPrefSize(76, 76);
        mark.setMaxSize(76, 76);
        HBox cover = new HBox(14, mark, new StackPane(base, ink));
        cover.setAlignment(Pos.CENTER);
        cover.setMouseTransparent(true);
        cover.getStyleClass().add("opening-cover");
        Scale wipe = new Scale(1, 1);
        clipForReveal(cover, wipe);
        campusPhoto.getChildren().add(cover);

        intro.getKeyFrames().addAll(
                new KeyFrame(Duration.millis(480),
                        new KeyValue(fill.xProperty(), 1, AnimationUtil.GLIDE),
                        new KeyValue(wipe.yProperty(), 1)),
                new KeyFrame(Duration.millis(1080),
                        new KeyValue(wipe.yProperty(), 0, Interpolator.SPLINE(0.7, 0, 0.2, 1))));
        AnimationUtil.reveal(intro, campusKicker, 690, 8);
        AnimationUtil.reveal(intro, campusHeadline, 760, 15);
        AnimationUtil.reveal(intro, campusTagline, 830, 15);
        AnimationUtil.reveal(intro, campusCopy, 900, 7);
        introVisibility = campusPhoto.sceneProperty().subscribe((before, after) -> {
            if (after == null) {
                intro.pause();
                intro.jumpTo(intro.getTotalDuration());
                finishIntro(cover);
            }
        });
        intro.setOnFinished(e -> finishIntro(cover));
        intro.play();
        return intro;
    }

    private void finishIntro(HBox cover) {
        introVisibility.unsubscribe();
        introVisibility = Subscription.EMPTY;
        campusPhoto.getChildren().remove(cover);
    }

    private static void clipForReveal(Region node, Scale scale) {
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(node.widthProperty());
        clip.heightProperty().bind(node.heightProperty());
        clip.getTransforms().add(scale);
        node.setClip(clip);
    }

    private TextField activePassword() {
        return passwordVisibleField.isVisible() ? passwordVisibleField : passwordField;
    }

    private void applyLoginBreakpoint(double width) {
        if (width <= 0) return;
        boolean mobile = width < 780;
        campusPhoto.setVisible(!mobile);
        campusPhoto.setManaged(!mobile);
        photoCol.setPercentWidth(mobile ? 0 : 52);
        formCol.setPercentWidth(mobile ? 100 : 48);
        if (mobile) {
            if (!loginRoot.getStyleClass().contains("compact-login")) loginRoot.getStyleClass().add("compact-login");
        } else {
            loginRoot.getStyleClass().remove("compact-login");
        }
    }

    @FXML
    private void handleTogglePassword() {
        TextField oldField = activePassword();
        int anchor = oldField.getAnchor();
        int caret = oldField.getCaretPosition();
        boolean show = !passwordVisibleField.isVisible();
        passwordVisibleField.setVisible(show);
        passwordVisibleField.setManaged(show);
        passwordField.setVisible(!show);
        passwordField.setManaged(!show);
        togglePassBtn.setText(show ? "Hide" : "Show");
        activePassword().requestFocus();
        activePassword().selectRange(anchor, caret);
    }

    @FXML
    private void handleUseRemembered() {
        if (remembered == null) return;
        emailField.setText(remembered.email());
        passwordField.clear();
        activePassword().requestFocus();
    }

    @FXML
    private void handleRemoveRemembered() {
        if (remembered != null && remembered.email().equalsIgnoreCase(emailField.getText().trim())) {
            emailField.clear();
            passwordField.clear();
        }
        AppContext.roleProfile().clearRememberedUser();
        remembered = null;
        rememberedChipBox.setVisible(false);
        emailField.requestFocus();
    }

    @FXML
    private void handleStudentDemo() {
        signIn("rahul@gecjamui.ac.in", "demo123", "STUDENT");
    }

    @FXML
    private void handleMentorDemo() {
        signIn("aditya.alumni@bcebhagalpur.ac.in", "demo123", "MENTOR");
    }

    @FXML
    private void handleCredentialLogin() {
        if (loginBtn.isDisabled()) return;
        String identifier = emailField.getText().trim();
        if (identifier.isEmpty()) {
            statusLabel.setText("Enter your college email or registration number.");
            emailField.requestFocus();
            return;
        }
        if (passwordField.getText().isBlank()) {
            statusLabel.setText("Enter your password.");
            activePassword().requestFocus();
            return;
        }
        signIn(identifier, passwordField.getText(), null);
    }

    private void signIn(String identifier, String password, String demoRole) {
        if (loginBtn.isDisabled()) return;
        if (demoRole != null && (!demoBar.isVisible() || !AppContext.trustGate().getOtpService().isDemoMode())) return;
        loginBtn.setDisable(true);
        try {
            User user = AppContext.trustGate().loginWithCredentials(identifier, password);
            if (demoRole != null && !demoRole.equalsIgnoreCase(user.getRole())) {
                throw new IllegalStateException("This demo account is unavailable.");
            }
            AppContext.auth().setSessionUser(user);
            routeAfterLogin(user);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            AppContext.auth().logout();
            statusLabel.setText(ex.getMessage());
            activePassword().requestFocus();
            activePassword().selectAll();
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Unable to open session", ex);
            AppContext.auth().logout();
            statusLabel.setText("Couldn’t open your account. Please try again.");
        } finally {
            loginBtn.setDisable(false);
        }
    }

    private void routeAfterLogin(User user) {
        if (user == null) {
            statusLabel.setText("Couldn’t load this account. Please sign in again.");
            return;
        }
        try {
            openWorkspace.accept(user);
        } catch (RuntimeException ex) {
            // Both activation and password sign-in establish a session before loading the workspace.
            AppContext.auth().logout();
            LOG.log(Level.WARNING, "Unable to open workspace", ex);
            statusLabel.setText("Couldn’t open your account. Please try again.");
            return;
        }
        passwordField.clear();
    }

    @FXML private void handleStudentActivation() {
        TrustGateModal.showStudentActivationModal(() -> routeAfterLogin(AppContext.auth().getCurrentUser()));
    }

    @FXML private void handleForgotPassword() { TrustGateModal.showForgotPasswordModal(); }
    @FXML private void handleMentorApply() { TrustGateModal.showMentorApplicationModal(); }

    @FXML
    private void handleHelp() {
        Alert help = new Alert(Alert.AlertType.INFORMATION);
        help.initOwner(loginCard.getScene().getWindow());
        help.getDialogPane().getStylesheets().addAll(loginCard.getScene().getStylesheets());
        help.setTitle("Jodaan");
        help.setHeaderText("Sign-in help");
        help.setContentText("Students can activate their account with a registration number and a code sent to their college email.\n\n"
                + "Use Forgot password to reset your password with a one-time code.\n\n"
                + "Teachers, alumni and industry mentors can apply for approval using Apply as a mentor."
                + (demoBar.isVisible() ? "\n\nStudent demo opens Rahul’s dashboard. Mentor demo opens Aditya’s mentor profile and session tools." : ""));
        help.showAndWait();
    }
}
