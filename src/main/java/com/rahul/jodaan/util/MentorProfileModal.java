package com.rahul.jodaan.util;

import com.rahul.jodaan.controller.MainController;
import com.rahul.jodaan.model.MaskedPaymentMethod;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorAvailabilitySlot;
import com.rahul.jodaan.model.MentorBooking;
import com.rahul.jodaan.model.MentorReview;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.SimulatedPaymentService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Rich Mentor Profile modal with Availability Calendar & Slot Booking,
 * Simulated Payment Checkout, and Verified Reviews + Rating Distribution.
 */
public final class MentorProfileModal {

    private MentorProfileModal() {}

    public static void show(int mentorId, Runnable onBookedOrReviewed) {
        Mentor mentor = AppContext.mentorBooking().getMentorById(mentorId);
        if (mentor == null) return;

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.setTitle(mentor.getName() + " — Mentor Profile");
        modal.setWidth(780);
        modal.setHeight(Math.min(720, javafx.stage.Screen.getPrimary().getVisualBounds().getHeight() - 40));

        VBox root = new VBox(14);
        root.setPadding(new Insets(20));

        // Header Card
        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("card");

        Label avatar = new Label(CinematicArtwork.initials(mentor.getName().replaceFirst("^(Er\\.|Dr\\.|Prof\\.)\\s+", "")));
        avatar.getStyleClass().add("avatar-circle-lg");

        VBox hInfo = new VBox(5);
        HBox.setHgrow(hInfo, Priority.ALWAYS);
        HBox nameRow = new HBox(8);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label nameLbl = new Label(mentor.getName());
        nameLbl.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
        Label typeBadge = new Label("✓ " + mentor.getMentorType());
        typeBadge.getStyleClass().add("badge-success");
        Label priceBadge = new Label(mentor.getPriceDisplay());
        priceBadge.getStyleClass().add(mentor.getPriceInr() <= 0 ? "badge-neutral" : "badge-warning");
        nameRow.getChildren().addAll(nameLbl, typeBadge, priceBadge);

        String roleLine = (mentor.getDesignation() != null ? mentor.getDesignation() : mentor.getExpertise())
                + " • " + (mentor.getCompanyOrCollege() != null ? mentor.getCompanyOrCollege() : mentor.getCollegeName());
        Label roleLbl = new Label(roleLine);
        roleLbl.setWrapText(true);
        roleLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: -jd-ink;");

        Label statsLbl = new Label(String.format("★ %.1f  •  %d reviews  •  %d completed sessions  •  Languages: %s  •  Durations: %s min",
                mentor.getRating(), mentor.getTotalReviews(), mentor.getCompletedSessions(),
                mentor.getLanguage(), mentor.getSessionDurations()));
        statsLbl.setWrapText(true);
        statsLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: -jd-good; -fx-font-weight: bold;");

        hInfo.getChildren().addAll(nameRow, roleLbl, statsLbl);

        Button reportBtn = new Button("Report");
        reportBtn.getStyleClass().add("compact-secondary-button");
        reportBtn.setMinWidth(Region.USE_PREF_SIZE);
        reportBtn.setMinHeight(Region.USE_PREF_SIZE);
        reportBtn.setOnAction(e -> {
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("Report submitted to College Admin / TPO audit queue.");
            }
        });
        header.getChildren().addAll(avatar, hInfo, reportBtn);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Tab profileTab = new Tab("Profile & Bio", buildBioTab(mentor));
        Tab bookingTab = new Tab("Availability & Book (IST)", buildBookingTab(mentor, modal, onBookedOrReviewed));
        Tab reviewsTab = new Tab("Reviews (" + mentor.getTotalReviews() + ")", buildReviewsTab(mentor, onBookedOrReviewed));
        tabs.getTabs().addAll(profileTab, bookingTab, reviewsTab);

        root.getChildren().addAll(header, tabs);

