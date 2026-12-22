package com.rahul.jodaan.controller;

import com.rahul.jodaan.MainApp;
import com.rahul.jodaan.model.Achievement;
import com.rahul.jodaan.model.MaskedPaymentMethod;
import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorReview;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.RoleProfileService;
import com.rahul.jodaan.service.SimulatedPaymentService;
import com.rahul.jodaan.util.DateFormatter;
import com.rahul.jodaan.util.FlowCard;
import com.rahul.jodaan.util.MentorProfileModal;
import com.rahul.jodaan.util.MyBookingsAndSlotsModal;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/**
 * Role-Based Profile Controller supporting Student, Mentor (Pending/Approved),
 * Dual-Role Senior Student Mentor (Student View <-> Mentor View), and Admin/TPO.
 */
public class ProfileController {

    private static final String[] STUDENT_TABS = {
            "About", "Resume / Proof", "Applications", "Bookings", "Payments", "Settings"
    };
    private static final String[] MENTOR_TABS = {
            "About", "Availability & sessions", "Reviews", "Earnings", "Settings"
    };
    private static final String[] ADMIN_TABS = {
            "Overview", "Settings"
    };

    @FXML private VBox profileHeader;
    @FXML private Button coverButton;
    @FXML private Button photoButton;
    @FXML private StackPane coverBannerPane;
    @FXML private Label avatarInitialsLabel;
    @FXML private ImageView avatarImageView;
    @FXML private Label profileNameLabel;
    @FXML private Label roleBadgeLabel;
    @FXML private Label statusChipLabel;
    @FXML private Label locationMetaLabel;
    @FXML private FlowPane linksFlowPane;
    @FXML private HBox dualRoleSwitchBox;
    @FXML private Button switchStudentBtn;
    @FXML private Button switchMentorBtn;
    @FXML private Button publicPreviewBtn;
    @FXML private Label completenessLabel;
    @FXML private ProgressBar completenessBar;
    @FXML private FlowPane profileTabBar;
    @FXML private Label feedbackBanner;
    @FXML private VBox tabContentContainer;

    private RoleProfileService.ProfileMode activeMode = RoleProfileService.ProfileMode.STUDENT;
    private String activeTab = "About";
    private int coverIndex;
    private static final List<String> COVER_THEMES = List.of("CRIMSON", "TEAL", "AMBER");

    private static final String[] COVER_GRADIENTS = {
            "linear-gradient(to right, -jd-cocoa, #A64E32, #E8AC75)",
            "linear-gradient(to right, #264940, #527663, #C9D9C0)",
            "linear-gradient(to right, -jd-warn, #CD8C3C, -jd-butter)"
    };

    @FXML
    public void initialize() {
        User u = AppContext.auth().getCurrentUser();
        if (u == null || u.isGuest()) {
            profileHeader.setManaged(false);
            profileHeader.setVisible(false);
            renderMentorActionTab("Guest profile",
                    "Sign in to add skills, save your achievements and manage your bookings.",
                    "Sign in", this::handleLogout);
            return;
        }

        activeMode = AppContext.roleProfile().resolveDefaultMode(u);
        if ("ADMIN".equalsIgnoreCase(u.getRole())) {
            activeTab = "Overview";
        } else {
            activeTab = "About";
        }
        renderHeaderAndTabs();
        renderActiveTabContent();
    }

    private void renderHeaderAndTabs() {
        User u = AppContext.auth().getCurrentUser();
        if (u == null) return;

        boolean dual = AppContext.roleProfile().isDualRoleSeniorMentor(u);
        dualRoleSwitchBox.setVisible(dual);
        dualRoleSwitchBox.setManaged(dual);
        switchStudentBtn.setDisable(activeMode == RoleProfileService.ProfileMode.STUDENT);
        switchMentorBtn.setDisable(activeMode == RoleProfileService.ProfileMode.MENTOR);
        feedbackBanner.setVisible(false);
        feedbackBanner.setManaged(false);
        linksFlowPane.getChildren().clear();
        completenessLabel.setTooltip(null);
        boolean editable = false;
        String theme = "CRIMSON";

        profileNameLabel.setText(u.getName());
        avatarInitialsLabel.setText(u.getInitials());

        String photoPath = null;
        if (activeMode == RoleProfileService.ProfileMode.STUDENT) {
            StudentProfile sp = AppContext.auth().getCurrentProfile();
            if (sp != null) {
                editable = true;
                theme = sp.getCoverTheme();
                photoPath = sp.getPhotoPath();
                roleBadgeLabel.setText(u.isVerifiedStudent() || dual ? "Verified student" : "Student");
                roleBadgeLabel.getStyleClass().setAll("badge-success");
                statusChipLabel.setText(sp.getStatusBadge() != null ? sp.getStatusBadge() : "Looking for Internship");
                locationMetaLabel.setText(u.getCollegeName() + " • " + sp.getBranch() + " • Year " + sp.getYear() + " • " + sp.getDistrict());
                RoleProfileService.CompletenessReport rep = AppContext.roleProfile().calculateStudentCompleteness(sp);
                completenessLabel.setText("Profile Completeness: " + rep.percent() + "%");
                completenessBar.setProgress(rep.percent() / 100.0);
                if (!rep.missingItems().isEmpty()) {
                    completenessLabel.setTooltip(new Tooltip(String.join("\n", rep.missingItems())));
                }
                renderHeaderLinks(sp.getGithubUrl(), sp.getLinkedinUrl(), sp.getPortfolioUrl(), null);
                addLinkChip("Coding profile", sp.getLeetcodeUrl());
            } else {
                roleBadgeLabel.setText("Student");
                statusChipLabel.setText("Profile unavailable");
                locationMetaLabel.setText(u.getCollegeName());
                completenessLabel.setText("Ask your college to check your account");
                completenessBar.setProgress(0);
            }
        } else if (activeMode == RoleProfileService.ProfileMode.MENTOR) {
            Mentor m = AppContext.mentorBooking().getMentorForUser(u.getId());
            boolean approved = m != null && "APPROVED".equalsIgnoreCase(m.getVerifiedStatus())
                    && !needsApproval(u);
            roleBadgeLabel.setText(approved ? m.getMentorType() : mentorStatus(u));
            roleBadgeLabel.getStyleClass().setAll(approved ? "badge-success" : "badge-warning");
            statusChipLabel.setText(approved ? m.getStatusBadge() : "Unavailable for bookings");
            if (m != null) {
                editable = approved;
                theme = m.getCoverTheme();
                photoPath = m.getPhotoPath();
                locationMetaLabel.setText((m.getCompanyOrCollege() != null ? m.getCompanyOrCollege() : u.getCollegeName())
                        + " • " + (m.getDepartment() != null ? m.getDepartment() : "CSE")
                        + " • " + m.getPriceDisplay());
                completenessLabel.setText(String.format("Rating: ★ %.1f (%d %s)", m.getRating(),
                        m.getTotalReviews(), m.getTotalReviews() == 1 ? "review" : "reviews"));
                completenessBar.setProgress(Math.min(1.0, m.getRating() / 5.0));
                renderHeaderLinks(null, m.getLinkedinUrl(), m.getPortfolioUrl(), m.getScholarUrl());
            } else {
                locationMetaLabel.setText(u.getCollegeName() + " • Mentor Application");
                completenessLabel.setText("Status: " + u.getVerificationStatus());
                completenessBar.setProgress(0.4);
            }
        } else {
            roleBadgeLabel.setText("✓ College Admin / TPO");
            roleBadgeLabel.getStyleClass().setAll("badge-warning");
            statusChipLabel.setText("Trust Gate Administrator");
            locationMetaLabel.setText(u.getCollegeName() + " • Ecosystem Coordinator");
            completenessLabel.setText("Admin Controls Active");
            completenessBar.setProgress(1.0);
            linksFlowPane.getChildren().clear();
        }

        for (Button control : List.of(coverButton, photoButton, publicPreviewBtn)) {
            control.setVisible(editable);
            control.setManaged(editable);
        }
        linksFlowPane.setManaged(!linksFlowPane.getChildren().isEmpty());
        applyCoverTheme(theme);
        applyAvatarPhoto(photoPath);

        // Tabs
        profileTabBar.getChildren().clear();
        String[] tabs = activeMode == RoleProfileService.ProfileMode.STUDENT ? STUDENT_TABS
                : (activeMode == RoleProfileService.ProfileMode.MENTOR ? MENTOR_TABS : ADMIN_TABS);
        for (String t : tabs) {
            Button tb = new Button(t);
            if (activeMode == RoleProfileService.ProfileMode.MENTOR
                    && !editable
                    && !"About".equals(t) && !"Settings".equals(t)) continue;
            tb.getStyleClass().add("goal-chip");
            if (t.equals(activeTab)) tb.getStyleClass().add("goal-chip-active");
            tb.setOnAction(e -> {
                if (t.equals(activeTab)) return;
                activeTab = t;
                feedbackBanner.setVisible(false);
                feedbackBanner.setManaged(false);
                profileTabBar.getChildren().forEach(node -> node.getStyleClass().remove("goal-chip-active"));
                tb.getStyleClass().add("goal-chip-active");
                renderActiveTabContent();
            });
            profileTabBar.getChildren().add(tb);
        }
    }

