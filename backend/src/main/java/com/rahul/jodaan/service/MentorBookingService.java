package com.rahul.jodaan.service;

import com.rahul.jodaan.model.MaskedPaymentMethod;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorAvailabilitySlot;
import com.rahul.jodaan.model.MentorBooking;
import com.rahul.jodaan.model.MentorReview;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.MentorBookingRepository;
import com.rahul.jodaan.repository.TrustGateRepository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Service layer for Mentor Profiles, Availability Slots, Transactional Bookings,
 * Cancellations/Refunds, Masked Payment Methods, and Mentor Reviews.
 */
public class MentorBookingService {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final MentorBookingRepository repo = new MentorBookingRepository();
    private final TrustGateRepository trustRepo = new TrustGateRepository();
    private final TrustGateService trustGate;

    public MentorBookingService(TrustGateService trustGate) {
        this.trustGate = trustGate;
    }

    // =========================================================
    // MENTORS & AVAILABILITY SLOTS
    // =========================================================

    public List<Mentor> getAllApprovedMentors() {
        return repo.findAllRichMentors();
    }

    public Mentor getMentorById(int mentorId) {
        return repo.findMentorById(mentorId);
    }

    public Mentor getMentorForUser(int userId) {
        return repo.findMentorByUserId(userId);
    }

    public List<MentorAvailabilitySlot> getSlotsForMentor(int mentorId) {
        return repo.findSlotsForMentor(mentorId);
    }

    private void requireMentorAccess(User actor, int mentorId) {
        trustGate.requireVerifiedMentor(actor);
        if ("ADMIN".equalsIgnoreCase(actor.getRole())) return;
        Mentor owner = repo.findMentorById(mentorId);
        if (owner == null || owner.getUserId() != actor.getId()) {
            throw new SecurityException("You can only manage your own mentorship sessions.");
        }
    }

    private MentorAvailabilitySlot requireEditableSlot(User actor, int slotId) {
        MentorAvailabilitySlot slot = repo.findSlotById(slotId);
        if (slot == null) throw new IllegalArgumentException("Slot not found.");
        requireMentorAccess(actor, slot.getMentorId());
        if (!"AVAILABLE".equals(slot.getStatus())) {
            throw new IllegalStateException("Only available slots can be changed. Booked and held slots are protected.");
        }
        LocalDateTime start = LocalDateTime.of(LocalDate.parse(slot.getSlotDate()), LocalTime.parse(slot.getStartTime()));
        if (!start.isAfter(LocalDateTime.now(IST))) {
            throw new IllegalStateException("Only future slots can be changed.");
        }
        return slot;
    }

