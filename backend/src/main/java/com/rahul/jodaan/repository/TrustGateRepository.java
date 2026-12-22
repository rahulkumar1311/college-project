package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.AuditLogEntry;
import com.rahul.jodaan.model.MentorApprovalRequest;
import com.rahul.jodaan.model.StudentRosterEntry;
import com.rahul.jodaan.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for Campus Trust Gate: student roster, OTP challenges,
 * mentor verification approvals, user status, and audit logs.
 */
public class TrustGateRepository {

    public StudentRosterEntry findActiveRosterEntry(int collegeId, String regNo) {
        String sql = "SELECT r.*, c.name AS college_name FROM student_roster r " +
                "JOIN colleges c ON r.college_id = c.id " +
                "WHERE r.college_id = ? AND UPPER(TRIM(r.registration_number)) = UPPER(TRIM(?)) LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, collegeId);
            ps.setString(2, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRoster(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Roster lookup failed", e);
        }
        return null;
    }

    public StudentRosterEntry findRosterByEmailOrReg(String identifier) {
        String sql = "SELECT r.*, c.name AS college_name FROM student_roster r " +
                "JOIN colleges c ON r.college_id = c.id " +
                "WHERE LOWER(TRIM(r.college_email)) = LOWER(TRIM(?)) " +
                "OR UPPER(TRIM(r.registration_number)) = UPPER(TRIM(?)) LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, identifier);
            ps.setString(2, identifier);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRoster(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Roster lookup failed", e);
        }
        return null;
    }

    public List<StudentRosterEntry> findAllRosterEntries() {
        List<StudentRosterEntry> list = new ArrayList<>();
        String sql = "SELECT r.*, c.name AS college_name FROM student_roster r " +
                "JOIN colleges c ON r.college_id = c.id ORDER BY r.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRoster(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Failed listing roster", e);
        }
        return list;
    }

    public void upsertRosterEntry(StudentRosterEntry entry) {
        String sql = "INSERT INTO student_roster(college_id, registration_number, full_name, college_email, branch, year, section, mobile_optional, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                "ON CONFLICT(college_id, registration_number) DO UPDATE SET " +
                "full_name=excluded.full_name, college_email=excluded.college_email, branch=excluded.branch, " +
                "year=excluded.year, section=excluded.section, mobile_optional=excluded.mobile_optional, status=excluded.status";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, entry.getCollegeId());
            ps.setString(2, entry.getRegistrationNumber());
            ps.setString(3, entry.getFullName());
            ps.setString(4, entry.getCollegeEmail());
            ps.setString(5, entry.getBranch());
            ps.setInt(6, entry.getYear());
            ps.setString(7, entry.getSection());
            ps.setString(8, entry.getMobileOptional());
            ps.setString(9, entry.getStatus());
            ps.setString(10, entry.getCreatedAt());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving roster entry", e);
        }
    }

    public String getLastOtpCreatedAt(String email, String purpose) {
        String sql = "SELECT created_at FROM otp_challenges WHERE LOWER(target_email) = LOWER(?) AND purpose = ? ORDER BY id DESC LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, purpose);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            return null;
        }
    }

    public int countRecentOtpRequests(String email, String sinceIso) {
        String sql = "SELECT COUNT(*) FROM otp_challenges WHERE LOWER(target_email) = LOWER(?) AND created_at >= ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, sinceIso);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    public void createOtpChallenge(String targetEmail, String regNo, Integer collegeId, String purpose,
                                   String otpHash, String expiresAt, String createdAt) {
        String sql = "INSERT INTO otp_challenges(target_email, registration_number, college_id, purpose, otp_hash, expires_at, attempts, used, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, 0, 0, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, targetEmail);
            ps.setString(2, regNo);
            if (collegeId != null) ps.setInt(3, collegeId); else ps.setNull(3, java.sql.Types.INTEGER);
            ps.setString(4, purpose);
            ps.setString(5, otpHash);
            ps.setString(6, expiresAt);
            ps.setString(7, createdAt);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed storing OTP challenge", e);
        }
    }

    public OtpRecord findLatestOtpChallenge(String targetEmail, String purpose) {
        String sql = "SELECT id, otp_hash, expires_at, attempts, used, college_id, registration_number FROM otp_challenges " +
                "WHERE LOWER(target_email) = LOWER(?) AND purpose = ? ORDER BY id DESC LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, targetEmail);
            ps.setString(2, purpose);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new OtpRecord(rs.getInt("id"), rs.getString("otp_hash"),
                            rs.getString("expires_at"), rs.getInt("attempts"), rs.getInt("used") == 1,
                            rs.getInt("college_id"), rs.getString("registration_number"));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed reading OTP challenge", e);
        }
        return null;
    }

    public void incrementOtpAttempts(int challengeId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE otp_challenges SET attempts = attempts + 1 WHERE id = ?")) {
            ps.setInt(1, challengeId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void markOtpUsed(int challengeId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE otp_challenges SET used = 1 WHERE id = ? AND used = 0")) {
            ps.setInt(1, challengeId);
            if (ps.executeUpdate() != 1) throw new IllegalStateException("This OTP has already been used.");
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public User findUserByEmailOrReg(String identifier) {
        if (identifier == null || identifier.isBlank()) return null;
        String field = identifier.contains("@") ? "u.email" : "u.registration_number";
        String sql = "SELECT u.*, c.name AS college_name FROM users u JOIN colleges c ON u.college_id = c.id " +
                "WHERE LOWER(TRIM(" + field + ")) = LOWER(TRIM(?)) LIMIT 2";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, identifier);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    User user = mapUser(rs);
                    if (rs.next()) throw new IllegalArgumentException("Multiple accounts match. Use your college email or contact your college.");
                    return user;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("User lookup failed", e);
        }
        return null;
    }

    public List<User> findAllStudentsForAdmin() {
        List<User> list = new ArrayList<>();
        String sql = "SELECT u.*, c.name AS college_name FROM users u JOIN colleges c ON u.college_id = c.id " +
                "WHERE u.role = 'STUDENT' ORDER BY u.id";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapUser(rs));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void checkActivationTarget(StudentRosterEntry roster) {
        try (Connection conn = DatabaseManager.getConnection()) {
            findActivationTarget(conn, roster);
        } catch (SQLException e) {
            throw new RuntimeException("Could not verify the student account.", e);
        }
    }

    // An existing demo student may have no registration number yet. Never relink a
    // different identity, change an account's role or override an admin's decision.
    private Integer findActivationTarget(Connection conn, StudentRosterEntry roster) throws SQLException {
        String sql = """
                SELECT id, email, role, college_id, registration_number, is_active, verification_status
                FROM users WHERE LOWER(TRIM(email)) = LOWER(TRIM(?))
                OR (college_id = ? AND UPPER(TRIM(registration_number)) = UPPER(TRIM(?)))
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roster.getCollegeEmail());
            ps.setInt(2, roster.getCollegeId());
            ps.setString(3, roster.getRegistrationNumber());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                int id = rs.getInt("id");
                String reg = rs.getString("registration_number");
                if (!"STUDENT".equalsIgnoreCase(rs.getString("role")) || rs.getInt("is_active") != 1
                        || !"VERIFIED_STUDENT".equalsIgnoreCase(rs.getString("verification_status"))
                        || rs.getInt("college_id") != roster.getCollegeId()
                        || !rs.getString("email").trim().equalsIgnoreCase(roster.getCollegeEmail())
                        || (reg != null && !reg.isBlank() && !reg.trim().equalsIgnoreCase(roster.getRegistrationNumber()))
                        || rs.next()) {
                    throw new IllegalArgumentException("This account cannot be activated. Contact your college Admin/TPO.");
                }
                return id;
            }
        }
    }

    public int createOrUpdateVerifiedStudent(StudentRosterEntry roster, String passwordHash, String salt) {
        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Integer existing = findActivationTarget(conn, roster);
                if (existing != null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET password_hash = ?, password_salt = ?, registration_number = ? WHERE id = ?")) {
                        ps.setString(1, passwordHash);
                        ps.setString(2, salt);
                        ps.setString(3, roster.getRegistrationNumber());
                        ps.setInt(4, existing);
                        ps.executeUpdate();
                    }
                    conn.commit();
                    return existing;
                }
                int newId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users(name, email, password_hash, password_salt, role, college_id, registration_number, verification_status, is_active) " +
                        "VALUES (?, ?, ?, ?, 'STUDENT', ?, ?, 'VERIFIED_STUDENT', 1)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, roster.getFullName());
                    ps.setString(2, roster.getCollegeEmail());
                    ps.setString(3, passwordHash);
                    ps.setString(4, salt);
                    ps.setInt(5, roster.getCollegeId());
                    ps.setString(6, roster.getRegistrationNumber());
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        newId = rs.getInt(1);
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO student_profiles(user_id, branch, year, goal, language, district, bio) " +
                        "VALUES (?, ?, ?, 'Explore internships, hackathons, and mentors', 'Hinglish', 'Bihar', ?)")) {
                    ps.setInt(1, newId);
                    ps.setString(2, roster.getBranch());
                    ps.setInt(3, roster.getYear());
                    ps.setString(4, "Verified student at " + roster.getCollegeName());
                    ps.executeUpdate();
                }
                conn.commit();
                return newId;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed activating student account", e);
        }
    }

    public void updateUserPassword(int userId, String passwordHash, String salt) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET password_hash = ?, password_salt = ? WHERE id = ?")) {
            ps.setString(1, passwordHash);
            ps.setString(2, salt);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void setUserActive(int userId, boolean active) {
        String ver = active ? "VERIFIED_STUDENT" : "DEACTIVATED";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET is_active = ?, verification_status = ? WHERE id = ? AND role = 'STUDENT'")) {
            ps.setInt(1, active ? 1 : 0);
            ps.setString(2, ver);
            ps.setInt(3, userId);
            if (ps.executeUpdate() != 1) throw new IllegalArgumentException("Student account not found.");
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public int createMentorApprovalApplication(int userId, String mentorType, String email, String empId,
                                             String dept, String designation, String companyOrCollege,
                                             String headline, String bio, String topics, String langs,
                                             String proofDetails, int priceInr) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mentor_profiles(user_id, mentor_type, verified_status, department, designation, company_or_college, headline, bio, topics, languages, price_inr, allow_paid) " +
                        "VALUES (?, ?, 'PENDING_APPROVAL', ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT(user_id) DO UPDATE SET mentor_type=excluded.mentor_type, verified_status='PENDING_APPROVAL', department=excluded.department, designation=excluded.designation")) {
                    ps.setInt(1, userId);
                    ps.setString(2, mentorType);
                    ps.setString(3, dept);
                    ps.setString(4, designation);
                    ps.setString(5, companyOrCollege);
                    ps.setString(6, headline);
                    ps.setString(7, bio);
                    ps.setString(8, topics);
                    ps.setString(9, langs);
                    ps.setInt(10, priceInr);
                    ps.setInt(11, priceInr > 0 ? 1 : 0);
                    ps.executeUpdate();
                }

                int reqId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mentor_approval_requests(user_id, mentor_type, college_email, employee_id, department, designation, proof_details, status, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING_APPROVAL', ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, userId);
                    ps.setString(2, mentorType);
                    ps.setString(3, email);
                    ps.setString(4, empId);
                    ps.setString(5, dept);
                    ps.setString(6, designation);
                    ps.setString(7, proofDetails);
                    ps.setString(8, now);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        reqId = rs.getInt(1);
                    }
                }
                conn.commit();
                return reqId;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed submitting mentor application", e);
        }
    }

    public int createPendingMentorUser(String name, String email, String passHash, String salt, int collegeId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO users(name, email, password_hash, password_salt, role, college_id, verification_status, is_active) " +
                     "VALUES (?, ?, ?, ?, 'MENTOR', ?, 'PENDING_APPROVAL', 1)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, passHash);
            ps.setString(4, salt);
            ps.setInt(5, collegeId);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed creating mentor user", e);
        }
    }

    public List<MentorApprovalRequest> findAllMentorApprovalRequests() {
        List<MentorApprovalRequest> list = new ArrayList<>();
        String sql = "SELECT r.*, u.name AS applicant_name FROM mentor_approval_requests r " +
                "JOIN users u ON r.user_id = u.id ORDER BY r.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                MentorApprovalRequest req = new MentorApprovalRequest();
                req.setId(rs.getInt("id"));
                req.setUserId(rs.getInt("user_id"));
                req.setApplicantName(rs.getString("applicant_name"));
                req.setMentorType(rs.getString("mentor_type"));
                req.setCollegeEmail(rs.getString("college_email"));
                req.setEmployeeId(rs.getString("employee_id"));
                req.setDepartment(rs.getString("department"));
                req.setDesignation(rs.getString("designation"));
                req.setProofDetails(rs.getString("proof_details"));
                req.setStatus(rs.getString("status"));
                req.setReviewReason(rs.getString("review_reason"));
                req.setCreatedAt(rs.getString("created_at"));
                list.add(req);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void updateMentorApprovalStatus(int requestId, int adminId, String status, String reason) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int userId = -1;
                String expertise = "Career & Technical Mentorship";
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT r.user_id, mp.headline FROM mentor_approval_requests r " +
                        "LEFT JOIN mentor_profiles mp ON r.user_id = mp.user_id WHERE r.id = ?")) {
                    ps.setInt(1, requestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            userId = rs.getInt("user_id");
                            if (rs.getString("headline") != null) expertise = rs.getString("headline");
                        }
                    }
                }
                if (userId <= 0) throw new IllegalArgumentException("Approval request not found");

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE mentor_approval_requests SET status = ?, reviewed_by = ?, review_reason = ?, reviewed_at = ? WHERE id = ?")) {
                    ps.setString(1, status);
                    ps.setInt(2, adminId);
                    ps.setString(3, reason);
                    ps.setString(4, now);
                    ps.setInt(5, requestId);
                    ps.executeUpdate();
                }

                String userVerStatus = "APPROVED".equals(status) ? "VERIFIED_MENTOR" : status;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET verification_status = ?, role = 'MENTOR' " +
                        "WHERE id = ? AND (role = 'MENTOR' OR (role = 'STUDENT' AND ? = 'APPROVED'))")) {
                    ps.setString(1, userVerStatus);
                    ps.setInt(2, userId);
                    ps.setString(3, status);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE mentor_profiles SET verified_status = ? WHERE user_id = ?")) {
                    ps.setString(1, status);
                    ps.setInt(2, userId);
                    ps.executeUpdate();
                }

                if ("APPROVED".equals(status)) {
                    try (PreparedStatement chk = conn.prepareStatement("SELECT id FROM mentors WHERE user_id = ?")) {
                        chk.setInt(1, userId);
                        try (ResultSet rs = chk.executeQuery()) {
                            if (!rs.next()) {
                                try (PreparedStatement ins = conn.prepareStatement(
                                        "INSERT INTO mentors(user_id, expertise, experience_years, available_slots, rating) VALUES (?, ?, 3, 2, 4.8)")) {
                                    ins.setInt(1, userId);
                                    ins.setString(2, expertise);
                                    ins.executeUpdate();
                                }
                            }
                        }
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
            throw new RuntimeException("Failed updating mentor approval", e);
        }
    }

    public void addAuditLog(Integer actorUserId, String action, String targetType, String targetId, String details) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO audit_logs(actor_user_id, action, target_type, target_id, details, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            if (actorUserId != null) ps.setInt(1, actorUserId); else ps.setNull(1, java.sql.Types.INTEGER);
            ps.setString(2, action);
            ps.setString(3, targetType);
            ps.setString(4, targetId);
            ps.setString(5, details);
            ps.setString(6, now);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public List<AuditLogEntry> findRecentAuditLogs(int limit) {
        List<AuditLogEntry> list = new ArrayList<>();
        String sql = "SELECT a.*, COALESCE(u.name, 'System') AS actor_name FROM audit_logs a " +
                "LEFT JOIN users u ON a.actor_user_id = u.id ORDER BY a.id DESC LIMIT ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditLogEntry e = new AuditLogEntry();
                    e.setId(rs.getInt("id"));
                    e.setActorUserId(rs.getInt("actor_user_id"));
                    e.setActorName(rs.getString("actor_name"));
                    e.setAction(rs.getString("action"));
                    e.setTargetType(rs.getString("target_type"));
                    e.setTargetId(rs.getString("target_id"));
                    e.setDetails(rs.getString("details"));
                    e.setCreatedAt(rs.getString("created_at"));
                    list.add(e);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void addNotification(int userId, String title, String message) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO notifications(user_id, title, message, is_read, created_at) VALUES (?, ?, ?, 0, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, title);
            ps.setString(3, message);
            ps.setString(4, now);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    private StudentRosterEntry mapRoster(ResultSet rs) throws SQLException {
        StudentRosterEntry r = new StudentRosterEntry();
        r.setId(rs.getInt("id"));
        r.setCollegeId(rs.getInt("college_id"));
        r.setCollegeName(rs.getString("college_name"));
        r.setRegistrationNumber(rs.getString("registration_number"));
        r.setFullName(rs.getString("full_name"));
        r.setCollegeEmail(rs.getString("college_email"));
        r.setBranch(rs.getString("branch"));
        r.setYear(rs.getInt("year"));
        r.setSection(rs.getString("section"));
        r.setMobileOptional(rs.getString("mobile_optional"));
        r.setStatus(rs.getString("status"));
        r.setCreatedAt(rs.getString("created_at"));
        return r;
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setName(rs.getString("name"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(rs.getString("role"));
        u.setCollegeId(rs.getInt("college_id"));
        u.setCollegeName(rs.getString("college_name"));
        try { u.setRegistrationNumber(rs.getString("registration_number")); } catch (SQLException ignored) {}
        try { u.setVerificationStatus(rs.getString("verification_status")); } catch (SQLException ignored) {}
        try { u.setActive(rs.getInt("is_active") == 1); } catch (SQLException ignored) {}
        try { u.setPasswordSalt(rs.getString("password_salt")); } catch (SQLException ignored) {}
        return u;
    }

    public record OtpRecord(int id, String otpHash, String expiresAt, int attempts, boolean used,
                            int collegeId, String registrationNumber) {}
}