    private void renderHeaderLinks(String github, String linkedin, String portfolio, String scholar) {
        linksFlowPane.getChildren().clear();
        addLinkChip("GitHub", github);
        addLinkChip("LinkedIn", linkedin);
        addLinkChip("Portfolio", portfolio);
        addLinkChip("Scholar", scholar);
    }

    private void addLinkChip(String label, String url) {
        if (url == null || url.isBlank()) return;
        Button b = new Button(label + " ↗");
        b.getStyleClass().add("compact-secondary-button");
        b.setStyle("-fx-font-size: 11px; -fx-padding: 3 10;");
        b.setOnAction(e -> openUrl(url));
        linksFlowPane.getChildren().add(b);
    }

    private void applyAvatarPhoto(String pathStr) {
        if (pathStr != null && !pathStr.isBlank()) {
            try {
                Path p = Paths.get(pathStr);
                if (Files.exists(p)) {
                    try (InputStream in = Files.newInputStream(p)) {
                        Image img = new Image(in, 256, 256, true, true);
                        if (!img.isError()) {
                            double size = Math.min(img.getWidth(), img.getHeight());
                            avatarImageView.setViewport(new javafx.geometry.Rectangle2D(
                                    (img.getWidth() - size) / 2, (img.getHeight() - size) / 2, size, size));
                            avatarImageView.setImage(img);
                            avatarImageView.setClip(new Circle(44, 44, 44));
                            avatarImageView.setVisible(true);
                            avatarInitialsLabel.setVisible(false);
                            return;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        avatarImageView.setVisible(false);
        avatarInitialsLabel.setVisible(true);
    }

    private void renderActiveTabContent() {
        tabContentContainer.getChildren().clear();
        User u = AppContext.auth().getCurrentUser();
        if (u == null) return;

        if (activeMode == RoleProfileService.ProfileMode.ADMIN) {
            if ("Overview".equals(activeTab)) renderAdminOverview();
            else renderSettingsTab(u);
            return;
        }

        if (activeMode == RoleProfileService.ProfileMode.MENTOR) {
            if (needsApproval(u)) {
                renderPendingMentorNotice(u);
                if (!"Settings".equals(activeTab)) return;
            }
            switch (activeTab) {
                case "About" -> renderMentorAboutTab(u);
                case "Availability & sessions" -> renderMentorActionTab("Manage Availability & Sessions",
                        "Add time slots, block dates, complete sessions and manage student bookings.",
                        "Open Availability & Sessions Manager", MyBookingsAndSlotsModal::showMentorManager);
                case "Reviews" -> renderMentorReviewsTab(u);
                case "Earnings" -> renderMentorEarningsTab(u);
                case "Settings" -> renderSettingsTab(u);
            }
            return;
        }

        // STUDENT MODE
        switch (activeTab) {
            case "About" -> renderStudentAboutTab(u);
            case "Resume / Proof" -> renderStudentResumeAndProofTab(u);
            case "Applications" -> renderStudentApplicationsTab(u);
            case "Bookings" -> renderStudentBookingsTab(u);
            case "Payments" -> renderStudentPaymentsTab(u);
            case "Settings" -> renderSettingsTab(u);
        }
    }

    // =========================================================
    // STUDENT ABOUT TAB (Reference 2-col row + full-width skills + Academic/Goals)
    // =========================================================

    private void layoutCards(GridPane row, VBox first, VBox second) {
        row.setHgap(18);
        row.setVgap(18);

        first.setMaxWidth(Double.MAX_VALUE);
        first.setMaxHeight(Double.MAX_VALUE);
        second.setMaxWidth(Double.MAX_VALUE);
        second.setMaxHeight(Double.MAX_VALUE);
        GridPane.setHgrow(first, Priority.ALWAYS);
        GridPane.setHgrow(second, Priority.ALWAYS);
        GridPane.setVgrow(first, Priority.ALWAYS);
        GridPane.setVgrow(second, Priority.ALWAYS);

        Runnable applyCols = () -> {
            boolean stack = row.getWidth() > 0 && row.getWidth() < 640;
            row.getColumnConstraints().clear();
            row.getChildren().clear();
            if (stack) {
                javafx.scene.layout.ColumnConstraints single = new javafx.scene.layout.ColumnConstraints();
                single.setPercentWidth(100);
                single.setHgrow(Priority.ALWAYS);
                single.setFillWidth(true);
                row.getColumnConstraints().add(single);
                row.add(first, 0, 0);
                row.add(second, 0, 1);
            } else {
                javafx.scene.layout.ColumnConstraints col1 = new javafx.scene.layout.ColumnConstraints();
                col1.setPercentWidth(50);
                col1.setHgrow(Priority.ALWAYS);
                col1.setFillWidth(true);
                javafx.scene.layout.ColumnConstraints col2 = new javafx.scene.layout.ColumnConstraints();
                col2.setPercentWidth(50);
                col2.setHgrow(Priority.ALWAYS);
                col2.setFillWidth(true);
                row.getColumnConstraints().addAll(col1, col2);
                row.add(first, 0, 0);
                row.add(second, 1, 0);
            }
        };

        applyCols.run();
        row.widthProperty().addListener((obs, ov, nv) -> {
            boolean wasStacked = row.getColumnConstraints().size() == 1;
            boolean shouldStack = nv.doubleValue() > 0 && nv.doubleValue() < 640;
            if (wasStacked != shouldStack) applyCols.run();
        });
    }

    private void renderStudentAboutTab(User u) {
        StudentProfile p = AppContext.auth().getCurrentProfile();
        if (p == null) return;

        // Row 1: Headline & Bio (Left) + Experience / Journey (Right)
        GridPane row1 = new GridPane();

        VBox bioCard = new FlowCard(10);
        bioCard.getStyleClass().add("card");
        HBox bioHead = cardHeaderWithEdit("Headline & Bio", () -> openStudentBioModal(u, p));
        bioCard.getChildren().add(bioHead);
        if ((p.getHeadline() == null || p.getHeadline().isBlank()) && (p.getBio() == null || p.getBio().isBlank())) {
            VBox prompt = new VBox(6);
            prompt.setStyle("-fx-border-color: -jd-line; -fx-border-style: dashed; -fx-border-radius: 12; -fx-padding: 16;");
            Label t = new Label("Add your headline and bio");
            t.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
            Label s = new Label("Share more about yourself and what you hope to accomplish.");
            s.setWrapText(true);
            s.getStyleClass().add("muted-text");
            Button addB = new Button("Add bio");
            addB.getStyleClass().add("primary-button");
        Label message = new Label();
        message.getStyleClass().add("badge-warning");
        message.setWrapText(true);
        message.managedProperty().bind(message.textProperty().isNotEmpty());
            addB.setOnAction(e -> openStudentBioModal(u, p));
            prompt.getChildren().addAll(t, s, addB);
            bioCard.getChildren().add(prompt);
        } else {
            Label hl = new Label(p.getHeadline() != null && !p.getHeadline().isBlank() ? p.getHeadline() : "B.Tech " + p.getBranch() + " Student");
            hl.setWrapText(true);
            hl.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: -jd-cocoa;");
            Label bio = new Label(p.getBio() != null ? p.getBio() : "");
            bio.setWrapText(true);
            bio.getStyleClass().add("body-text");
            bioCard.getChildren().addAll(hl, bio);
        }

        VBox journeyCard = new FlowCard(10);
        journeyCard.getStyleClass().add("card");
        journeyCard.getChildren().add(cardHeaderWithEdit("Academic Journey", () -> openStudentAcademicModal(u, p)));
        String yrText = p.getYear() == 1 ? "1st" : (p.getYear() == 2 ? "2nd" : (p.getYear() == 3 ? "3rd" : "4th"));
        Label curYr = new Label(yrText + " Year in B.Tech " + p.getBranch());
        curYr.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: -jd-cocoa;");
        HBox steps = new HBox(8);
        for (int y = 1; y <= 4; y++) {
            Label st = new Label(y + (y == 1 ? "st" : y == 2 ? "nd" : y == 3 ? "rd" : "th") + " Yr");
            st.getStyleClass().add(y <= p.getYear() ? "badge-success" : "badge-neutral");
            steps.getChildren().add(st);
        }
        Label gradCgpa = new Label("Graduation Year: " + p.getGraduationYear()
                + "  •  CGPA: " + (p.getCgpa() != null ? p.getCgpa() : "Add your CGPA to check eligibility"));
        gradCgpa.setWrapText(true);
        gradCgpa.getStyleClass().add("card-subtitle");
        journeyCard.getChildren().addAll(curYr, steps, gradCgpa);

        layoutCards(row1, bioCard, journeyCard);

        // Row 2: Skills Card (Full width)
        VBox skillsCard = new VBox(10);
        skillsCard.getStyleClass().add("card");
        skillsCard.getChildren().add(cardHeaderWithEdit("Skills & Technologies", () -> openStudentSkillsModal(u, p)));
        FlowPane haveFlow = new FlowPane(6, 6);
        for (int i = 0; i < p.getHaveSkills().size(); i++) {
            String sk = p.getHaveSkills().get(i);
            Label c = new Label((i < 3 ? "★ " : "") + sk);
            c.getStyleClass().add(i < 3 ? "badge-success" : "skill-chip");
            haveFlow.getChildren().add(c);
        }
        Label learnLbl = new Label("Skills to learn: " + (p.getNeedSkills().isEmpty() ? "None listed" : String.join(", ", p.getNeedSkills())));
        learnLbl.setWrapText(true);
        learnLbl.getStyleClass().add("card-subtitle");
        Label offer = new Label("Skills I can offer: " + (p.getOfferSkills().isEmpty() ? "None listed" : String.join(", ", p.getOfferSkills())));
        offer.setWrapText(true);
        offer.getStyleClass().add("card-subtitle");
        skillsCard.getChildren().addAll(haveFlow, learnLbl, offer);

        // Row 3: Locked Roster Academic Details + Goals
        VBox acadCard = new VBox(10);
        acadCard.getStyleClass().add("card");
        Label rosterTitle = new Label("College records");
        rosterTitle.getStyleClass().add("card-title");
        acadCard.getChildren().add(rosterTitle);
        GridPane g = new GridPane();
        g.setHgap(20); g.setVgap(8);
        g.add(lockedFieldLabel("Registration No: " + (u.getRegistrationNumber() != null ? u.getRegistrationNumber() : "Not provided")), 0, 0);
        g.add(lockedFieldLabel("College Email: " + u.getEmail()), 1, 0);
        g.add(lockedFieldLabel("College: " + u.getCollegeName()), 0, 1);
        g.add(lockedFieldLabel("Branch: " + p.getBranch() + " (Admission: " + p.getAdmissionYear() + ")"), 1, 1);
        acadCard.getChildren().add(g);

        VBox goalsCard = new VBox(8);
        goalsCard.getStyleClass().add("card");
        goalsCard.getChildren().add(cardHeaderWithEdit("Career Goals & Preferences", () -> openStudentBioModal(u, p)));
        Label g1 = new Label("Goal: " + p.getGoal());
        g1.setWrapText(true);
        g1.getStyleClass().add("body-text");
        Label g2 = new Label("Preferred Roles: " + p.getPreferredRoles() + "  •  Mode: " + p.getPreferredMode() + "  •  Language: " + p.getLanguage());
        g2.setWrapText(true);
        g2.getStyleClass().add("card-subtitle");
        goalsCard.getChildren().addAll(g1, g2);

        tabContentContainer.getChildren().addAll(row1, skillsCard, goalsCard, acadCard);
    }

    // =========================================================
    // MENTOR ABOUT TAB
    // =========================================================

    private boolean needsApproval(User u) {
        return !u.isActive() || "REJECTED".equalsIgnoreCase(u.getVerificationStatus())
                || "PENDING_APPROVAL".equalsIgnoreCase(u.getVerificationStatus())
                || "SUSPENDED".equalsIgnoreCase(u.getVerificationStatus());
    }

    private String mentorStatus(User u) {
        if ("REJECTED".equalsIgnoreCase(u.getVerificationStatus())) return "Application declined";
        if (!u.isActive() || "SUSPENDED".equalsIgnoreCase(u.getVerificationStatus())) return "Mentor account suspended";
        return "Awaiting college approval";
    }

    private void renderPendingMentorNotice(User u) {
        VBox warn = new VBox(6);
        warn.getStyleClass().add("soft-box");
        warn.setStyle("-fx-border-color: -jd-butter; -fx-border-width: 1.5; -fx-border-radius: 14;");
        Label t = new Label(mentorStatus(u));
        t.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-warn; -fx-font-size: 14px;");
        Label d = new Label("Only approved mentors can appear in student listings and accept bookings. Contact your college administrator for details.");
        d.setWrapText(true);
        d.getStyleClass().add("card-subtitle");
        warn.getChildren().addAll(t, d);
        tabContentContainer.getChildren().add(warn);
    }

    private void renderMentorAboutTab(User u) {
        Mentor m = AppContext.mentorBooking().getMentorForUser(u.getId());
        if (m == null) {
            Label l = new Label("Mentor profile submitted for verification. Complete details will appear once loaded.");
            l.getStyleClass().add("card-subtitle");
            tabContentContainer.getChildren().add(l);
            return;
        }

        GridPane row1 = new GridPane();
        VBox bioCard = new FlowCard(10);
        bioCard.getStyleClass().add("card");
        bioCard.getChildren().add(cardHeaderWithEdit("Headline & Bio", () -> openMentorEditModal(u, m)));
        Label hl = new Label(m.getHeadline() != null ? m.getHeadline() : m.getExpertise());
        hl.setWrapText(true);
        hl.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: -jd-cocoa;");
        Label bio = new Label(m.getBio() != null ? m.getBio() : "");
        bio.setWrapText(true);
        bio.getStyleClass().add("body-text");
        bioCard.getChildren().addAll(hl, bio);

        VBox expCard = new FlowCard(10);
        expCard.getStyleClass().add("card");
        expCard.getChildren().add(cardHeaderWithEdit("Experience & Impact", () -> openMentorEditModal(u, m)));
        Label expL = new Label(m.getExperienceYears() + " years experience  •  " + m.getCompletedSessions() + " completed sessions");
        expL.setWrapText(true);
        expL.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: -jd-cocoa;");
        Label rateL = new Label(String.format("★ %.1f (%d verified %s)  •  %s", m.getRating(),
                m.getTotalReviews(), m.getTotalReviews() == 1 ? "review" : "reviews", m.getPriceDisplay()));
        rateL.setWrapText(true);
        rateL.setStyle("-fx-text-fill: -jd-good; -fx-font-weight: bold;");
        expCard.getChildren().addAll(expL, rateL);
        layoutCards(row1, bioCard, expCard);

        VBox topicsCard = new VBox(10);
        topicsCard.getStyleClass().add("card");
        topicsCard.getChildren().add(cardHeaderWithEdit("Expertise & Mentorship Topics", () -> openMentorEditModal(u, m)));
        FlowPane chips = new FlowPane(6, 6);
        for (String s : m.getSkills()) {
            Label c = new Label("★ " + s);
            c.getStyleClass().add("badge-success");
            chips.getChildren().add(c);
        }
        if (m.getTopics() != null) {
            for (String tp : m.getTopics().split(",")) {
                if (!tp.isBlank()) {
                    Label c = new Label(tp.trim());
                    c.getStyleClass().add("skill-chip");
                    chips.getChildren().add(c);
                }
            }
        }
        topicsCard.getChildren().add(chips);

        VBox verCard = new VBox(8);
        verCard.getStyleClass().add("card");
        verCard.getChildren().add(new Label("College verification"));
        verCard.getChildren().addAll(
                lockedFieldLabel("Mentor Type: " + m.getMentorType() + " (" + m.getVerifiedStatus() + ")"),
                lockedFieldLabel("Official Email: " + u.getEmail() + " • College: " + u.getCollegeName()),
                lockedFieldLabel("Department: " + (m.getDepartment() != null ? m.getDepartment() : "CSE")
                        + " • Designation: " + (m.getDesignation() != null ? m.getDesignation() : "Mentor"))
        );

        tabContentContainer.getChildren().addAll(row1, topicsCard, verCard);
    }

    private void renderMentorActionTab(String heading, String desc, String btnText, Runnable action) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        Label h = new Label(heading);
        h.getStyleClass().add("card-title");
        Label d = new Label(desc);
        d.setWrapText(true);
        d.getStyleClass().add("body-text");
        Button b = new Button(btnText);
        b.getStyleClass().add("primary-button");
        b.setOnAction(e -> action.run());
        card.getChildren().addAll(h, d, b);
        tabContentContainer.getChildren().add(card);
    }

    private void renderMentorReviewsTab(User u) {
        Mentor m = AppContext.mentorBooking().getMentorForUser(u.getId());
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        card.getChildren().add(new Label("Verified Student Reviews"));
        if (m != null) {
            for (MentorReview r : AppContext.mentorBooking().getReviewsForMentor(m.getId(), false)) {
                VBox rc = new VBox(4);
                rc.getStyleClass().add("soft-box");
                Label top = new Label(r.getStudentDisplayName() + " • " + "★".repeat(r.getRating()));
                top.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
                Label txt = new Label(r.getReviewText());
                txt.setWrapText(true);
                txt.getStyleClass().add("body-text");
                rc.getChildren().addAll(top, txt);
                card.getChildren().add(rc);
            }
        }
        tabContentContainer.getChildren().add(card);
    }

    private void renderMentorEarningsTab(User u) {
        Mentor m = AppContext.mentorBooking().getMentorForUser(u.getId());
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        if (m == null || !m.isAllowPaid()) {
            Label h = new Label("Free Mentorship Track");
            h.getStyleClass().add("card-title");
            Label d = new Label("Faculty & Senior Student mentors default to Free mentorship under college policy.");
            d.setWrapText(true);
            d.getStyleClass().add("body-text");
            card.getChildren().addAll(h, d);
        } else {
            List<PaymentRecord> pays = AppContext.mentorBooking().getPaymentsForMentor(m.getId());
            int total = pays.stream().filter(p -> "SUCCESS".equals(p.getStatus())).mapToInt(PaymentRecord::getAmountInr).sum();
            Label h = new Label("Demo Earnings Summary: ₹" + total + " INR");
            h.getStyleClass().add("card-title");
            card.getChildren().add(h);
            for (PaymentRecord p : pays) {
                Label row = new Label(p.getTransactionId() + " • " + p.getStudentName() + " • ₹" + p.getAmountInr() + " [" + p.getStatus() + "]");
                row.getStyleClass().add("soft-box");
                card.getChildren().add(row);
            }
        }
        tabContentContainer.getChildren().add(card);
    }

    // =========================================================
    // STUDENT SUB-TABS (Resume/Proof, Applications, Bookings, Payments, Settings)
    // =========================================================

    private void renderStudentResumeAndProofTab(User u) {
        StudentProfile p = AppContext.auth().getCurrentProfile();
        VBox resCard = new VBox(10);
        resCard.getStyleClass().add("card");
        Label rt = new Label("Resume PDF");
        rt.getStyleClass().add("card-title");
        Label rInfo = new Label(p != null && p.getResumePath() != null && !p.getResumePath().isBlank()
                ? ("Uploaded: " + p.getResumePath() + " (Updated: " + p.getResumeUpdatedAt() + ")")
                : "No PDF resume uploaded yet.");
        rInfo.setWrapText(true);
        rInfo.getStyleClass().add("card-subtitle");
        Button upBtn = new Button("Upload Resume (PDF)");
        upBtn.getStyleClass().add("primary-button");
        upBtn.setDisable(p == null);
        upBtn.setOnAction(e -> handleUploadResume(u, p));
        resCard.getChildren().addAll(rt, rInfo, upBtn);

        VBox proofCard = new VBox(10);
        proofCard.getStyleClass().add("card");
        Label pt = new Label("Proof Portfolio Items");
        pt.getStyleClass().add("card-title");
        proofCard.getChildren().add(pt);
        for (Achievement a : AppContext.portfolio().getAchievementsForUser(u.getId())) {
            Label al = new Label((a.isVerified() ? "✓ " : "• ") + a.getTitle() + " (" + a.getType() + " • " + a.getOrganization() + ")");
            al.setWrapText(true);
            al.getStyleClass().add("soft-box");
            proofCard.getChildren().add(al);
        }
        if (proofCard.getChildren().size() == 1) {
            proofCard.getChildren().add(lockedFieldLabel("Add an achievement to your portfolio to display it here."));
        }
        Button portfolio = new Button("Open portfolio");
        portfolio.getStyleClass().add("secondary-button");
        portfolio.setOnAction(e -> MainController.getInstance().showPortfolio());
        proofCard.getChildren().add(portfolio);
        tabContentContainer.getChildren().addAll(resCard, proofCard);
    }

    private void renderStudentApplicationsTab(User u) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        Label heading = new Label("My applications and saved opportunities");
        heading.getStyleClass().add("card-title");
        card.getChildren().add(heading);
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        if (profile != null) {
            for (MatchRecommendation rec : AppContext.opportunities().getRankedOpportunities(profile, true)) {
                Opportunity o = rec.getOpportunity();
                if (o != null && ("APPLIED".equalsIgnoreCase(o.getApplicationStatus()) || "SAVED".equalsIgnoreCase(o.getApplicationStatus()))) {
                    Label l = new Label("[" + o.getApplicationStatus() + "] " + o.getTitle() + " • " + o.getOrganization()
                            + " • Deadline: " + DateFormatter.formatDisplay(o.getDeadline()));
                    l.setWrapText(true);
                    l.getStyleClass().add("soft-box");
                    card.getChildren().add(l);
                }
            }
        }
        if (card.getChildren().size() == 1) {
            card.getChildren().add(lockedFieldLabel("You haven’t saved or applied to any opportunities yet."));
        }
        Button browse = new Button("Browse opportunities");
        browse.getStyleClass().add("secondary-button");
        browse.setOnAction(e -> MainController.getInstance().showOpportunities());
        card.getChildren().add(browse);
        tabContentContainer.getChildren().add(card);
    }

    private void renderStudentBookingsTab(User u) {
        renderMentorActionTab("My Mentor Bookings",
                "View upcoming, completed, and cancelled mentorship sessions, cancel bookings, or write verified reviews.",
                "Open My Bookings", MyBookingsAndSlotsModal::showStudentBookings);
    }

    private void renderStudentPaymentsTab(User u) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        Label h = new Label("Payment Methods (Demo • Masked Only) & History");
        h.getStyleClass().add("card-title");
        Label warn = new Label(SimulatedPaymentService.DEMO_BANNER + ". Never enter full card number, CVV, or UPI PIN.");
        warn.setWrapText(true);
        warn.setStyle("-fx-text-fill: -jd-warn; -fx-font-size: 12px;");

        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().addAll("UPI", "CARD (Last 4)", "NETBANKING");
        typeBox.setValue("UPI");
        TextField valF = new TextField();
        valF.setPromptText("UPI ID");
        typeBox.setOnAction(event -> {
            valF.clear();
            valF.setPromptText(switch (typeBox.getValue()) {
                case "NETBANKING" -> "Bank name only";
                case "CARD (Last 4)" -> "Last 4 digits only";
                default -> "UPI ID";
            });
        });
        valF.setTextFormatter(new javafx.scene.control.TextFormatter<String>(change -> {
            if ("CARD (Last 4)".equals(typeBox.getValue()) && !change.getControlNewText().matches("[0-9]{0,4}")) return null;
            return change;
        }));
        Button addBtn = new Button("Add Masked Method");
        addBtn.getStyleClass().add("primary-button");
        addBtn.disableProperty().bind(valF.textProperty().isEmpty());
        addBtn.setOnAction(e -> {
            try {
                if ("UPI".equals(typeBox.getValue())) {
                    String upi = valF.getText().trim();
                    if (!upi.matches("[^@\\s]+@[^@\\s]+")) throw new IllegalArgumentException("Enter a UPI ID such as name@bank.");
                    AppContext.mentorBooking().addMaskedUpiMethod(u, upi);
                } else if ("CARD (Last 4)".equals(typeBox.getValue())) {
                    AppContext.mentorBooking().addMaskedCardMethod(u, valF.getText(), "Card");
                } else {
                    if (valF.getText().matches(".*[0-9].*")) throw new IllegalArgumentException("Enter only your bank name.");
                    AppContext.mentorBooking().addMaskedNetBanking(u, valF.getText());
                }
                showBanner("Masked payment method saved.");
                renderActiveTabContent();
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        card.getChildren().addAll(h, warn, new FlowPane(8, 8, typeBox, valF, addBtn));
        for (MaskedPaymentMethod m : AppContext.mentorBooking().getMaskedPaymentMethods(u.getId())) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("soft-box");
            Label l = new Label(m.getMethodType() + " • " + m.getMaskedLabel());
            HBox.setHgrow(l, Priority.ALWAYS);
            Button rm = new Button("Remove");
            rm.getStyleClass().add("compact-secondary-button");
            rm.setOnAction(e -> {
                AppContext.mentorBooking().deleteMaskedPaymentMethod(m.getId(), u.getId());
                showBanner("Payment method removed.");
                renderActiveTabContent();
            });
            row.getChildren().addAll(l, rm);
            card.getChildren().add(row);
        }

        for (PaymentRecord p : AppContext.mentorBooking().getPaymentsForStudent(u.getId())) {
            Label l = new Label(p.getTransactionId() + " • ₹" + p.getAmountInr() + " • " + p.getMentorName()
                    + " [" + p.getStatus() + " / Refund: " + p.getRefundStatus() + "]");
            l.setWrapText(true);
            l.getStyleClass().add("soft-box");
            card.getChildren().add(l);
        }
        tabContentContainer.getChildren().add(card);
    }

    private void renderAdminOverview() {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        Label h = new Label("College Admin / TPO Control Center");
        h.getStyleClass().add("card-title");
        Label d = new Label("Manage student roster imports, faculty/mentor verification approvals, live opportunity sync, payment refunds, review moderation, and audit logs.");
        d.setWrapText(true);
        d.getStyleClass().add("body-text");
        HBox acts = new HBox(10);
        Button b1 = new Button("Open Admin Operations");
        b1.getStyleClass().add("primary-button");
        b1.setOnAction(e -> MainController.getInstance().showAdmin());
        Button b2 = new Button("Open Source Sync");
        b2.getStyleClass().add("secondary-button");
        b2.setOnAction(e -> MainController.getInstance().showSources());
        acts.getChildren().addAll(b1, b2);
        card.getChildren().addAll(h, d, acts);
        tabContentContainer.getChildren().add(card);
    }

    private void renderSettingsTab(User u) {
        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        Label settings = new Label("Account settings");
        settings.getStyleClass().add("card-title");
        card.getChildren().add(settings);

        StudentProfile sp = AppContext.auth().getCurrentProfile();
        if (sp != null && activeMode == RoleProfileService.ProfileMode.STUDENT) {
            ComboBox<String> visBox = new ComboBox<>();
            visBox.getItems().addAll("PUBLIC", "COLLEGE_ONLY", "PRIVATE");
            visBox.setValue(sp.getPrivacyVisibility() != null ? sp.getPrivacyVisibility() : "PUBLIC");
            CheckBox cgpaShare = new CheckBox("Share CGPA on public preview");
            cgpaShare.setSelected(sp.isShareCgpa());
            CheckBox mobShare = new CheckBox("Show mobile number (hidden by default)");
            mobShare.setSelected(sp.isShowMobile());
            Button savePriv = new Button("Save Privacy Settings");
            savePriv.getStyleClass().add("primary-button");
            savePriv.setOnAction(e -> {
                try {
                    updateStudent(u, draft -> {
                        draft.setPrivacyVisibility(visBox.getValue());
                        draft.setShareCgpa(cgpaShare.isSelected());
                        draft.setShowMobile(mobShare.isSelected());
                    });
                    showBanner("Privacy settings saved.");
                } catch (RuntimeException ex) {
                    showError(ex.getMessage());
                }
            });
            card.getChildren().addAll(new HBox(10, new Label("Visibility:"), visBox), cgpaShare, mobShare, savePriv);
        }

        CheckBox reduceCheck = new CheckBox("Reduce motion (disable subtle transitions)");
        reduceCheck.setSelected(AppContext.isReduceMotion());
        reduceCheck.setOnAction(e -> AppContext.setReduceMotion(reduceCheck.isSelected()));

        card.getChildren().add(reduceCheck);
        if (AppContext.auth().isAdmin()) {
            Button resetBtn = new Button("Reset demo data");
            resetBtn.getStyleClass().add("danger-button");
            resetBtn.setOnAction(e -> confirmReset());
            card.getChildren().add(resetBtn);
        }
        tabContentContainer.getChildren().add(card);
    }

    // =========================================================
    // INLINE CARD EDIT MODALS & HEADER ACTIONS
    // =========================================================

    private void confirmReset() {
        if (!AppContext.auth().isAdmin()) return;
        ButtonType reset = new ButtonType("Delete and reset", javafx.scene.control.ButtonBar.ButtonData.OTHER);
        Alert confirm = new Alert(Alert.AlertType.WARNING,
                "This permanently replaces all accounts, applications, bookings, achievements and other local records with demo data. You will be signed out.",
                ButtonType.CANCEL, reset);
        confirm.initOwner(profileNameLabel.getScene().getWindow());
        confirm.getDialogPane().getStylesheets().addAll(profileNameLabel.getScene().getStylesheets());
        confirm.setTitle("Reset demo data");
        confirm.setHeaderText("Delete all local records?");
        ((Button) confirm.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != reset) return;
        try {
            AppContext.auth().resetDemoData();
            AppContext.roleProfile().clearRememberedUser();
            handleLogout();
        } catch (RuntimeException ex) {
            showError("Could not reset demo data. " + ex.getMessage());
        }
    }

    // Edit a detached copy so a cancelled or invalid form never changes the active session.
    private void updateStudent(User user, Consumer<StudentProfile> edit) {
        StudentProfile draft = AppContext.users().findProfileByUserId(user.getId());
        if (draft == null) throw new IllegalStateException("Student profile unavailable.");
        edit.accept(draft);
        AppContext.roleProfile().saveStudentAcademicAndDetails(user, draft, null, null);
        AppContext.auth().refreshProfile();
    }

    private void updateMentor(User user, Consumer<Mentor> edit) {
        Mentor draft = AppContext.mentorBooking().getMentorForUser(user.getId());
        if (draft == null) throw new IllegalStateException("Mentor profile unavailable.");
        edit.accept(draft);
        AppContext.roleProfile().saveMentorProfileDetails(user, draft);
    }

    static String webLink(String input, String field) {
        if (input == null || input.isBlank()) return "";
        String value = input.trim();
        try {
            URI uri = URI.create(value);
            if (uri.getHost() != null && ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) return value;
        } catch (IllegalArgumentException ignored) {
            // Show a field-specific message below.
        }
        throw new IllegalArgumentException("Enter a full " + field + " URL starting with https:// or http://.");
    }

    static Double parseCgpa(String input) {
        if (input == null || input.isBlank()) return null;
        String value = input.trim();
        if (value.matches("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")) {
            double cgpa = Double.parseDouble(value);
            if (cgpa >= 0 && cgpa <= 10) return cgpa;
        }
        throw new IllegalArgumentException("Enter a CGPA from 0 to 10 or leave the field blank.");
    }

    private void openStudentBioModal(User u, StudentProfile p) {
        Stage m = createEditStage("Edit Headline, Bio & Links");
        VBox box = new VBox(10);
        box.setPadding(new Insets(20));
        TextField hlF = new TextField(p.getHeadline() != null ? p.getHeadline() : "");
        TextArea bioF = new TextArea(p.getBio() != null ? p.getBio() : "");
        bioF.setPrefRowCount(3);
        bioF.setWrapText(true);
        TextField goalF = new TextField(p.getGoal() != null ? p.getGoal() : "");
        TextField rolesF = new TextField(p.getPreferredRoles());
        TextField modeF = new TextField(p.getPreferredMode());
        TextField languageF = new TextField(p.getLanguage());
        TextField portfolioF = new TextField(p.getPortfolioUrl());
        TextField codingF = new TextField(p.getLeetcodeUrl());
        TextField ghF = new TextField(p.getGithubUrl() != null ? p.getGithubUrl() : "");
        TextField liF = new TextField(p.getLinkedinUrl() != null ? p.getLinkedinUrl() : "");
        Label err = new Label();
        err.setWrapText(true);
        err.setStyle("-fx-text-fill: -jd-danger;");
        err.managedProperty().bind(err.textProperty().isNotEmpty());
        Button save = new Button("Save");
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            try {
                updateStudent(u, draft -> {
                    draft.setHeadline(hlF.getText());
                    draft.setBio(bioF.getText());
                    draft.setGoal(goalF.getText());
                    draft.setPreferredRoles(rolesF.getText());
                    draft.setPreferredMode(modeF.getText());
                    draft.setLanguage(languageF.getText());
                    draft.setGithubUrl(webLink(ghF.getText(), "GitHub"));
                    draft.setLinkedinUrl(webLink(liF.getText(), "LinkedIn"));
                    draft.setPortfolioUrl(webLink(portfolioF.getText(), "portfolio"));
                    draft.setLeetcodeUrl(webLink(codingF.getText(), "coding profile"));
                });
                m.close();
                renderHeaderAndTabs();
                renderActiveTabContent();
                showBanner("Profile bio & links saved.");
            } catch (Exception ex) { err.setText(ex.getMessage()); }
        });
        box.getChildren().addAll(new Label("Headline"), hlF, new Label("Bio"), bioF,
                new Label("Career Goal"), goalF, new Label("Preferred Roles"), rolesF,
                new Label("Preferred work mode"), modeF, new Label("Language"), languageF,
                new Label("GitHub URL"), ghF, new Label("LinkedIn URL"), liF,
                new Label("Portfolio URL"), portfolioF, new Label("Coding profile URL"), codingF, err, save);
        showStage(m, box);
    }

    private void openStudentAcademicModal(User u, StudentProfile p) {
        Stage m = createEditStage("Edit Academic Details");
        VBox box = new VBox(10);
        box.setPadding(new Insets(20));
        ComboBox<Integer> yrBox = new ComboBox<>();
        yrBox.getItems().addAll(1, 2, 3, 4);
        yrBox.setValue(p.getYear());
        TextField gradF = new TextField(String.valueOf(p.getGraduationYear()));
        TextField cgpaF = new TextField(p.getCgpa() != null ? String.valueOf(p.getCgpa()) : "");
        cgpaF.setPromptText("0.0 - 10.0");
        TextField distF = new TextField(p.getDistrict() != null ? p.getDistrict() : "");
        Label err = new Label();
        err.setWrapText(true);
        err.setStyle("-fx-text-fill: -jd-danger;");
        err.managedProperty().bind(err.textProperty().isNotEmpty());
        Button save = new Button("Save Academic Details");
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            try {
                String graduation = gradF.getText().trim();
                if (!graduation.matches("[0-9]{4}")) {
                    throw new IllegalArgumentException("Enter the four-digit graduation year.");
                }
                updateStudent(u, draft -> {
                    draft.setYear(yrBox.getValue());
                    draft.setGraduationYear(Integer.parseInt(graduation));
                    draft.setCgpa(parseCgpa(cgpaF.getText()));
                    draft.setDistrict(distF.getText());
                });
                m.close();
                renderHeaderAndTabs();
                renderActiveTabContent();
                showBanner("Academic details updated.");
            } catch (Exception ex) { err.setText(ex.getMessage()); }
        });
        box.getChildren().addAll(
                lockedFieldLabel("Registration No, College, Branch are locked by college roster."),
                new Label("Current Year"), yrBox, new Label("Graduation Year"), gradF,
                new Label("CGPA (0 - 10)"), cgpaF, new Label("District"), distF, err, save);
        showStage(m, box);
    }

