package com.rahul.jodaan.util;

import com.rahul.jodaan.controller.MainController;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorAvailabilitySlot;
import com.rahul.jodaan.model.MentorBooking;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Screen;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Student "My Bookings" and Mentor "My Sessions & Availability Manager" modal.
 */
public final class MyBookingsAndSlotsModal {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private MyBookingsAndSlotsModal() {}

    public static boolean canViewStudentBookings(User user) {
        return user != null && user.isActive() && !user.isGuest() && AppContext.auth().getCurrentProfile() != null
                && ("STUDENT".equalsIgnoreCase(user.getRole()) || AppContext.roleProfile().isDualRoleSeniorMentor(user));
    }

    public static void showStudentBookings() {
        User current = AppContext.auth().getCurrentUser();
        if (!canViewStudentBookings(current)) {
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("Sign in as a Verified Student to view bookings.");
            }
            return;
        }

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.setTitle("My Mentorship Bookings — " + current.getName());
        modal.setWidth(740);
        modal.setHeight(Math.min(620, Screen.getPrimary().getVisualBounds().getHeight() - 40));

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));

        Label title = new Label("My Mentorship Bookings");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
        VBox listBox = new VBox(10);

        renderBookings(modal, current, listBox);

        ScrollPane sp = new ScrollPane(listBox);
        sp.setFitToWidth(true);
        VBox.setVgrow(sp, Priority.ALWAYS);
        root.getChildren().addAll(title, sp);

        Scene sc = new Scene(root);
        sc.getStylesheets().add(MyBookingsAndSlotsModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        modal.setScene(sc);
        modal.showAndWait();
    }

    private static boolean confirm(Stage owner, String message) {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.YES);
        dialog.initOwner(owner);
        dialog.setHeaderText("Confirm change");
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.YES;
    }

    private static void showError(Stage owner, Exception ex) {
        Alert dialog = new Alert(Alert.AlertType.ERROR, ex.getMessage(), ButtonType.OK);
        dialog.setHeaderText("Couldn’t update the session");
        dialog.initOwner(owner);
        dialog.showAndWait();
    }

    private static Mentor approvedMentor(User user) {
        try {
            AppContext.trustGate().requireVerifiedMentor(user);
        } catch (SecurityException denied) {
            return null;
        }
        return AppContext.mentorBooking().getMentorForUser(user.getId());
    }

    public static boolean canManageSessions(User user) {
        return approvedMentor(user) != null;
    }

    public static void showMentorManager() {
        User actingUser = AppContext.auth().getCurrentUser();
        Mentor managed = approvedMentor(actingUser);
        if (managed == null) {
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("An approved mentor profile is required to manage sessions.");
            }
            return;
        }

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.setTitle("Mentor Availability & Sessions — " + managed.getName());
        modal.setWidth(780);
        modal.setHeight(Math.min(680, Screen.getPrimary().getVisualBounds().getHeight() - 40));

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));

        Label title = new Label("Mentor Availability & My Sessions (" + managed.getName() + ")");
        title.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        // Tab 1: Add & Manage Slots
        VBox slotBox = new VBox(10);
        slotBox.setPadding(new Insets(12));
        VBox form = new VBox(8);
        form.getStyleClass().add("soft-box");
        DatePicker dp = new DatePicker(LocalDate.now(IST).plusDays(2));
        dp.setEditable(false);
        TextField startF = new TextField("17:00");
        startF.setPromptText("Start HH:mm");
        TextField endF = new TextField("17:45");
        endF.setPromptText("End HH:mm");
        ComboBox<Integer> durBox = new ComboBox<>();
        durBox.getItems().addAll(30, 45, 60);
        durBox.setValue(45);
        ComboBox<String> modeBox = new ComboBox<>();
        modeBox.getItems().addAll("Online", "Offline", "Hybrid");
        modeBox.setValue("Online");
        TextField topicF = new TextField("1:1 Mentorship & Career Roadmap");
        TextField locF = new TextField("https://meet.jodaan.demo/session");
        TextField priceF = new TextField(String.valueOf(managed.getPriceInr()));
        if (!managed.isAllowPaid()) {
            priceF.setText("0");
            priceF.setDisable(true);
        }
        CheckBox recCheck = new CheckBox("Repeat weekly (+7 days)");
        Label formMsg = new Label();
        formMsg.setWrapText(true);
        Button addBtn = new Button("Add Availability Slot (IST)");
        addBtn.getStyleClass().add("primary-button");

        form.getChildren().addAll(
                new Label("Add New Time Slot (Asia/Kolkata)"),
                new HBox(8, field("Date", dp, 165), field("Start (HH:mm)", startF, 116), field("End (HH:mm)", endF, 116),
                        field("Minutes", durBox, 90), field("Mode", modeBox, 130)),
                new HBox(8, field("Topic", topicF, 240), field("Location or link", locF, 280), field("Fee (₹)", priceF, 108)),
                new HBox(12, recCheck, addBtn),
                formMsg
        );

        VBox slotsList = new VBox(8);
        renderSlots(modal, actingUser, managed, slotsList);

        addBtn.setOnAction(e -> {
            try {
                if (dp.getValue() == null) throw new IllegalArgumentException("Choose a date.");
                if (!priceF.getText().trim().matches("[0-9]{1,9}")) {
                    throw new IllegalArgumentException("Enter the fee in whole rupees, or 0 for a free session.");
                }
                int p = Integer.parseInt(priceF.getText().trim());
                if (topicF.getText().isBlank() || locF.getText().isBlank()) {
                    throw new IllegalArgumentException("Enter a topic and a meeting location or link.");
                }
                LocalTime start = LocalTime.parse(startF.getText().trim());
                LocalTime end = LocalTime.parse(endF.getText().trim());
                if (!end.isAfter(start) || !end.equals(start.plusMinutes(durBox.getValue()))) {
                    throw new IllegalArgumentException("Choose an end time that matches the session duration.");
                }
                AppContext.mentorBooking().addAvailabilitySlot(actingUser, managed.getId(),
                        dp.getValue().toString(), startF.getText(), endF.getText(),
                        durBox.getValue(), modeBox.getValue(), locF.getText(), topicF.getText(), 1, p, recCheck.isSelected());
                formMsg.setStyle("-fx-text-fill: -jd-good;");
                formMsg.setText("Slot added!");
                renderSlots(modal, actingUser, managed, slotsList);
            } catch (java.time.format.DateTimeParseException ex) {
                formMsg.setStyle("-fx-text-fill: -jd-danger;");
                formMsg.setText("Enter start and end times in 24-hour format, for example 17:00.");
            } catch (Exception ex) {
                formMsg.setStyle("-fx-text-fill: -jd-danger;");
                formMsg.setText(ex.getMessage());
            }
        });

        slotBox.getChildren().addAll(form, slotsList);
        ScrollPane slotScroll = new ScrollPane(slotBox);
        slotScroll.setFitToWidth(true);

        // Tab 2: Mentor My Sessions & Paid Earnings
        VBox sessBox = new VBox(10);
        sessBox.setPadding(new Insets(12));
        renderSessions(modal, actingUser, managed, sessBox, slotsList);
        ScrollPane sessScroll = new ScrollPane(sessBox);
        sessScroll.setFitToWidth(true);

        tabs.getTabs().addAll(new Tab("Availability Slots", slotScroll), new Tab("My Sessions & Earnings", sessScroll));
        root.getChildren().addAll(title, tabs);

        Scene sc = new Scene(root);
        sc.getStylesheets().add(MyBookingsAndSlotsModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        modal.setScene(sc);
        modal.showAndWait();
    }

    private static void renderBookings(Stage modal, User current, VBox listBox) {
        listBox.getChildren().clear();
        List<MentorBooking> bookings = AppContext.mentorBooking().getBookingsForStudent(current.getId());
        if (bookings.isEmpty()) {
            Label empty = new Label("No bookings yet. Open any mentor profile to book an available slot.");
            empty.getStyleClass().add("muted-text");
            listBox.getChildren().add(empty);
            return;
        }
        for (MentorBooking b : bookings) {
            VBox card = new VBox(6);
            card.getStyleClass().add("card");
            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label mName = new Label(b.getMentorName() + " • " + (b.getTopic() != null ? b.getTopic() : "Mentorship"));
            mName.setStyle("-fx-font-weight: bold; -fx-font-size: 14.5px; -fx-text-fill: -jd-cocoa;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label st = new Label(b.getBookingStatus());
            st.getStyleClass().add("CONFIRMED".equals(b.getBookingStatus()) || "COMPLETED".equals(b.getBookingStatus())
                    ? "badge-success" : ("PENDING_PAYMENT".equals(b.getBookingStatus()) ? "badge-warning" : "badge-danger"));
            top.getChildren().addAll(mName, sp, st);

            Label meta = new Label(b.getSlotDate() + " • " + b.getStartTime() + "-" + b.getEndTime() + " IST • "
                    + b.getMode() + " (" + b.getLocationOrLink() + ") • "
                    + (b.getPriceInr() <= 0 ? "Free" : "₹" + b.getPriceInr()));
            meta.setWrapText(true);
            meta.getStyleClass().add("card-subtitle");

            Label goal = new Label("Goal: " + b.getStudentGoal());
            goal.setWrapText(true);
            goal.getStyleClass().add("muted-text");

            HBox actions = new HBox(8);
            if ("CONFIRMED".equals(b.getBookingStatus()) || "PENDING_PAYMENT".equals(b.getBookingStatus())) {
                Button cancelBtn = new Button("Cancel Booking");
                cancelBtn.getStyleClass().add("danger-button");
                cancelBtn.setOnAction(e -> {
                    if (!confirm(modal, "Cancel the booking with " + b.getMentorName() + " on " + b.getSlotDate() + "?")) return;
                    try {
                        AppContext.mentorBooking().cancelBookingByStudent(current, b.getId(), "Cancelled by student");
                        if (MainController.getInstance() != null) {
                            MainController.getInstance().showToast("Booking cancelled.");
                        }
                        renderBookings(modal, current, listBox);
                    } catch (Exception ex) {
                        showError(modal, ex);
                    }
                });
                actions.getChildren().add(cancelBtn);
            }
            if ("COMPLETED".equals(b.getBookingStatus())) {
                Button revBtn = new Button("Open Mentor & Review");
                revBtn.getStyleClass().add("primary-button");
                revBtn.setOnAction(e -> MentorProfileModal.show(b.getMentorId(), null));
                actions.getChildren().add(revBtn);
            }
            if (b.getCancellationReason() != null && !b.getCancellationReason().isBlank()) {
                Label cr = new Label("Reason: " + b.getCancellationReason());
                cr.getStyleClass().add("muted-text");
                card.getChildren().addAll(top, meta, goal, cr, actions);
            } else {
                card.getChildren().addAll(top, meta, goal, actions);
            }
            listBox.getChildren().add(card);
        }
    }

    private static void renderSessions(Stage modal, User actingUser, Mentor managed, VBox sessBox, VBox slotsList) {
        sessBox.getChildren().clear();
        if (managed.isAllowPaid()) {
            List<PaymentRecord> mPay = AppContext.mentorBooking().getPaymentsForMentor(managed.getId());
            int earned = mPay.stream().filter(p -> "SUCCESS".equals(p.getStatus())).mapToInt(PaymentRecord::getAmountInr).sum();
            Label earnLbl = new Label("Paid Mentor Earnings (Demo): Total Earned = ₹" + earned + " • Paid Sessions = "
                    + mPay.stream().filter(p -> "SUCCESS".equals(p.getStatus())).count());
            earnLbl.getStyleClass().add("badge-success");
            sessBox.getChildren().add(earnLbl);
        }

        List<MentorBooking> sessions = AppContext.mentorBooking().getBookingsForMentor(managed.getId());
        if (sessions.isEmpty()) sessBox.getChildren().add(new Label("No sessions booked yet."));
        for (MentorBooking b : sessions) {
            VBox card = new VBox(6);
            card.getStyleClass().add("card");
            Label l = new Label(b.getStudentName() + " • " + b.getSlotDate() + " " + b.getStartTime() + " IST [" + b.getBookingStatus() + "]");
            l.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
            Label g = new Label("Student Goal: " + b.getStudentGoal());
            g.setWrapText(true);
            g.getStyleClass().add("card-subtitle");
            HBox acts = new HBox(8);
            if ("CONFIRMED".equals(b.getBookingStatus())) {
                Button compBtn = new Button("Mark Completed");
                compBtn.getStyleClass().add("primary-button");
                compBtn.setOnAction(e -> {
                    if (!confirm(modal, "Mark this session with " + b.getStudentName() + " as completed?")) return;
                    try {
                        AppContext.mentorBooking().markSessionCompleted(actingUser, b.getId());
                        renderSessions(modal, actingUser, managed, sessBox, slotsList);
                        renderSlots(modal, actingUser, managed, slotsList);
                    } catch (RuntimeException ex) {
                        showError(modal, ex);
                    }
                });
                Button cancBtn = new Button("Cancel with Reason");
                cancBtn.getStyleClass().add("danger-button");
                cancBtn.setOnAction(e -> {
                    TextInputDialog td = new TextInputDialog("Schedule conflict");
                    td.initOwner(modal);
                    td.setHeaderText("Enter cancellation reason (required)");
                    Optional<String> r = td.showAndWait();
                    r.ifPresent(reason -> {
                        try {
                            AppContext.mentorBooking().cancelBookingByMentor(actingUser, b.getId(), reason);
                            renderSessions(modal, actingUser, managed, sessBox, slotsList);
                            renderSlots(modal, actingUser, managed, slotsList);
                        } catch (RuntimeException ex) {
                            showError(modal, ex);
                        }
                    });
                });
                acts.getChildren().addAll(compBtn, cancBtn);
            }
            card.getChildren().addAll(l, g, acts);
            sessBox.getChildren().add(card);
        }
    }

    private static void renderSlots(Stage modal, User actingUser, Mentor managed, VBox slotsList) {
        slotsList.getChildren().clear();
        for (MentorAvailabilitySlot s : AppContext.mentorBooking().getSlotsForMentor(managed.getId())) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card");
            Label l = new Label(s.getSlotDate() + " • " + s.getDisplayTime() + " • " + s.getMode()
                    + " • " + s.getPriceDisplay() + " [" + s.getStatus() + (s.isBlocked() ? " / BLOCKED" : "") + "]");
            l.setWrapText(true);
            HBox.setHgrow(l, Priority.ALWAYS);
            Button blockBtn = new Button(s.isBlocked() ? "Unblock" : "Block");
            boolean editable = "AVAILABLE".equals(s.getStatus()) &&
                    LocalDateTime.of(LocalDate.parse(s.getSlotDate()), LocalTime.parse(s.getStartTime())).isAfter(LocalDateTime.now(IST));
            blockBtn.setDisable(!editable);
            blockBtn.getStyleClass().add("compact-secondary-button");
            blockBtn.setOnAction(e -> {
                try {
                    AppContext.mentorBooking().toggleSlotBlocked(actingUser, s.getId(), !s.isBlocked());
                    renderSlots(modal, actingUser, managed, slotsList);
                } catch (RuntimeException ex) {
                    showError(modal, ex);
                }
            });
            Button delBtn = new Button("Delete");
            delBtn.setDisable(!editable);
            delBtn.getStyleClass().add("danger-button");
            delBtn.setOnAction(e -> {
                if (!confirm(modal, "Delete the slot on " + s.getSlotDate() + " at " + s.getStartTime() + " IST?")) return;
                try {
                    AppContext.mentorBooking().deleteFutureUnbookedSlot(actingUser, s.getId());
                    renderSlots(modal, actingUser, managed, slotsList);
                } catch (Exception ex) {
                    showError(modal, ex);
                }
            });
            row.getChildren().addAll(l, blockBtn, delBtn);
            slotsList.getChildren().add(row);
        }
    }

    private static VBox field(String title, Control control, double width) {
        Label label = new Label(title);
        label.getStyleClass().add("stat-label");
        label.setLabelFor(control);
        control.setMinWidth(0);
        control.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(4, label, control);
        box.setPrefWidth(width);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }
}