        Scene scene = new Scene(root);
        scene.getStylesheets().add(MentorProfileModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        modal.setScene(scene);
        modal.showAndWait();
    }

    private static ScrollPane buildBioTab(Mentor m) {
        VBox box = new VBox(12);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: -jd-paper;");

        if (m.getHeadline() != null) {
            Label hl = new Label(m.getHeadline());
            hl.setWrapText(true);
            hl.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");
            box.getChildren().add(hl);
        }
        if (m.getBio() != null && !m.getBio().isBlank()) {
            Label bio = new Label(m.getBio());
            bio.setWrapText(true);
            bio.getStyleClass().add("body-text");
            box.getChildren().add(bio);
        }

        Label skTitle = new Label("Skills & Mentorship Topics");
        skTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa; -fx-font-size: 13px;");
        FlowPane chips = new FlowPane(6, 6);
        java.util.Set<String> seenSkills = new java.util.HashSet<>();
        for (String s : m.getSkills()) {
            if (s != null && !s.isBlank() && seenSkills.add(s.trim().toLowerCase(java.util.Locale.ROOT))) {
                Label c = new Label(s.trim());
                c.getStyleClass().add("skill-chip");
                chips.getChildren().add(c);
            }
        }
        if (m.getTopics() != null) {
            for (String t : m.getTopics().split(",")) {
                String trimmed = t.trim();
                if (!trimmed.isBlank() && seenSkills.add(trimmed.toLowerCase(java.util.Locale.ROOT))) {
                    Label c = new Label(trimmed);
                    c.getStyleClass().add("badge-neutral");
                    chips.getChildren().add(c);
                }
            }
        }
        box.getChildren().addAll(skTitle, chips);

        if (m.getAchievements() != null && !m.getAchievements().isBlank()) {
            VBox achBox = new VBox(4);
            achBox.getStyleClass().add("soft-box");
            Label aHead = new Label("Experience & Achievements");
            aHead.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa; -fx-font-size: 13px;");
            Label aBody = new Label(m.getAchievements());
            aBody.setWrapText(true);
            aBody.getStyleClass().add("card-subtitle");
            achBox.getChildren().addAll(aHead, aBody);
            box.getChildren().add(achBox);
        }

        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        return sp;
    }