    private void openStudentSkillsModal(User u, StudentProfile p) {
        Stage m = createEditStage("Manage Skills");
        m.setWidth(500);
        m.setHeight(520);
        VBox box = new VBox(14);
        box.setPadding(new Insets(22));

        Label addTitle = new Label("Add Skill");
        addTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");

        TextField skF = new TextField();
        skF.setPromptText("Enter a skill, e.g. Spring Boot");
        skF.setStyle("-fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 9 12;");

        HBox addRow = new HBox(10);
        addRow.setAlignment(Pos.CENTER_LEFT);
        ComboBox<String> tpBox = new ComboBox<>();
        tpBox.getItems().addAll("HAVE", "NEED", "OFFER");
        tpBox.setValue("HAVE");
        tpBox.setPrefWidth(130);
        Button addB = new Button("Add Skill");
        addB.getStyleClass().add("primary-button");
        addB.disableProperty().bind(skF.textProperty().isEmpty());
        skF.setOnAction(e -> addB.fire());
        Label message = new Label();
        message.getStyleClass().add("badge-warning");
        message.setWrapText(true);
        message.managedProperty().bind(message.textProperty().isNotEmpty());

        VBox currentListBox = new VBox(10);
        Runnable[] rebuildList = new Runnable[1];
        rebuildList[0] = () -> {
            currentListBox.getChildren().clear();
            StudentProfile latest = AppContext.users().findProfileByUserId(u.getId());
            if (latest == null) return;
            addSkillGroupToModal(currentListBox, "Skills I Have", latest.getHaveSkills(), "HAVE", u, rebuildList[0]);
            addSkillGroupToModal(currentListBox, "Skills to Learn", latest.getNeedSkills(), "NEED", u, rebuildList[0]);
            addSkillGroupToModal(currentListBox, "Skills I Can Offer", latest.getOfferSkills(), "OFFER", u, rebuildList[0]);
        };
        rebuildList[0].run();

        addB.setOnAction(e -> {
            if (!skF.getText().isBlank()) {
                String added = skF.getText().trim();
                StudentProfile current = AppContext.auth().getCurrentProfile();
                List<String> skills = switch (tpBox.getValue()) {
                    case "NEED" -> current.getNeedSkills();
                    case "OFFER" -> current.getOfferSkills();
                    default -> current.getHaveSkills();
                };
                if (skills.stream().anyMatch(added::equalsIgnoreCase)) {
                    message.setText("This skill is already in the selected list.");
                    return;
                }
                try {
                    AppContext.users().addUserSkill(u.getId(), added, tpBox.getValue(), "Intermediate");
                } catch (RuntimeException ex) {
                    message.setText("Could not save this skill. Please try again.");
                    return;
                }
                message.setText("");
                AppContext.auth().refreshProfile();
                skF.clear();
                rebuildList[0].run();
                renderHeaderAndTabs();
                renderActiveTabContent();
                showBanner("Added skill: " + added);
            }
        });

        addRow.getChildren().addAll(tpBox, addB);
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Button doneBtn = new Button("Done");
        doneBtn.getStyleClass().add("secondary-button");
        doneBtn.setOnAction(e -> m.close());

        box.getChildren().addAll(addTitle, skF, addRow, message, currentListBox, spacer, doneBtn);
        showStage(m, box);
    }

