package com.rahul.jodaan.util;

import com.rahul.jodaan.model.College;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.DemoOtpService;
import com.rahul.jodaan.service.EmailOtpService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Campus Trust Gate UI modals:
 * 1. Student Activation via Roster + 6-digit College Email OTP
 * 2. Credential Login (Email or Reg No + Password)
 * 3. Forgot Password OTP
 * 4. Teacher / Alumni / Industry Mentor Verification Application
 */
public final class TrustGateModal {

    private static final String TITLE_STYLE = "-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;";
    private static final String SUBTITLE_STYLE = "-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;";
    private static final String SUCCESS_STYLE = "-fx-font-size: 12px; -fx-text-fill: -jd-good;";
    private static final String ERROR_STYLE = "-fx-font-size: 12px; -fx-text-fill: -jd-danger;";
    private static final String OTP_STYLE = "-fx-font-size: 12px; -fx-text-fill: -jd-cocoa; -fx-background-color: -jd-butter; -fx-padding: 8 12; -fx-background-radius: 10;";

    private TrustGateModal() {}

    public static void showStudentActivationModal(Runnable onActivated) {
        Stage modal = createModal("Campus Trust Gate — Activate Student Account", 520, 620);
        VBox root = baseContainer();

        Label title = new Label("Student Account Activation");
        title.setStyle(TITLE_STYLE);
        boolean demo = AppContext.trustGate().getOtpService().isDemoMode();
        Label sub = new Label(demo
                ? "Offline demo. Choose a sample student or enter a roster registration number to generate a code here."
                : "Use your registration number to request a code at your college email address.");
        sub.setWrapText(true);
        sub.setMinHeight(Region.USE_PREF_SIZE);
        sub.setStyle(SUBTITLE_STYLE + " -fx-line-spacing: 2;");

        ComboBox<College> collegeBox = new ComboBox<>();
        List<College> colleges = AppContext.users().findAllColleges();
        TextField collegeSearchField = buildSearchableCollegePicker(colleges, collegeBox);

        TextField regField = new TextField();
        regField.setPromptText("Registration Number (e.g. 22105126045)");

        Button sendOtpBtn = new Button(demo ? "Generate demo OTP" : "Send college email OTP");
        sendOtpBtn.getStyleClass().add("primary-button");

        FlowPane demoFillRow = new FlowPane(8, 8);
        demoFillRow.setVisible(demo);
        demoFillRow.setManaged(demo);
        demoFillRow.setAlignment(Pos.CENTER_LEFT);
        Button fillJamuiBtn = new Button("Try GEC Jamui");
        fillJamuiBtn.getStyleClass().add("compact-secondary-button");
        fillJamuiBtn.setOnAction(e -> {
            collegeSearchField.clear();
            colleges.stream().filter(c -> c.getName().contains("Jamui")).findFirst().ifPresent(collegeBox::setValue);
            regField.setText("22105126045");
            sendOtpBtn.fire();
        });
        Button fillBceBtn = new Button("Try BCE Bhagalpur");
        fillBceBtn.getStyleClass().add("compact-secondary-button");
        fillBceBtn.setOnAction(e -> {
            collegeSearchField.clear();
            colleges.stream().filter(c -> c.getName().contains("Bhagalpur")).findFirst().ifPresent(collegeBox::setValue);
            regField.setText("22101105012");
            sendOtpBtn.fire();
        });
        demoFillRow.getChildren().addAll(fillJamuiBtn, fillBceBtn);

        Label otpNotice = new Label();
        otpNotice.setWrapText(true);
        otpNotice.setMinHeight(Region.USE_PREF_SIZE);
        otpNotice.setStyle(OTP_STYLE);
        otpNotice.setVisible(false);
        otpNotice.setManaged(false);

        TextField otpField = new TextField();
        otpField.setPromptText("Enter 6-digit OTP");

        PasswordField passField = new PasswordField();
        passField.setPromptText("Create password (min 6 chars)");

        Label status = new Label();
        status.setWrapText(true);
        status.setStyle(ERROR_STYLE);

        Button verifyBtn = new Button("Verify OTP & Activate Account");
        verifyBtn.getStyleClass().add("primary-button");
        verifyBtn.setDisable(true);

        sendOtpBtn.setOnAction(e -> {
            try {
                College c = collegeBox.getValue();
                if (c == null) throw new IllegalArgumentException("Select your college.");
                EmailOtpService.OtpDispatchResult res = AppContext.trustGate().requestStudentActivationOtp(c.getId(), regField.getText());
                otpNotice.setText(res.noticeMessage());
                otpNotice.setVisible(true);
                otpNotice.setManaged(true);
                fillDemoCode(res, otpField);
                verifyBtn.setDisable(false);
                if (res.demoMode()) passField.requestFocus();
                else otpField.requestFocus();
                status.setStyle(SUCCESS_STYLE);
                status.setText("OTP valid for 5 minutes (max 3 attempts). Masked email: " + res.maskedEmail());
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        verifyBtn.setOnAction(e -> {
            try {
                College c = collegeBox.getValue();
                if (c == null) throw new IllegalArgumentException("Select your college.");
                User activated = AppContext.trustGate().verifyOtpAndActivateStudent(
                        c.getId(), regField.getText(), otpField.getText(), passField.getText());
                AppContext.auth().setSessionUser(activated);
                modal.close();
                if (onActivated != null) onActivated.run();
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        root.getChildren().addAll(title, sub,
                fieldLabel("College (" + colleges.size() + " BEU Colleges)"), collegeSearchField, collegeBox,
                fieldLabel("Registration Number"), regField,
                demoFillRow,
                sendOtpBtn, otpNotice,
                fieldLabel("6-Digit OTP"), otpField,
                fieldLabel("New Password"), passField,
                status, verifyBtn);
        showModal(modal, root);
    }

    public static void showPasswordLoginModal(Runnable onSuccess) {
        Stage modal = createModal("Sign In — Jodaan", 440, 380);
        VBox root = baseContainer();

        Label title = new Label("Sign In with Credentials");
        title.setStyle(TITLE_STYLE);
        Label sub = new Label("Use your verified college email or registration number + password.");
        sub.setWrapText(true);
        sub.setStyle(SUBTITLE_STYLE);

        TextField idField = new TextField();
        idField.setPromptText("College Email or Registration Number");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Password");

        Label status = new Label();
        status.setWrapText(true);
        status.setStyle(ERROR_STYLE);

        Button loginBtn = new Button("Sign In");
        loginBtn.getStyleClass().add("primary-button");
        loginBtn.setMaxWidth(Double.MAX_VALUE);
        loginBtn.setOnAction(e -> {
            try {
                User user = AppContext.trustGate().loginWithCredentials(idField.getText(), passField.getText());
                AppContext.auth().setSessionUser(user);
                modal.close();
                if (onSuccess != null) onSuccess.run();
            } catch (Exception ex) {
                status.setText(ex.getMessage());
            }
        });

        root.getChildren().addAll(title, sub,
                fieldLabel("College Email or Registration Number"), idField,
                fieldLabel("Password"), passField,
                status, loginBtn);
        showModal(modal, root);
    }

    public static void showForgotPasswordModal() {
        Stage modal = createModal("Reset Password — College Email OTP", 460, 440);
        VBox root = baseContainer();

        Label title = new Label("Forgot Password");
        title.setStyle(TITLE_STYLE);
        TextField idField = new TextField();
        idField.setPromptText("College Email or Registration Number");

        Label otpNotice = new Label();
        otpNotice.setWrapText(true);
        otpNotice.setMinHeight(Region.USE_PREF_SIZE);
        otpNotice.setStyle(OTP_STYLE);
        otpNotice.setVisible(false);
        otpNotice.setManaged(false);

        Button sendOtpBtn = new Button(AppContext.trustGate().getOtpService().isDemoMode()
                ? "Generate demo OTP" : "Send reset OTP");
        sendOtpBtn.getStyleClass().add("primary-button");

        TextField otpField = new TextField();
        otpField.setPromptText("6-digit OTP");
        PasswordField newPass = new PasswordField();
        newPass.setPromptText("New password (min 6 chars)");

        Label status = new Label();
        status.setWrapText(true);

        Button resetBtn = new Button("Reset Password");
        resetBtn.getStyleClass().add("primary-button");
        resetBtn.setDisable(true);

        sendOtpBtn.setOnAction(e -> {
            try {
                EmailOtpService.OtpDispatchResult res = AppContext.trustGate().requestPasswordResetOtp(idField.getText());
                otpNotice.setText(res.noticeMessage());
                otpNotice.setVisible(true);
                otpNotice.setManaged(true);
                fillDemoCode(res, otpField);
                resetBtn.setDisable(false);
                status.setStyle(SUCCESS_STYLE);
                status.setText(res.demoMode() ? "Demo OTP ready. Enter your new password." : "OTP sent to " + res.maskedEmail());
                if (res.demoMode()) newPass.requestFocus();
                else otpField.requestFocus();
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        resetBtn.setOnAction(e -> {
            try {
                AppContext.trustGate().resetPasswordWithOtp(idField.getText(), otpField.getText(), newPass.getText());
                modal.close();
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        root.getChildren().addAll(title, fieldLabel("College Email or Registration Number"), idField,
                sendOtpBtn, otpNotice, fieldLabel("OTP"), otpField, fieldLabel("New Password"), newPass,
                status, resetBtn);
        showModal(modal, root);
    }

    public static void showMentorApplicationModal() {
        Stage modal = createModal("Apply as Verified Mentor", 540, 640);
        VBox root = baseContainer();

        Label title = new Label("Mentor Verification Application");
        title.setStyle(TITLE_STYLE);
        Label sub = new Label("Faculty, Alumni & Industry mentors require email OTP and College Admin/TPO approval before becoming bookable.");
        sub.setWrapText(true);
        sub.setStyle(SUBTITLE_STYLE);

        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().addAll("Verified Faculty Mentor", "Verified Alumni Mentor", "Verified Industry Mentor", "Senior Student Mentor");
        typeBox.getSelectionModel().selectFirst();
        typeBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<College> collegeBox = new ComboBox<>();
        List<College> mentorColleges = AppContext.users().findAllColleges();
        TextField mentorCollegeSearch = buildSearchableCollegePicker(mentorColleges, collegeBox);

        TextField nameField = new TextField();
        nameField.setPromptText("Full Name (e.g. Prof. Ankit Kumar)");
        TextField emailField = new TextField();
        emailField.setPromptText("Official / College Email");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Create password (min 6 chars)");
        TextField empIdField = new TextField();
        empIdField.setPromptText("Employee ID / Alumni Roll / LinkedIn Proof");
        TextField deptField = new TextField();
        deptField.setPromptText("Department (e.g. CSE, ECE)");
        TextField desigField = new TextField();
        desigField.setPromptText("Designation (e.g. Assistant Professor / SDE-2)");
        TextField topicsField = new TextField("Java, DSA, GenAI, Internship guidance");
        TextField priceField = new TextField("0");
        priceField.setPromptText("Session Price INR (0 = Free, Faculty default Free)");
        TextArea proofArea = new TextArea();
        proofArea.setPromptText("Short bio & proof details for TPO/Admin review");
        proofArea.setPrefRowCount(2);

        Label otpNotice = new Label();
        otpNotice.setWrapText(true);
        otpNotice.setMinHeight(Region.USE_PREF_SIZE);
        otpNotice.setStyle(OTP_STYLE);
        otpNotice.setVisible(false);
        otpNotice.setManaged(false);

        TextField otpField = new TextField();
        otpField.setPromptText("6-digit Email OTP");

        Button sendOtpBtn = new Button(AppContext.trustGate().getOtpService().isDemoMode()
                ? "Generate demo OTP" : "Send email OTP");
        sendOtpBtn.getStyleClass().add("secondary-button");

        Label status = new Label();
        status.setWrapText(true);

        Button submitBtn = new Button("Submit for Admin Approval");
        submitBtn.getStyleClass().add("primary-button");

        sendOtpBtn.setOnAction(e -> {
            try {
                EmailOtpService.OtpDispatchResult res = AppContext.trustGate().requestMentorEmailOtp(emailField.getText());
                fillDemoCode(res, otpField);
                otpNotice.setText(res.noticeMessage());
                otpNotice.setVisible(true);
                otpNotice.setManaged(true);
                status.setStyle(SUCCESS_STYLE);
                status.setText("OTP ready for " + res.maskedEmail());
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        submitBtn.setOnAction(e -> {
            try {
                int price = 0;
                try { price = Integer.parseInt(priceField.getText().trim()); } catch (Exception ignored) {}
                College c = collegeBox.getValue();
                int reqId = AppContext.trustGate().submitMentorApplication(
                        null, nameField.getText().trim(), emailField.getText().trim(), passField.getText(),
                        c != null ? c.getId() : 1, typeBox.getValue(), empIdField.getText().trim(),
                        deptField.getText().trim(), desigField.getText().trim(), c != null ? c.getName() : "BEU",
                        desigField.getText().trim() + " • " + deptField.getText().trim(),
                        proofArea.getText().trim(), topicsField.getText().trim(), "Hinglish,English",
                        proofArea.getText().trim(), price, otpField.getText().trim());
                status.setStyle(SUCCESS_STYLE);
                status.setText("Application #" + reqId + " submitted! Status: PENDING_APPROVAL. Profile will become bookable after Admin approval.");
                submitBtn.setDisable(true);
            } catch (Exception ex) {
                status.setStyle(ERROR_STYLE);
                status.setText(ex.getMessage());
            }
        });

        HBox row1 = new HBox(8, empIdField, deptField);
        HBox row2 = new HBox(8, desigField, priceField);
        root.getChildren().addAll(title, sub,
                fieldLabel("Mentor Type"), typeBox,
                fieldLabel("College (" + mentorColleges.size() + " BEU Colleges)"), mentorCollegeSearch, collegeBox,
                fieldLabel("Full Name"), nameField,
                fieldLabel("Official / College Email"), emailField,
                fieldLabel("Password"), passField,
                fieldLabel("Employee/Roll ID & Department"), row1,
                fieldLabel("Designation & Price INR (0 = Free)"), row2,
                fieldLabel("Mentorship Topics"), topicsField,
                fieldLabel("Bio & Proof Details"), proofArea,
                sendOtpBtn, otpNotice,
                fieldLabel("Email OTP"), otpField,
                status, submitBtn);
        showModal(modal, root);
    }

    private static void fillDemoCode(EmailOtpService.OtpDispatchResult result, TextField field) {
        if (result.demoMode() && AppContext.trustGate().getOtpService() instanceof DemoOtpService demo) {
            field.setText(demo.getLastDemoOtpForUi());
        } else {
            field.clear();
        }
    }

    private static TextField buildSearchableCollegePicker(List<College> allColleges, ComboBox<College> collegeBox) {
        collegeBox.getItems().setAll(allColleges);
        if (!allColleges.isEmpty()) collegeBox.getSelectionModel().select(0);
        collegeBox.setMaxWidth(Double.MAX_VALUE);
        collegeBox.setConverter(new StringConverter<>() {
            @Override public String toString(College c) { return c == null ? "" : c.getName(); }
            @Override public College fromString(String s) { return null; }
        });

        TextField search = new TextField();
        search.setPromptText("Search " + allColleges.size() + " BEU colleges (e.g. Jamui, Katihar, Gaya)...");
        search.textProperty().addListener((obs, ov, nv) -> {
            String q = nv == null ? "" : nv.trim().toLowerCase();
            List<College> filtered = q.isEmpty()
                    ? allColleges
                    : allColleges.stream()
                        .filter(c -> c.getName().toLowerCase().contains(q)
                                || (c.getDistrict() != null && c.getDistrict().toLowerCase().contains(q)))
                        .toList();
            collegeBox.getItems().setAll(filtered);
            if (!filtered.isEmpty()) {
                collegeBox.getSelectionModel().select(0);
            }
        });
        return search;
    }

    private static Label fieldLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: -jd-muted;");
        return l;
    }

    private static Stage createModal(String title, double w, double h) {
        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.setTitle(title);
        var bounds = javafx.stage.Screen.getPrimary().getVisualBounds();
        modal.setWidth(Math.min(w, bounds.getWidth() - 24));
        modal.setHeight(Math.min(h, bounds.getHeight() - 24));
        return modal;
    }

    private static VBox baseContainer() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(22));
        root.setStyle("-fx-background-color: -jd-paper;");
        return root;
    }

    private static void showModal(Stage modal, VBox content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setStyle("-fx-background-color: -jd-paper; -fx-background: -jd-paper; -fx-border-color: transparent; -fx-padding: 0;");
        Scene scene = new Scene(sp);
        scene.getStylesheets().add(TrustGateModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        modal.setScene(scene);
        modal.showAndWait();
    }
}