    public int addAvailabilitySlot(User mentorUser, int mentorId, String dateStr, String startTimeStr,
                                   String endTimeStr, int durationMinutes, String mode, String locationOrLink,
                                   String topic, int maxStudents, int priceInr, boolean recurringWeekly) {
        requireMentorAccess(mentorUser, mentorId);
        LocalDate date = LocalDate.parse(dateStr.trim());
        LocalTime start = LocalTime.parse(startTimeStr.trim());
        LocalTime end = LocalTime.parse(endTimeStr.trim());

        LocalDateTime startDt = LocalDateTime.of(date, start);
        if (startDt.isBefore(LocalDateTime.now(IST))) {
            throw new IllegalArgumentException("Cannot create availability slot in the past.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("End time must be after start time.");
        }
        if (repo.hasOverlappingSlot(mentorId, date.toString(), start.toString(), end.toString())) {
            throw new IllegalStateException("Slot overlaps with an existing availability slot.");
        }

        MentorAvailabilitySlot slot = new MentorAvailabilitySlot();
        slot.setMentorId(mentorId);
        slot.setSlotDate(date.toString());
        slot.setStartTime(start.toString());
        slot.setEndTime(end.toString());
        slot.setDurationMinutes(durationMinutes);
        slot.setMode(mode);
        slot.setLocationOrLink(locationOrLink);
        slot.setTopic(topic);
        slot.setMaxStudents(Math.max(1, maxStudents));
        slot.setPriceInr(Math.max(0, priceInr));
        slot.setRecurringWeekly(recurringWeekly);
        slot.setBlocked(false);

        int id = repo.insertSlot(slot);
        if (recurringWeekly) {
            LocalDate nextWeek = date.plusWeeks(1);
            if (!repo.hasOverlappingSlot(mentorId, nextWeek.toString(), start.toString(), end.toString())) {
                slot.setSlotDate(nextWeek.toString());
                repo.insertSlot(slot);
            }
        }
        trustRepo.addAuditLog(mentorUser.getId(), "SLOT_ADDED", "SLOT", String.valueOf(id),
                date + " " + start + "-" + end + " IST");
        return id;
    }

    public void deleteFutureUnbookedSlot(User mentorUser, int slotId) {
        MentorAvailabilitySlot slot = requireEditableSlot(mentorUser, slotId);
        if (repo.findBookingsForMentor(slot.getMentorId()).stream().anyMatch(b -> b.getSlotId() == slotId)) {
            throw new IllegalStateException("This slot has booking history. Block it to prevent new bookings.");
        }
        repo.deleteSlot(slotId);
    }

    public void toggleSlotBlocked(User mentorUser, int slotId, boolean blocked) {
        requireEditableSlot(mentorUser, slotId);
        repo.toggleSlotBlocked(slotId, blocked);
    }

    // =========================================================
    // BOOKINGS, CANCELLATIONS & COMPLETION
    // =========================================================

    public MentorBooking bookSlot(User student, int slotId, String goal) {
        trustGate.requireVerifiedStudent(student);
        if (goal == null || goal.isBlank()) {
            throw new IllegalArgumentException("Please enter your goal or question for this mentorship session.");
        }
        MentorAvailabilitySlot slot = repo.findSlotById(slotId);
        if (slot == null) throw new IllegalArgumentException("Slot not found.");
        LocalDateTime slotStart = LocalDateTime.of(LocalDate.parse(slot.getSlotDate()), LocalTime.parse(slot.getStartTime()));
        if (slotStart.isBefore(LocalDateTime.now(IST))) {
            throw new IllegalArgumentException("Cannot book a past slot.");
        }

        boolean isPaid = slot.getPriceInr() > 0;
        MentorBooking booking = repo.createBookingTransaction(slotId, student.getId(), goal.trim(), isPaid);

        if (!isPaid) {
            trustRepo.addNotification(student.getId(), "Booking Confirmed",
                    "Your free mentorship session with " + booking.getMentorName() + " on " + booking.getSlotDate() + " is confirmed.");
            trustRepo.addAuditLog(student.getId(), "BOOKING_CONFIRMED_FREE", "BOOKING",
                    String.valueOf(booking.getId()), "Slot " + slotId);
        } else {
            trustRepo.addAuditLog(student.getId(), "BOOKING_HELD_FOR_PAYMENT", "BOOKING",
                    String.valueOf(booking.getId()), "10-min hold for ₹" + slot.getPriceInr());
        }
        return booking;
    }

    public void cancelBookingByStudent(User student, int bookingId, String reason) {
        trustGate.requireVerifiedStudent(student);
        MentorBooking b = repo.findBookingById(bookingId);
        if (b == null || b.getStudentId() != student.getId()) {
            throw new SecurityException("Booking not found for current student.");
        }
        if (!"CONFIRMED".equals(b.getBookingStatus()) && !"PENDING_PAYMENT".equals(b.getBookingStatus())) {
            throw new IllegalStateException("Only upcoming or pending bookings can be cancelled.");
        }
        String r = (reason == null || reason.isBlank()) ? "Cancelled by student before session start" : reason.trim();
        boolean needsRefund = b.getPriceInr() > 0 && "CONFIRMED".equals(b.getBookingStatus());
        repo.updateBookingAndSlotStatus(bookingId, "CANCELLED_BY_STUDENT", "AVAILABLE", r);
        if (needsRefund) {
            repo.markBookingPaymentRefundPending(bookingId);
        }
        trustRepo.addNotification(student.getId(), "Booking Cancelled",
                "Session on " + b.getSlotDate() + " cancelled." + (needsRefund ? " Refund pending." : ""));
        trustRepo.addAuditLog(student.getId(), "BOOKING_CANCELLED_STUDENT", "BOOKING", String.valueOf(bookingId), r);
    }

    private MentorBooking requireConfirmedBooking(User actor, int bookingId) {
        MentorBooking booking = repo.findBookingById(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        requireMentorAccess(actor, booking.getMentorId());
        if (!"CONFIRMED".equals(booking.getBookingStatus())) {
            throw new IllegalStateException("Only confirmed bookings can be cancelled or completed by a mentor.");
        }
        return booking;
    }

    public void cancelBookingByMentor(User mentorUser, int bookingId, String reason) {
        MentorBooking b = requireConfirmedBooking(mentorUser, bookingId);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason is required for mentor cancellations.");
        }
        repo.updateBookingAndSlotStatus(bookingId, "CANCELLED_BY_MENTOR", "AVAILABLE", reason.trim());
        if (b.getPriceInr() > 0) {
            repo.markBookingPaymentRefundPending(bookingId);
        }
        trustRepo.addNotification(b.getStudentId(), "Session Cancelled by Mentor",
                b.getMentorName() + " cancelled session on " + b.getSlotDate() + ": " + reason.trim());
        trustRepo.addAuditLog(mentorUser.getId(), "BOOKING_CANCELLED_MENTOR", "BOOKING", String.valueOf(bookingId), reason.trim());
    }

    public void markSessionCompleted(User mentorUser, int bookingId) {
        MentorBooking b = requireConfirmedBooking(mentorUser, bookingId);
        repo.updateBookingAndSlotStatus(bookingId, "COMPLETED", "BOOKED", null);
        trustRepo.addNotification(b.getStudentId(), "Session Completed",
                "Your session with " + b.getMentorName() + " is marked completed. You can now write a verified review!");
        trustRepo.addAuditLog(mentorUser.getId(), "BOOKING_COMPLETED", "BOOKING", String.valueOf(bookingId), "Session completed");
    }

    public List<MentorBooking> getBookingsForStudent(int studentId) { return repo.findBookingsForStudent(studentId); }
    public List<MentorBooking> getBookingsForMentor(int mentorId) { return repo.findBookingsForMentor(mentorId); }

    // =========================================================
    // MASKED PAYMENT METHODS & HISTORY
    // =========================================================

    public List<MaskedPaymentMethod> getMaskedPaymentMethods(int userId) {
        return repo.findMaskedPaymentMethods(userId);
    }

    public void addMaskedUpiMethod(User user, String upiId) {
        trustGate.requireVerifiedStudent(user);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("Enter a valid UPI ID (e.g. name@okaxis).");
        }
        repo.addMaskedPaymentMethod(user.getId(), "UPI", SimulatedPaymentService.maskUpi(upiId), "UPI (Masked)");
    }

