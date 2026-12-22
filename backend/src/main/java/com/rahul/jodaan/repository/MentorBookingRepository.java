package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.MaskedPaymentMethod;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorAvailabilitySlot;
import com.rahul.jodaan.model.MentorBooking;
import com.rahul.jodaan.model.MentorReview;
import com.rahul.jodaan.model.PaymentRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for rich mentor profiles, availability slots, transactional bookings,
 * masked payment methods, payments, and mentor reviews.
 */
public class MentorBookingRepository {

    public List<Mentor> findAllRichMentors() {
        List<Mentor> list = new ArrayList<>();
        String sql = "SELECT m.*, u.name, u.email, u.verification_status, c.name AS college_name, " +
                "sp.branch, COALESCE(NULLIF(TRIM(mp.languages), ''), sp.language) AS language, " +
                "mp.mentor_type, mp.verified_status, mp.department, mp.designation, mp.company_or_college, " +
                "mp.headline, mp.bio, mp.topics, mp.achievements, mp.session_durations, mp.price_inr, mp.allow_paid, " +
                "mp.status_badge, mp.linkedin_url, mp.scholar_url, mp.portfolio_url, mp.education, " +
                "mp.prep_instructions, mp.branches_mentored, mp.levels_mentored, mp.photo_path, mp.cover_theme, mp.is_dual_role, " +
                "COALESCE(mp.avg_rating, m.rating) AS calc_rating, COALESCE(mp.total_reviews, 0) AS total_reviews, " +
                "COALESCE(mp.completed_sessions, 0) AS completed_sessions " +
                "FROM mentors m " +
                "JOIN users u ON m.user_id = u.id " +
                "JOIN colleges c ON u.college_id = c.id " +
                "LEFT JOIN student_profiles sp ON u.id = sp.user_id " +
                "LEFT JOIN mentor_profiles mp ON u.id = mp.user_id " +
                "WHERE COALESCE(mp.verified_status, 'APPROVED') = 'APPROVED' AND u.is_active = 1 " +
                "AND u.verification_status NOT IN ('SUSPENDED', 'REJECTED', 'PENDING_APPROVAL', 'DEACTIVATED') " +
                "ORDER BY calc_rating DESC, m.id";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Mentor m = new Mentor();
                m.setId(rs.getInt("id"));
                m.setUserId(rs.getInt("user_id"));
                m.setName(rs.getString("name"));
                m.setEmail(rs.getString("email"));
                m.setCollegeName(rs.getString("college_name"));
                m.setBranch(rs.getString("branch") != null ? rs.getString("branch") : "CSE");
                m.setLanguage(rs.getString("language") != null ? rs.getString("language") : "Hinglish");
                m.setExpertise(rs.getString("expertise"));
                m.setExperienceYears(rs.getInt("experience_years"));
                m.setAvailableSlots(rs.getInt("available_slots"));
                m.setRating(rs.getDouble("calc_rating"));
                if (rs.getString("mentor_type") != null) m.setMentorType(rs.getString("mentor_type"));
                if (rs.getString("verified_status") != null) m.setVerifiedStatus(rs.getString("verified_status"));
                m.setDepartment(rs.getString("department"));
                m.setDesignation(rs.getString("designation"));
                m.setCompanyOrCollege(rs.getString("company_or_college") != null ? rs.getString("company_or_college") : rs.getString("college_name"));
                m.setHeadline(rs.getString("headline") != null ? rs.getString("headline") : rs.getString("expertise"));
                m.setBio(rs.getString("bio"));
                m.setTopics(rs.getString("topics"));
                m.setAchievements(rs.getString("achievements"));
                if (rs.getString("session_durations") != null) m.setSessionDurations(rs.getString("session_durations"));
                m.setPriceInr(rs.getInt("price_inr"));
                m.setAllowPaid(rs.getInt("allow_paid") == 1);
                m.setTotalReviews(rs.getInt("total_reviews"));
                m.setCompletedSessions(rs.getInt("completed_sessions"));
                m.setStatusBadge(rs.getString("status_badge"));
                m.setLinkedinUrl(rs.getString("linkedin_url"));
                m.setScholarUrl(rs.getString("scholar_url"));
                m.setPortfolioUrl(rs.getString("portfolio_url"));
                m.setEducation(rs.getString("education"));
                m.setPrepInstructions(rs.getString("prep_instructions"));
                m.setBranchesMentored(rs.getString("branches_mentored"));
                m.setLevelsMentored(rs.getString("levels_mentored"));
                m.setPhotoPath(rs.getString("photo_path"));
                m.setCoverTheme(rs.getString("cover_theme"));
                m.setDualRole(rs.getInt("is_dual_role") == 1);
                m.setSkills(loadUserSkills(conn, m.getUserId()));
                list.add(m);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed loading rich mentors", e);
        }
        return list;
    }

    public Mentor findMentorByUserId(int userId) {
        return findAllRichMentors().stream().filter(m -> m.getUserId() == userId).findFirst().orElse(null);
    }

    public Mentor findMentorById(int mentorId) {
        return findAllRichMentors().stream().filter(m -> m.getId() == mentorId).findFirst().orElse(null);
    }

    private List<String> loadUserSkills(Connection conn, int userId) throws SQLException {
        List<String> skills = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT s.name FROM user_skills us JOIN skills s ON us.skill_id = s.id WHERE us.user_id = ? AND us.skill_type = 'HAVE'")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) skills.add(rs.getString(1));
            }
        }
        return skills;
    }

    // =========================================================
    // AVAILABILITY SLOTS
    // =========================================================

    public List<MentorAvailabilitySlot> findSlotsForMentor(int mentorId) {
        releaseExpiredHolds();
        List<MentorAvailabilitySlot> list = new ArrayList<>();
        String sql = "SELECT * FROM mentor_availability_slots WHERE mentor_id = ? ORDER BY slot_date ASC, start_time ASC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, mentorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapSlot(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public MentorAvailabilitySlot findSlotById(int slotId) {
        String sql = "SELECT * FROM mentor_availability_slots WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, slotId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSlot(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public boolean hasOverlappingSlot(int mentorId, String date, String startTime, String endTime) {
        String sql = "SELECT COUNT(*) FROM mentor_availability_slots " +
                "WHERE mentor_id = ? AND slot_date = ? AND start_time < ? AND end_time > ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, mentorId);
            ps.setString(2, date);
            ps.setString(3, endTime);
            ps.setString(4, startTime);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public int insertSlot(MentorAvailabilitySlot slot) {
        String now = LocalDateTime.now().withNano(0).toString();
        String sql = "INSERT INTO mentor_availability_slots(mentor_id, slot_date, start_time, end_time, duration_minutes, mode, location_or_link, topic, max_students, price_inr, is_recurring_weekly, is_blocked, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'AVAILABLE', ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, slot.getMentorId());
            ps.setString(2, slot.getSlotDate());
            ps.setString(3, slot.getStartTime());
            ps.setString(4, slot.getEndTime());
            ps.setInt(5, slot.getDurationMinutes());
            ps.setString(6, slot.getMode());
            ps.setString(7, slot.getLocationOrLink());
            ps.setString(8, slot.getTopic());
            ps.setInt(9, slot.getMaxStudents());
            ps.setInt(10, slot.getPriceInr());
            ps.setInt(11, slot.isRecurringWeekly() ? 1 : 0);
            ps.setInt(12, slot.isBlocked() ? 1 : 0);
            ps.setString(13, now);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed creating slot", e);
        }
    }

    public void deleteSlot(int slotId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM mentor_availability_slots WHERE id = ?")) {
            ps.setInt(1, slotId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void toggleSlotBlocked(int slotId, boolean blocked) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE mentor_availability_slots SET is_blocked = ? WHERE id = ?")) {
            ps.setInt(1, blocked ? 1 : 0);
            ps.setInt(2, slotId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void releaseExpiredHolds() {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE mentor_bookings SET booking_status = 'EXPIRED', updated_at = ? " +
                    "WHERE booking_status = 'PENDING_PAYMENT' AND slot_id IN " +
                    "(SELECT id FROM mentor_availability_slots WHERE status = 'HELD' AND held_until IS NOT NULL AND held_until < ?)")) {
                ps.setString(1, now);
                ps.setString(2, now);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE mentor_availability_slots SET status = 'AVAILABLE', held_until = NULL " +
                    "WHERE status = 'HELD' AND held_until IS NOT NULL AND held_until < ?")) {
                ps.setString(1, now);
                ps.executeUpdate();
            }
        } catch (SQLException ignored) {
        }
    }

    // =========================================================
    // TRANSACTIONAL BOOKINGS
    // =========================================================

    public MentorBooking createBookingTransaction(int slotId, int studentId, String goal, boolean isPaid) {
        releaseExpiredHolds();
        String now = LocalDateTime.now().withNano(0).toString();
        String heldUntil = isPaid ? LocalDateTime.now().plusMinutes(10).withNano(0).toString() : null;
        String targetSlotStatus = isPaid ? "HELD" : "BOOKED";
        String bookingStatus = isPaid ? "PENDING_PAYMENT" : "CONFIRMED";

        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int mentorId;
                int priceInr;
                try (PreparedStatement chk = conn.prepareStatement(
                        "SELECT mentor_id, price_inr, status, is_blocked FROM mentor_availability_slots WHERE id = ?")) {
                    chk.setInt(1, slotId);
                    try (ResultSet rs = chk.executeQuery()) {
                        if (!rs.next()) throw new IllegalArgumentException("Slot not found.");
                        if (!"AVAILABLE".equalsIgnoreCase(rs.getString("status")) || rs.getInt("is_blocked") == 1) {
                            throw new IllegalStateException("Slot is no longer available (double booking prevented).");
                        }
                        mentorId = rs.getInt("mentor_id");
                        priceInr = rs.getInt("price_inr");
                    }
                }

                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE mentor_availability_slots SET status = ?, held_until = ? WHERE id = ? AND status = 'AVAILABLE'")) {
                    upd.setString(1, targetSlotStatus);
                    upd.setString(2, heldUntil);
                    upd.setInt(3, slotId);
                    int updated = upd.executeUpdate();
                    if (updated == 0) {
                        throw new IllegalStateException("Slot was just booked by another student.");
                    }
                }

                int bookingId;
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO mentor_bookings(slot_id, mentor_id, student_id, student_goal, booking_status, price_inr, created_at, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ins.setInt(1, slotId);
                    ins.setInt(2, mentorId);
                    ins.setInt(3, studentId);
                    ins.setString(4, goal);
                    ins.setString(5, bookingStatus);
                    ins.setInt(6, priceInr);
                    ins.setString(7, now);
                    ins.setString(8, now);
                    ins.executeUpdate();
                    try (ResultSet rs = ins.getGeneratedKeys()) {
                        rs.next();
                        bookingId = rs.getInt(1);
                    }
                }
                conn.commit();
                return findBookingById(bookingId);
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Booking transaction failed", e);
        }
    }

    public void updateBookingAndSlotStatus(int bookingId, String bookingStatus, String slotStatus, String reason) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int slotId = -1;
                int mentorUserId = -1;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT b.slot_id, m.user_id FROM mentor_bookings b JOIN mentors m ON b.mentor_id = m.id WHERE b.id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            slotId = rs.getInt("slot_id");
                            mentorUserId = rs.getInt("user_id");
                        }
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE mentor_bookings SET booking_status = ?, cancellation_reason = COALESCE(?, cancellation_reason), updated_at = ? WHERE id = ?")) {
                    ps.setString(1, bookingStatus);
                    ps.setString(2, reason);
                    ps.setString(3, now);
                    ps.setInt(4, bookingId);
                    ps.executeUpdate();
                }
                if (slotId > 0 && slotStatus != null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE mentor_availability_slots SET status = ?, held_until = NULL WHERE id = ?")) {
                        ps.setString(1, slotStatus);
                        ps.setInt(2, slotId);
                        ps.executeUpdate();
                    }
                }
                if ("COMPLETED".equals(bookingStatus) && mentorUserId > 0) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE mentor_profiles SET completed_sessions = completed_sessions + 1 WHERE user_id = ?")) {
                        ps.setInt(1, mentorUserId);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public MentorBooking findBookingById(int bookingId) {
        String sql = bookingSelectBase() + " WHERE b.id = ? LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapBooking(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<MentorBooking> findBookingsForStudent(int studentId) {
        releaseExpiredHolds();
        List<MentorBooking> list = new ArrayList<>();
        String sql = bookingSelectBase() + " WHERE b.student_id = ? ORDER BY b.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapBooking(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public List<MentorBooking> findBookingsForMentor(int mentorId) {
        releaseExpiredHolds();
        List<MentorBooking> list = new ArrayList<>();
        String sql = bookingSelectBase() + " WHERE b.mentor_id = ? ORDER BY s.slot_date ASC, s.start_time ASC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, mentorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapBooking(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    private String bookingSelectBase() {
        return "SELECT b.*, s.slot_date, s.start_time, s.end_time, s.mode, s.topic, s.location_or_link, " +
                "mu.name AS mentor_name, su.name AS student_name " +
                "FROM mentor_bookings b " +
                "JOIN mentor_availability_slots s ON b.slot_id = s.id " +
                "JOIN mentors m ON b.mentor_id = m.id " +
                "JOIN users mu ON m.user_id = mu.id " +
                "JOIN users su ON b.student_id = su.id";
    }

    // =========================================================
    // MASKED PAYMENT METHODS & PAYMENTS
    // =========================================================

    public List<MaskedPaymentMethod> findMaskedPaymentMethods(int userId) {
        List<MaskedPaymentMethod> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT * FROM payment_methods_masked WHERE user_id = ? ORDER BY is_default DESC, id DESC")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MaskedPaymentMethod m = new MaskedPaymentMethod();
                    m.setId(rs.getInt("id"));
                    m.setUserId(rs.getInt("user_id"));
                    m.setMethodType(rs.getString("method_type"));
                    m.setMaskedLabel(rs.getString("masked_label"));
                    m.setProviderHint(rs.getString("provider_hint"));
                    m.setDefaultMethod(rs.getInt("is_default") == 1);
                    m.setCreatedAt(rs.getString("created_at"));
                    list.add(m);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void addMaskedPaymentMethod(int userId, String type, String maskedLabel, String providerHint) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO payment_methods_masked(user_id, method_type, masked_label, provider_hint, is_default, created_at) VALUES (?, ?, ?, ?, 0, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, type);
            ps.setString(3, maskedLabel);
            ps.setString(4, providerHint);
            ps.setString(5, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void deleteMaskedPaymentMethod(int methodId, int userId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM payment_methods_masked WHERE id = ? AND user_id = ?")) {
            ps.setInt(1, methodId);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public PaymentRecord savePayment(PaymentRecord p) {
        String sql = "INSERT INTO payments(booking_id, student_id, mentor_id, amount_inr, currency, method, status, transaction_id, refund_status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, p.getBookingId());
            ps.setInt(2, p.getStudentId());
            ps.setInt(3, p.getMentorId());
            ps.setInt(4, p.getAmountInr());
            ps.setString(5, p.getCurrency());
            ps.setString(6, p.getMethod());
            ps.setString(7, p.getStatus());
            ps.setString(8, p.getTransactionId());
            ps.setString(9, p.getRefundStatus());
            ps.setString(10, p.getCreatedAt());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                p.setId(rs.getInt(1));
            }
            return p;
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving payment", e);
        }
    }

    public void markBookingPaymentRefundPending(int bookingId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE payments SET refund_status = 'REFUND_PENDING', status = 'REFUND_PENDING' WHERE booking_id = ? AND status = 'SUCCESS'")) {
            ps.setInt(1, bookingId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<PaymentRecord> findPaymentsForStudent(int studentId) {
        return queryPayments("WHERE p.student_id = ?", studentId);
    }

    public List<PaymentRecord> findPaymentsForMentor(int mentorId) {
        return queryPayments("WHERE p.mentor_id = ?", mentorId);
    }

    public List<PaymentRecord> findAllPayments() {
        return queryPayments("", null);
    }

    private List<PaymentRecord> queryPayments(String whereClause, Integer param) {
        List<PaymentRecord> list = new ArrayList<>();
        String sql = "SELECT p.*, su.name AS student_name, mu.name AS mentor_name " +
                "FROM payments p " +
                "JOIN users su ON p.student_id = su.id " +
                "JOIN mentors m ON p.mentor_id = m.id " +
                "JOIN users mu ON m.user_id = mu.id " +
                whereClause + " ORDER BY p.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PaymentRecord r = new PaymentRecord();
                    r.setId(rs.getInt("id"));
                    r.setBookingId(rs.getInt("booking_id"));
                    r.setStudentId(rs.getInt("student_id"));
                    r.setMentorId(rs.getInt("mentor_id"));
                    r.setStudentName(rs.getString("student_name"));
                    r.setMentorName(rs.getString("mentor_name"));
                    r.setAmountInr(rs.getInt("amount_inr"));
                    r.setCurrency(rs.getString("currency"));
                    r.setMethod(rs.getString("method"));
                    r.setStatus(rs.getString("status"));
                    r.setTransactionId(rs.getString("transaction_id"));
                    r.setRefundStatus(rs.getString("refund_status"));
                    r.setCreatedAt(rs.getString("created_at"));
                    list.add(r);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    // =========================================================
    // MENTOR REVIEWS & MODERATION
    // =========================================================

    public List<MentorReview> findReviewsForMentor(int mentorId, boolean includeHidden) {
        List<MentorReview> list = new ArrayList<>();
        String sql = "SELECT r.*, u.name AS student_name, sp.branch, sp.year " +
                "FROM mentor_reviews r " +
                "JOIN users u ON r.student_id = u.id " +
                "LEFT JOIN student_profiles sp ON u.id = sp.user_id " +
                "WHERE r.mentor_id = ? " + (includeHidden ? "" : "AND r.is_hidden = 0 ") +
                "ORDER BY r.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, mentorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapReview(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public List<MentorReview> findAllReviewsForModeration() {
        List<MentorReview> list = new ArrayList<>();
        String sql = "SELECT r.*, u.name AS student_name, sp.branch, sp.year " +
                "FROM mentor_reviews r JOIN users u ON r.student_id = u.id " +
                "LEFT JOIN student_profiles sp ON u.id = sp.user_id ORDER BY r.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapReview(rs));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public MentorReview findReviewByBookingId(int bookingId) {
        String sql = "SELECT r.*, u.name AS student_name, sp.branch, sp.year " +
                "FROM mentor_reviews r JOIN users u ON r.student_id = u.id " +
                "LEFT JOIN student_profiles sp ON u.id = sp.user_id WHERE r.booking_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapReview(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void insertReview(MentorReview r) {
        String now = LocalDateTime.now().withNano(0).toString();
        String sql = "INSERT INTO mentor_reviews(booking_id, mentor_id, student_id, rating, tags, review_text, is_anonymous, is_demo, is_hidden, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, r.getBookingId());
            ps.setInt(2, r.getMentorId());
            ps.setInt(3, r.getStudentId());
            ps.setInt(4, r.getRating());
            ps.setString(5, r.getTags());
            ps.setString(6, r.getReviewText());
            ps.setInt(7, r.isAnonymous() ? 1 : 0);
            ps.setInt(8, r.isDemo() ? 1 : 0);
            ps.setString(9, now);
            ps.setString(10, now);
            ps.executeUpdate();
            recalculateMentorRating(conn, r.getMentorId());
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving review", e);
        }
    }

    public void updateReviewText(int reviewId, int mentorId, int rating, String tags, String text) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE mentor_reviews SET rating = ?, tags = ?, review_text = ?, updated_at = ? WHERE id = ?")) {
            ps.setInt(1, rating);
            ps.setString(2, tags);
            ps.setString(3, text);
            ps.setString(4, now);
            ps.setInt(5, reviewId);
            ps.executeUpdate();
            recalculateMentorRating(conn, mentorId);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void setMentorReply(int reviewId, String reply) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE mentor_reviews SET mentor_reply = ? WHERE id = ?")) {
            ps.setString(1, reply);
            ps.setInt(2, reviewId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void reportReview(int reviewId, int reporterId, String reason) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO review_reports(review_id, reporter_id, reason, status, created_at) VALUES (?, ?, ?, 'OPEN', ?)")) {
            ps.setInt(1, reviewId);
            ps.setInt(2, reporterId);
            ps.setString(3, reason);
            ps.setString(4, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void setReviewHidden(int reviewId, int mentorId, boolean hidden) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE mentor_reviews SET is_hidden = ? WHERE id = ?")) {
            ps.setInt(1, hidden ? 1 : 0);
            ps.setInt(2, reviewId);
            ps.executeUpdate();
            recalculateMentorRating(conn, mentorId);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void recalculateMentorRating(Connection conn, int mentorId) throws SQLException {
        double avg = 4.8;
        int count = 0;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) AS cnt, AVG(rating) AS avg_r FROM mentor_reviews WHERE mentor_id = ? AND is_hidden = 0")) {
            ps.setInt(1, mentorId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    count = rs.getInt("cnt");
                    if (count > 0) avg = Math.round(rs.getDouble("avg_r") * 10.0) / 10.0;
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE mentors SET rating = ? WHERE id = ?")) {
            ps.setDouble(1, avg);
            ps.setInt(2, mentorId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE mentor_profiles SET avg_rating = ?, total_reviews = ? " +
                "WHERE user_id = (SELECT user_id FROM mentors WHERE id = ?)")) {
            ps.setDouble(1, avg);
            ps.setInt(2, count);
            ps.setInt(3, mentorId);
            ps.executeUpdate();
        }
    }

    private MentorAvailabilitySlot mapSlot(ResultSet rs) throws SQLException {
        MentorAvailabilitySlot s = new MentorAvailabilitySlot();
        s.setId(rs.getInt("id"));
        s.setMentorId(rs.getInt("mentor_id"));
        s.setSlotDate(rs.getString("slot_date"));
        s.setStartTime(rs.getString("start_time"));
        s.setEndTime(rs.getString("end_time"));
        s.setDurationMinutes(rs.getInt("duration_minutes"));
        s.setMode(rs.getString("mode"));
        s.setLocationOrLink(rs.getString("location_or_link"));
        s.setTopic(rs.getString("topic"));
        s.setMaxStudents(rs.getInt("max_students"));
        s.setPriceInr(rs.getInt("price_inr"));
        s.setRecurringWeekly(rs.getInt("is_recurring_weekly") == 1);
        s.setBlocked(rs.getInt("is_blocked") == 1);
        s.setStatus(rs.getString("status"));
        s.setHeldUntil(rs.getString("held_until"));
        return s;
    }

    private MentorBooking mapBooking(ResultSet rs) throws SQLException {
        MentorBooking b = new MentorBooking();
        b.setId(rs.getInt("id"));
        b.setSlotId(rs.getInt("slot_id"));
        b.setMentorId(rs.getInt("mentor_id"));
        b.setStudentId(rs.getInt("student_id"));
        b.setMentorName(rs.getString("mentor_name"));
        b.setStudentName(rs.getString("student_name"));
        b.setSlotDate(rs.getString("slot_date"));
        b.setStartTime(rs.getString("start_time"));
        b.setEndTime(rs.getString("end_time"));
        b.setMode(rs.getString("mode"));
        b.setTopic(rs.getString("topic"));
        b.setLocationOrLink(rs.getString("location_or_link"));
        b.setStudentGoal(rs.getString("student_goal"));
        b.setBookingStatus(rs.getString("booking_status"));
        b.setPriceInr(rs.getInt("price_inr"));
        b.setCancellationReason(rs.getString("cancellation_reason"));
        b.setCreatedAt(rs.getString("created_at"));
        b.setUpdatedAt(rs.getString("updated_at"));
        return b;
    }

    private MentorReview mapReview(ResultSet rs) throws SQLException {
        MentorReview r = new MentorReview();
        r.setId(rs.getInt("id"));
        r.setBookingId(rs.getInt("booking_id"));
        r.setMentorId(rs.getInt("mentor_id"));
        r.setStudentId(rs.getInt("student_id"));
        boolean anon = rs.getInt("is_anonymous") == 1;
        r.setAnonymous(anon);
        String branch = rs.getString("branch");
        int yr = rs.getInt("year");
        String by = (branch != null ? branch : "BEU") + (yr > 0 ? " • Year " + yr : "");
        r.setBranchYearLabel(by);
        r.setStudentDisplayName(anon ? ("Verified Student (" + by + ")") : rs.getString("student_name"));
        r.setRating(rs.getInt("rating"));
        r.setTags(rs.getString("tags"));
        r.setReviewText(rs.getString("review_text"));
        r.setDemo(rs.getInt("is_demo") == 1);
        r.setHidden(rs.getInt("is_hidden") == 1);
        r.setMentorReply(rs.getString("mentor_reply"));
        r.setCreatedAt(rs.getString("created_at"));
        r.setUpdatedAt(rs.getString("updated_at"));
        return r;
    }
}