    private static ScrollPane buildBookingTab(Mentor mentor, Stage parentModal, Runnable onBooked) {
        VBox box = new VBox(12);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: -jd-paper;");

        HBox filterBar = new HBox(10);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        Label tzLbl = new Label("Timezone: Asia/Kolkata (IST)");
        tzLbl.getStyleClass().add("badge-neutral");
        DatePicker dateFilter = new DatePicker();
        dateFilter.setPromptText("Filter by date");
        Button clearDateBtn = new Button("All Upcoming");
        clearDateBtn.getStyleClass().add("compact-secondary-button");
        filterBar.getChildren().addAll(tzLbl, dateFilter, clearDateBtn);

        FlowPane slotsGrid = new FlowPane(10, 10);
        VBox summaryBox = new VBox(8);
        summaryBox.getStyleClass().add("soft-box");
        summaryBox.setVisible(false);
        summaryBox.setManaged(false);

        final MentorAvailabilitySlot[] selectedSlot = new MentorAvailabilitySlot[1];
        Label summaryTitle = new Label("Booking Summary");
        summaryTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: -jd-cocoa;");
        Label summaryDetails = new Label();
        summaryDetails.setWrapText(true);
        summaryDetails.getStyleClass().add("card-subtitle");
        TextArea goalArea = new TextArea();
        goalArea.setPromptText("Write your goal or specific question for this mentorship session...");
        goalArea.setPrefRowCount(2);
        Label statusLbl = new Label();
        statusLbl.setWrapText(true);
        Button confirmBtn = new Button("Confirm Booking");
        confirmBtn.getStyleClass().add("primary-button");

        summaryBox.getChildren().addAll(summaryTitle, summaryDetails, goalArea, statusLbl, confirmBtn);

        Runnable refreshSlots = () -> {
            slotsGrid.getChildren().clear();
            LocalDate filterD = dateFilter.getValue();
            List<MentorAvailabilitySlot> all = AppContext.mentorBooking().getSlotsForMentor(mentor.getId());
            LocalDateTime nowIst = LocalDateTime.now(AppContext.mentorBooking().IST);

            for (MentorAvailabilitySlot s : all) {
                LocalDateTime slotDt = LocalDateTime.of(LocalDate.parse(s.getSlotDate()), LocalTime.parse(s.getStartTime()));
                if (slotDt.isBefore(nowIst)) continue; // Hide past slots
                if (filterD != null && !s.getSlotDate().equals(filterD.toString())) continue;

                boolean avail = "AVAILABLE".equalsIgnoreCase(s.getStatus()) && !s.isBlocked();
                Button slotBtn = new Button(s.getSlotDate() + "\n" + s.getStartTime() + " - " + s.getEndTime()
                        + " IST\n" + s.getMode() + " • " + s.getPriceDisplay());
                slotBtn.setPrefWidth(195);
                slotBtn.setWrapText(true);
                if (avail) {
                    slotBtn.setStyle("-fx-background-color: -jd-surface; -fx-border-color: -jd-good; " +
                            "-fx-border-radius: 12; -fx-background-radius: 12; -fx-text-fill: -jd-good; -fx-font-size: 11.5px; -fx-padding: 10; -fx-cursor: hand;");
                    slotBtn.setOnAction(e -> {
                        selectedSlot[0] = s;
                        summaryDetails.setText("Mentor: " + mentor.getName() + "\nDate & Time: " + s.getSlotDate()
                                + " • " + s.getDisplayTime() + "\nMode: " + s.getMode() + " (" + s.getLocationOrLink()
                                + ")\nTopic: " + s.getTopic() + "\nPrice: " + s.getPriceDisplay());
                        confirmBtn.setText(s.getPriceInr() <= 0 ? "Confirm Free Booking" : "Proceed to Demo Payment (" + s.getPriceDisplay() + ")");
                        summaryBox.setVisible(true);
                        summaryBox.setManaged(true);
                        statusLbl.setText("");
                    });
                } else {
                    slotBtn.setDisable(true);
                    slotBtn.setStyle("-fx-background-color: -jd-paper; -fx-border-color: -jd-line; " +
                            "-fx-border-radius: 12; -fx-background-radius: 12; -fx-text-fill: -jd-ink; -fx-font-size: 11.5px; -fx-padding: 10;");
                }
                slotsGrid.getChildren().add(slotBtn);
            }
            if (slotsGrid.getChildren().isEmpty()) {
                Label empty = new Label("No upcoming slots match this filter.");
                empty.getStyleClass().add("muted-text");
                slotsGrid.getChildren().add(empty);
            }
        };

        dateFilter.setOnAction(e -> refreshSlots.run());
        clearDateBtn.setOnAction(e -> { dateFilter.setValue(null); refreshSlots.run(); });
        refreshSlots.run();

        confirmBtn.setOnAction(e -> {
            if (selectedSlot[0] == null) return;
            try {
                User current = AppContext.auth().getCurrentUser();
                MentorBooking booking = AppContext.mentorBooking().bookSlot(current, selectedSlot[0].getId(), goalArea.getText());
                if (booking.getPriceInr() <= 0) {
                    statusLbl.setStyle("-fx-text-fill: -jd-good; -fx-font-size: 12px;");
                    statusLbl.setText("Free booking confirmed! Booking #" + booking.getId());
                    if (MainController.getInstance() != null) {
                        MainController.getInstance().showToast("Session booked with " + mentor.getName());
                    }
                    refreshSlots.run();
                    if (onBooked != null) onBooked.run();
                } else {
                    showSimulatedCheckoutDialog(booking, mentor, () -> {
                        refreshSlots.run();
                        if (onBooked != null) onBooked.run();
                    });
                }
            } catch (Exception ex) {
                statusLbl.setStyle("-fx-text-fill: -jd-danger; -fx-font-size: 12px;");
                statusLbl.setText(ex.getMessage());
            }
        });

        box.getChildren().addAll(filterBar, slotsGrid, summaryBox);
        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        return sp;
    }