    private void addSkillGroupToModal(VBox container, String heading, List<String> skills, String skillType, User u, Runnable onChanged) {
        Label lbl = new Label(heading);
        lbl.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
        FlowPane fp = new FlowPane(8, 8);
        if (skills == null || skills.isEmpty()) {
            Label empty = new Label("None added yet");
            empty.getStyleClass().add("muted-text");
            fp.getChildren().add(empty);
        } else {
            for (String s : skills) {
                HBox chip = new HBox(6);
                chip.setAlignment(Pos.CENTER_LEFT);
                chip.setStyle("-fx-background-color: -jd-paper; -fx-border-color: -jd-line; -fx-border-radius: 999; -fx-background-radius: 999; -fx-padding: 5 10;");
                Label sl = new Label(s);
                sl.setStyle("-fx-font-size: 12px;");
                Button rm = new Button("×");
                rm.setAccessibleText("Remove " + s);
                rm.setTooltip(new Tooltip("Remove " + s));
                rm.setStyle("-fx-background-color: transparent; -fx-text-fill: -jd-danger; -fx-font-weight: bold; -fx-padding: 0 3; -fx-cursor: hand;");
                rm.setOnAction(ev -> {
                    AppContext.users().removeUserSkill(u.getId(), s, skillType);
                    AppContext.auth().refreshProfile();
                    onChanged.run();
                    renderHeaderAndTabs();
                    renderActiveTabContent();
                });
                chip.getChildren().addAll(sl, rm);
                fp.getChildren().add(chip);
            }
        }
        container.getChildren().addAll(lbl, fp);
    }