    public void addMaskedCardMethod(User user, String last4Digits, String brand) {
        trustGate.requireVerifiedStudent(user);
        repo.addMaskedPaymentMethod(user.getId(), "CARD", SimulatedPaymentService.maskCardLast4(last4Digits, brand), "Card Last 4 Only");
    }

    public void addMaskedNetBanking(User user, String bankName) {
        trustGate.requireVerifiedStudent(user);
        if (bankName == null || bankName.isBlank()) throw new IllegalArgumentException("Enter bank name.");
        repo.addMaskedPaymentMethod(user.getId(), "NETBANKING", bankName.trim() + " (NetBanking Demo)", "NetBanking Placeholder");
    }

    public void deleteMaskedPaymentMethod(int methodId, int userId) {
        repo.deleteMaskedPaymentMethod(methodId, userId);
    }

    public List<PaymentRecord> getPaymentsForStudent(int studentId) { return repo.findPaymentsForStudent(studentId); }
    public List<PaymentRecord> getPaymentsForMentor(int mentorId) { return repo.findPaymentsForMentor(mentorId); }
    public List<PaymentRecord> getAllPayments() { return repo.findAllPayments(); }

    // =========================================================
    // REVIEWS & MODERATION
    // =========================================================

    public List<MentorReview> getReviewsForMentor(int mentorId, boolean includeHidden) {
        return repo.findReviewsForMentor(mentorId, includeHidden);
    }