    public static void showSimulatedCheckoutDialog(MentorBooking booking, Mentor mentor, Runnable onPaid) {
        Stage checkout = new Stage();
        checkout.initModality(Modality.APPLICATION_MODAL);
        checkout.setTitle("Jodaan Demo Checkout");
        checkout.setWidth(460);
        checkout.setHeight(430);

        VBox root = new VBox(12);
        root.setPadding(new Insets(22));

        Label banner = new Label(SimulatedPaymentService.DEMO_BANNER);
        banner.setWrapText(true);
        banner.setStyle("-fx-background-color: -jd-butter; -fx-text-fill: -jd-cocoa; -fx-font-weight: bold; -fx-padding: 8 12; -fx-background-radius: 10;");

        Label info = new Label("Mentor: " + mentor.getName() + "\nSlot: " + booking.getSlotDate() + " " + booking.getStartTime()
                + " IST\nAmount: ₹" + booking.getPriceInr() + " INR\n(Slot held for 10 minutes)");
        info.setWrapText(true);
        info.getStyleClass().add("body-text");

        ComboBox<String> methodBox = new ComboBox<>();
        List<MaskedPaymentMethod> saved = AppContext.mentorBooking().getMaskedPaymentMethods(booking.getStudentId());
        for (MaskedPaymentMethod m : saved) {
            methodBox.getItems().add(m.getMethodType() + ": " + m.getMaskedLabel());
        }
        if (methodBox.getItems().isEmpty()) {
            methodBox.getItems().add("UPI: demo***@okaxis");
        }
        methodBox.getSelectionModel().selectFirst();
        methodBox.setMaxWidth(Double.MAX_VALUE);

        Label resultLbl = new Label();
        resultLbl.setWrapText(true);

        HBox btns = new HBox(10);
        Button successBtn = new Button("Simulate Payment Success");
        successBtn.getStyleClass().add("primary-button");
        Button failBtn = new Button("Simulate Failure");
        failBtn.getStyleClass().add("danger-button");
        btns.getChildren().addAll(successBtn, failBtn);

        successBtn.setOnAction(e -> {
            PaymentRecord p = AppContext.payment().processSessionPayment(
                    booking.getId(), booking.getStudentId(), booking.getMentorId(),
                    booking.getPriceInr(), methodBox.getValue(), true);
            resultLbl.setStyle("-fx-text-fill: -jd-good; -fx-font-weight: bold;");
            resultLbl.setText("Payment SUCCESS! Txn ID: " + p.getTransactionId() + "\nBooking Confirmed.");
            successBtn.setDisable(true);
            failBtn.setDisable(true);
            if (onPaid != null) onPaid.run();
        });

        failBtn.setOnAction(e -> {
            PaymentRecord p = AppContext.payment().processSessionPayment(
                    booking.getId(), booking.getStudentId(), booking.getMentorId(),
                    booking.getPriceInr(), methodBox.getValue(), false);
            resultLbl.setStyle("-fx-text-fill: -jd-danger; -fx-font-weight: bold;");
            resultLbl.setText("Payment FAILED (" + p.getTransactionId() + "). Held slot released immediately.");
            successBtn.setDisable(true);
            failBtn.setDisable(true);
            if (onPaid != null) onPaid.run();
        });

        root.getChildren().addAll(banner, info, new Label("Select Masked Payment Method (No PIN/CVV collected)"), methodBox, btns, resultLbl);
        Scene sc = new Scene(root);
        sc.getStylesheets().add(MentorProfileModal.class.getResource("/com/rahul/jodaan/css/jodaan.css").toExternalForm());
        checkout.setScene(sc);
        checkout.showAndWait();
    }