    private void openMentorEditModal(User u, Mentor mentor) {
        Stage m = createEditStage("Edit Mentor Profile");
        VBox box = new VBox(10);
        box.setPadding(new Insets(20));
        TextField hlF = new TextField(mentor.getHeadline() != null ? mentor.getHeadline() : "");
        TextArea bioF = new TextArea(mentor.getBio() != null ? mentor.getBio() : "");
        bioF.setPrefRowCount(3);
        bioF.setWrapText(true);
        TextField topF = new TextField(mentor.getTopics());
        TextField portfolioF = new TextField(mentor.getPortfolioUrl());
        TextField scholarF = new TextField(mentor.getScholarUrl());
        TextField liF = new TextField(mentor.getLinkedinUrl() != null ? mentor.getLinkedinUrl() : "");
        Label err = new Label();
        err.setWrapText(true);
        err.setStyle("-fx-text-fill: -jd-danger;");
        err.managedProperty().bind(err.textProperty().isNotEmpty());
        Button save = new Button("Save Mentor Profile");
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            try {
                updateMentor(u, draft -> {
                    draft.setHeadline(hlF.getText());
                    draft.setBio(bioF.getText());
                    draft.setTopics(topF.getText());
                    draft.setLinkedinUrl(webLink(liF.getText(), "LinkedIn"));
                    draft.setScholarUrl(webLink(scholarF.getText(), "Scholar"));
                    draft.setPortfolioUrl(webLink(portfolioF.getText(), "portfolio"));
                });
                m.close();
                renderHeaderAndTabs();
                renderActiveTabContent();
                showBanner("Mentor profile saved.");
            } catch (Exception ex) { err.setText(ex.getMessage()); }
        });
        box.getChildren().addAll(new Label("Headline"), hlF, new Label("Bio"), bioF,
                new Label("Mentorship Topics"), topF, new Label("LinkedIn URL"), liF,
                new Label("Google Scholar URL"), scholarF, new Label("Portfolio URL"), portfolioF, err, save);
        showStage(m, box);
    }

    @FXML
    private void handleCycleCoverTheme() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null || user.isGuest() || AppContext.auth().isAdmin()) return;
        String theme = COVER_THEMES.get((coverIndex + 1) % COVER_THEMES.size());
        try {
            if (activeMode == RoleProfileService.ProfileMode.STUDENT) updateStudent(user, draft -> draft.setCoverTheme(theme));
            else updateMentor(user, draft -> draft.setCoverTheme(theme));
            applyCoverTheme(theme);
            showBanner("Cover saved.");
        } catch (RuntimeException ex) {
            showError(ex.getMessage());
        }
    }

    private void applyCoverTheme(String theme) {
        coverIndex = theme == null ? 0 : Math.max(0, COVER_THEMES.indexOf(theme));
        coverBannerPane.setStyle("-fx-background-color: " + COVER_GRADIENTS[coverIndex] + "; -fx-background-radius: 16 16 0 0;");
    }

    @FXML
    private void handleUploadPhoto() {
        User u = AppContext.auth().getCurrentUser();
        if (u == null || u.isGuest()) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Upload Profile Photo (PNG/JPG)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
        File f = fc.showOpenDialog(profileNameLabel.getScene().getWindow());
        if (f != null) {
            try {
                try (InputStream in = Files.newInputStream(f.toPath())) {
                    Image preview = new Image(in, 88, 88, true, true);
                    if (preview.isError()) throw new IllegalArgumentException("Choose a readable PNG or JPG image.");
                }
                String saved = AppContext.roleProfile().validateAndCopyAsset(f.toPath(), "photo", u.getId());
                if (activeMode == RoleProfileService.ProfileMode.STUDENT) updateStudent(u, draft -> draft.setPhotoPath(saved));
                else updateMentor(u, draft -> draft.setPhotoPath(saved));
                applyAvatarPhoto(saved);
                showBanner("Profile photo updated.");
            } catch (Exception ex) {
                showError("Could not save photo. " + ex.getMessage());
            }
        }
    }

    private void handleUploadResume(User u, StudentProfile p) {
        if (p == null) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Upload Resume (PDF)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));
        File f = fc.showOpenDialog(profileNameLabel.getScene().getWindow());
        if (f != null) {
            try {
                String saved = AppContext.roleProfile().validateAndCopyAsset(f.toPath(), "resume", u.getId());
                updateStudent(u, draft -> {
                    draft.setResumePath(saved);
                    draft.setResumeUpdatedAt(LocalDate.now().toString());
                });
                renderHeaderAndTabs();
                renderActiveTabContent();
                showBanner("Resume PDF uploaded.");
            } catch (Exception ex) {
                showError("Could not save resume. " + ex.getMessage());
            }
        }
    }

    @FXML
    private void handleSwitchToStudentView() {
        activeMode = RoleProfileService.ProfileMode.STUDENT;
        activeTab = "About";
        renderHeaderAndTabs();
        renderActiveTabContent();
    }

    @FXML
    private void handleSwitchToMentorView() {
        activeMode = RoleProfileService.ProfileMode.MENTOR;
        activeTab = "About";
        renderHeaderAndTabs();
        renderActiveTabContent();
    }

    @FXML
    private void handleLogout() {
        AppContext.auth().logout();
        MainApp.showLoginScreen();
    }

    @FXML
    private void handlePublicPreview() {
        User u = AppContext.auth().getCurrentUser();
        if (u == null) return;
        if (activeMode == RoleProfileService.ProfileMode.MENTOR) {
            Mentor m = AppContext.mentorBooking().getMentorForUser(u.getId());
            if (m != null && "APPROVED".equalsIgnoreCase(m.getVerifiedStatus())) {
                MentorProfileModal.show(m.getId(), null);
                return;
            }
        }
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        if (profile == null) return;
        Stage preview = createEditStage("Public profile preview");
        VBox content = new VBox(12);
        content.setPadding(new Insets(20));
        Label title = new Label(u.getName());
        title.getStyleClass().add("section-title");
        content.getChildren().add(title);
        if ("PRIVATE".equals(profile.getPrivacyVisibility())) {
            content.getChildren().add(lockedFieldLabel("Your profile is private. You can change visibility in Settings."));
        } else if ("COLLEGE_ONLY".equals(profile.getPrivacyVisibility())) {
            content.getChildren().add(lockedFieldLabel("Your profile is visible only within your college."));
        } else {
            content.getChildren().add(lockedFieldLabel(locationMetaLabel.getText()));
            if (profile.getHeadline() != null && !profile.getHeadline().isBlank()) {
                content.getChildren().add(lockedFieldLabel(profile.getHeadline()));
            }
            if (profile.getBio() != null && !profile.getBio().isBlank()) {
                content.getChildren().add(lockedFieldLabel(profile.getBio()));
            }
            if (!profile.getHaveSkills().isEmpty()) {
                content.getChildren().add(lockedFieldLabel("Skills • " + String.join(", ", profile.getHaveSkills())));
            }
            if (profile.getCgpa() != null && AppContext.roleProfile().isCgpaVisibleToViewer(profile, null)) {
                content.getChildren().add(lockedFieldLabel("CGPA • " + profile.getCgpa()));
            }
        }
        Button done = new Button("Close");
        done.getStyleClass().add("secondary-button");
        done.setOnAction(e -> preview.close());
        content.getChildren().add(done);
        showStage(preview, content);
    }

    private HBox cardHeaderWithEdit(String title, Runnable onEdit) {
        HBox h = new HBox(8);
        h.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(title);
        l.getStyleClass().add("card-title");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        l.setWrapText(true);
        Button edit = new Button("Edit");
        edit.setAccessibleText("Edit " + title);
        edit.setMinWidth(Region.USE_PREF_SIZE);
        edit.getStyleClass().add("compact-secondary-button");
        edit.setOnAction(e -> onEdit.run());
        h.getChildren().addAll(l, sp, edit);
        return h;
    }

    private Label lockedFieldLabel(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;");
        return l;
    }

    private void showBanner(String msg) {
        feedbackBanner.getStyleClass().setAll("label", "badge-success");
        feedbackBanner.setText(msg);
        feedbackBanner.setVisible(true);
        feedbackBanner.setManaged(true);
    }

    private void showError(String message) {
        showBanner(message);
        feedbackBanner.getStyleClass().setAll("label", "badge-danger");
    }

    private Stage createEditStage(String title) {
        Stage s = new Stage();
        s.initOwner(profileNameLabel.getScene().getWindow());
        s.initModality(Modality.WINDOW_MODAL);
        s.setTitle(title);
        s.setWidth(460);
        s.setHeight(Math.min(620, s.getOwner().getHeight() * 0.92));
        return s;
    }

    private void showStage(Stage s, VBox box) {
        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        sp.setFitToHeight(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setStyle("-fx-background: -jd-cream; -fx-background-color: -jd-cream;");
        Scene sc = new Scene(sp);
        sc.getStylesheets().add(ProfileController.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        sc.getAccelerators().put(new javafx.scene.input.KeyCodeCombination(javafx.scene.input.KeyCode.ESCAPE), s::close);
        s.setScene(sc);
        s.showAndWait();
    }

    private void openUrl(String url) {
        try {
            URI uri = URI.create(webLink(url, "profile"));
            java.awt.Desktop.getDesktop().browse(uri);
        } catch (Exception ex) {
            showError("Could not open this link. Check the address and your default browser.");
        }
    }
}