    public List<MentorReview> getAllReviewsForModeration() {
        return repo.findAllReviewsForModeration();
    }

    public void submitReview(User student, int bookingId, int rating, String tags, String reviewText, boolean anonymous) {
        trustGate.requireVerifiedStudent(student);
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("Rating must be between 1 and 5.");
        if (reviewText == null || reviewText.trim().length() < 10) {
            throw new IllegalArgumentException("Please write at least 10 characters in your review.");
        }
        if (reviewText.length() > 500) {
            throw new IllegalArgumentException("Review must be under 500 characters.");
        }

        MentorBooking booking = repo.findBookingById(bookingId);
        if (booking == null || booking.getStudentId() != student.getId()) {
            throw new SecurityException("You can only review your own completed bookings.");
        }
        if (!"COMPLETED".equalsIgnoreCase(booking.getBookingStatus())) {
            throw new IllegalStateException("Reviews are unlocked only after a COMPLETED session.");
        }
        if (repo.findReviewByBookingId(bookingId) != null) {
            throw new IllegalStateException("Only one review is allowed per completed booking.");
        }

        MentorReview r = new MentorReview();
        r.setBookingId(bookingId);
        r.setMentorId(booking.getMentorId());
        r.setStudentId(student.getId());
        r.setRating(rating);
        r.setTags(tags == null ? "" : tags);
        r.setReviewText(reviewText.trim());
        r.setAnonymous(anonymous);
        r.setDemo(false);
        repo.insertReview(r);
        trustRepo.addAuditLog(student.getId(), "REVIEW_ADDED", "BOOKING", String.valueOf(bookingId), "Rating=" + rating);
    }

    public void editReview(User student, int reviewId, int bookingId, int rating, String tags, String reviewText) {
        trustGate.requireVerifiedStudent(student);
        MentorReview existing = repo.findReviewByBookingId(bookingId);
        if (existing == null || existing.getId() != reviewId || existing.getStudentId() != student.getId()) {
            throw new SecurityException("Review not found for student.");
        }
        LocalDateTime created = LocalDateTime.parse(existing.getCreatedAt());
        if (Duration.between(created, LocalDateTime.now()).toDays() > 7) {
            throw new IllegalStateException("Reviews can only be edited within 7 days.");
        }
        repo.updateReviewText(reviewId, existing.getMentorId(), rating, tags, reviewText.trim());
        trustRepo.addAuditLog(student.getId(), "REVIEW_EDITED", "REVIEW", String.valueOf(reviewId), "Rating=" + rating);
    }

    public void replyToReview(User mentorUser, int reviewId, String reply) {
        trustGate.requireVerifiedMentor(mentorUser);
        if (!"ADMIN".equalsIgnoreCase(mentorUser.getRole())) {
            Mentor mentor = repo.findMentorByUserId(mentorUser.getId());
            if (mentor == null || repo.findReviewsForMentor(mentor.getId(), false).stream()
                    .noneMatch(review -> review.getId() == reviewId)) {
                throw new SecurityException("You can only reply to reviews on your own profile.");
            }
        }
        if (reply == null || reply.isBlank()) throw new IllegalArgumentException("Reply cannot be empty.");
        repo.setMentorReply(reviewId, reply.trim());
    }

    public void reportReview(User reporter, int reviewId, String reason) {
        if (reporter == null || reporter.isGuest()) throw new SecurityException("Sign in to report a review.");
        repo.reportReview(reviewId, reporter.getId(), (reason == null || reason.isBlank()) ? "Inappropriate content" : reason.trim());
        trustRepo.addAuditLog(reporter.getId(), "REVIEW_REPORTED", "REVIEW", String.valueOf(reviewId), reason);
    }

    public void moderateReviewHidden(User admin, int reviewId, int mentorId, boolean hidden) {
        trustGate.requireAdmin(admin);
        repo.setReviewHidden(reviewId, mentorId, hidden);
        trustRepo.addAuditLog(admin.getId(), hidden ? "REVIEW_HIDDEN" : "REVIEW_RESTORED",
                "REVIEW", String.valueOf(reviewId), "Hidden=" + hidden);
    }
}