    private static ScrollPane buildReviewsTab(Mentor mentor, Runnable onReviewed) {
        VBox box = new VBox(12);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: -jd-paper;");

        HBox topRow = new HBox(16);
        topRow.getStyleClass().add("soft-box");
        VBox avgCol = new VBox(4);
        avgCol.setAlignment(Pos.CENTER);
        avgCol.setMinWidth(130);
        Label avgLbl = new Label(String.format("%.1f ★", mentor.getRating()));
        avgLbl.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: -jd-warn;");
        Label cntLbl = new Label(mentor.getTotalReviews() + " verified reviews");
        cntLbl.getStyleClass().add("muted-text");
        avgCol.getChildren().addAll(avgLbl, cntLbl);

        VBox distCol = new VBox(4);
        HBox.setHgrow(distCol, Priority.ALWAYS);
        List<MentorReview> reviews = AppContext.mentorBooking().getReviewsForMentor(mentor.getId(), false);
        for (int star = 5; star >= 1; star--) {
            final int s = star;
            long count = reviews.stream().filter(r -> r.getRating() == s).count();
            double pct = reviews.isEmpty() ? 0 : (double) count / reviews.size();
            HBox barRow = new HBox(8);
            barRow.setAlignment(Pos.CENTER_LEFT);
            Label sl = new Label(star + "★");
            sl.setMinWidth(26);
            sl.setStyle("-fx-text-fill: -jd-ink; -fx-font-size: 11.5px;");
            ProgressBar pb = new ProgressBar(pct);
            pb.setMaxWidth(Double.MAX_VALUE);
            pb.setPrefHeight(8);
            pb.setStyle("-fx-accent: -jd-warn;");
            HBox.setHgrow(pb, Priority.ALWAYS);
            Label cl = new Label(String.valueOf(count));
            cl.setMinWidth(20);
            cl.getStyleClass().add("muted-text");
            barRow.getChildren().addAll(sl, pb, cl);
            distCol.getChildren().add(barRow);
        }
        topRow.getChildren().addAll(avgCol, distCol);

        ComboBox<String> sortBox = new ComboBox<>();
        sortBox.getItems().addAll("Most recent", "Highest rated", "Lowest rated");
        sortBox.getSelectionModel().selectFirst();

        VBox listBox = new VBox(10);
        Runnable renderReviews = () -> {
            listBox.getChildren().clear();
            List<MentorReview> currentList = AppContext.mentorBooking().getReviewsForMentor(mentor.getId(), false);
            if ("Highest rated".equals(sortBox.getValue())) {
                currentList.sort((a, b) -> Integer.compare(b.getRating(), a.getRating()));
            } else if ("Lowest rated".equals(sortBox.getValue())) {
                currentList.sort(Comparator.comparingInt(MentorReview::getRating));
            }
            for (MentorReview r : currentList) {
                VBox card = new VBox(6);
                card.getStyleClass().add("card");
                HBox rHead = new HBox(8);
                rHead.setAlignment(Pos.CENTER_LEFT);
                Label who = new Label(r.getStudentDisplayName() + " • " + "★".repeat(r.getRating()));
                who.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa; -fx-font-size: 13px;");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                if (r.isDemo()) {
                    Label demo = new Label("DEMO");
                    demo.getStyleClass().add("badge-warning");
                    rHead.getChildren().add(demo);
                }
                Label dt = new Label(r.getCreatedAt().substring(0, Math.min(10, r.getCreatedAt().length())));
                dt.getStyleClass().add("muted-text");
                rHead.getChildren().addAll(who, sp, dt);

                Label txt = new Label(r.getReviewText());
                txt.setWrapText(true);
                txt.getStyleClass().add("body-text");

                HBox rFoot = new HBox(8);
                if (r.getTags() != null && !r.getTags().isBlank()) {
                    Label tags = new Label(r.getTags());
                    tags.getStyleClass().add("badge-neutral");
                    rFoot.getChildren().add(tags);
                }
                Button repBtn = new Button("Report");
                repBtn.getStyleClass().add("compact-secondary-button");
                repBtn.setMinWidth(Region.USE_PREF_SIZE);
                repBtn.setOnAction(ev -> {
                    try {
                        AppContext.mentorBooking().reportReview(AppContext.auth().getCurrentUser(), r.getId(), "Reported by user");
                        repBtn.setText("Reported");
                        repBtn.setDisable(true);
                    } catch (Exception ex) {
                        if (MainController.getInstance() != null) MainController.getInstance().showToast(ex.getMessage());
                    }
                });
                rFoot.getChildren().add(repBtn);

                card.getChildren().addAll(rHead, txt, rFoot);
                if (r.getMentorReply() != null && !r.getMentorReply().isBlank()) {
                    Label reply = new Label("Mentor reply: " + r.getMentorReply());
                    reply.setWrapText(true);
                    reply.setStyle("-fx-text-fill: -jd-good; -fx-font-size: 12px; -fx-padding: 4 0 0 8;");
                    card.getChildren().add(reply);
                }
                listBox.getChildren().add(card);
            }
            if (listBox.getChildren().isEmpty()) {
                Label none = new Label("No verified reviews yet.");
                none.getStyleClass().add("muted-text");
                listBox.getChildren().add(none);
            }
        };
        sortBox.setOnAction(e -> renderReviews.run());
        renderReviews.run();

        box.getChildren().addAll(topRow, sortBox, listBox);

        // Write review form if current student has a COMPLETED booking with this mentor
        User current = AppContext.auth().getCurrentUser();
        if (current != null && !current.isGuest()) {
            List<MentorBooking> completed = AppContext.mentorBooking().getBookingsForStudent(current.getId()).stream()
                    .filter(b -> b.getMentorId() == mentor.getId() && "COMPLETED".equalsIgnoreCase(b.getBookingStatus()))
                    .collect(Collectors.toList());
            if (!completed.isEmpty()) {
                VBox writeBox = new VBox(8);
                writeBox.getStyleClass().add("soft-box");
                Label wTitle = new Label("Write a Verified Review (Completed Session)");
                wTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: -jd-cocoa; -fx-font-size: 13px;");
                ComboBox<Integer> starBox = new ComboBox<>();
                starBox.getItems().addAll(5, 4, 3, 2, 1);
                starBox.getSelectionModel().selectFirst();
                TextField tagField = new TextField("Helpful guidance, Clear explanation");
                TextArea revArea = new TextArea();
                revArea.setPromptText("Share your honest session experience (10-500 chars)...");
                revArea.setPrefRowCount(2);
                CheckBox anonCheck = new CheckBox("Display anonymously (show branch & year only)");
                Label revStatus = new Label();
                Button postBtn = new Button("Submit Review");
                postBtn.getStyleClass().add("primary-button");
                postBtn.setOnAction(e -> {
                    try {
                        AppContext.mentorBooking().submitReview(current, completed.get(0).getId(),
                                starBox.getValue(), tagField.getText(), revArea.getText(), anonCheck.isSelected());
                        revStatus.setStyle("-fx-text-fill: -jd-good;");
                        revStatus.setText("Review published!");
                        renderReviews.run();
                        if (onReviewed != null) onReviewed.run();
                    } catch (Exception ex) {
                        revStatus.setStyle("-fx-text-fill: -jd-danger;");
                        revStatus.setText(ex.getMessage());
                    }
                });
                writeBox.getChildren().addAll(wTitle, new HBox(8, new Label("Rating:"), starBox, anonCheck),
                        tagField, revArea, revStatus, postBtn);
                box.getChildren().add(writeBox);
            }
        }

        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        return sp;
    }
}
