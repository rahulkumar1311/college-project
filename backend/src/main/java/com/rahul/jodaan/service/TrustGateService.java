package com.rahul.jodaan.service;

import com.rahul.jodaan.model.AuditLogEntry;
import com.rahul.jodaan.model.MentorApprovalRequest;
import com.rahul.jodaan.model.StudentRosterEntry;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.TrustGateRepository;
import com.rahul.jodaan.util.CsvReader;
import com.rahul.jodaan.util.PasswordHasher;
import com.rahul.jodaan.util.ValidationUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Campus Trust Gate service:
 * - Roster-verified student activation with hashed 6-digit college email OTP
 * - PBKDF2WithHmacSHA256 password hashing
 * - Forgot password OTP flow
 * - Faculty/Alumni/Industry/Senior mentor verification & admin approvals
 * - Role-based access control & audit logging
 */
public class TrustGateService {

    public static final int OTP_EXPIRY_MINUTES = 5;
    public static final int OTP_MAX_ATTEMPTS = 3;
    public static final int OTP_RESEND_COOLDOWN_SECONDS = 60;
    public static final int OTP_RATE_LIMIT_MAX_PER_15M = 5;

    private final TrustGateRepository repo = new TrustGateRepository();
    private final EmailOtpService otpService;
    private final SecureRandom random = new SecureRandom();
    private final java.util.Map<String, Integer> failedAttempts = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, LocalDateTime> lockoutUntil = new java.util.concurrent.ConcurrentHashMap<>();

    public TrustGateService() {
        SmtpEmailOtpService smtp = new SmtpEmailOtpService();
        this.otpService = smtp.isConfigured() ? smtp : new DemoOtpService();
    }

    public TrustGateService(EmailOtpService otpService) {
        this.otpService = otpService;
    }

    public EmailOtpService getOtpService() {
        return otpService;
    }

    // =========================================================
    // 1. STUDENT ROSTER ACTIVATION & PASSWORD AUTH
    // =========================================================

    public EmailOtpService.OtpDispatchResult requestStudentActivationOtp(int collegeId, String regNumber) {
        StudentRosterEntry roster = activationRoster(collegeId, regNumber);
        return issueOtpForEmail(roster.getCollegeEmail(), roster.getRegistrationNumber(), collegeId, "ACTIVATE");
    }

    private StudentRosterEntry activationRoster(int collegeId, String regNumber) {
        if (regNumber == null || regNumber.isBlank()) {
            throw new IllegalArgumentException("Please enter your college registration number.");
        }
        StudentRosterEntry roster = repo.findActiveRosterEntry(collegeId, regNumber);
        if (roster == null || !"ACTIVE".equalsIgnoreCase(roster.getStatus())) {
            repo.addAuditLog(null, "OTP_ACTIVATION_REJECTED", "ROSTER", regNumber.trim(),
                    "Generic rejection for unknown or inactive registration number");
            throw new IllegalArgumentException("Registration details could not be verified. Please contact your college TPO/Admin.");
        }

        repo.checkActivationTarget(roster);
        return roster;
    }

    public User verifyOtpAndActivateStudent(int collegeId, String regNumber, String otpInput, String newPassword) {
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        StudentRosterEntry roster = activationRoster(collegeId, regNumber);
        verifyOtpChallenge(roster.getCollegeEmail(), "ACTIVATE", otpInput, roster);

        String salt = PasswordHasher.generateSalt();
        String hash = PasswordHasher.hashPassword(newPassword, salt);
        int userId = repo.createOrUpdateVerifiedStudent(roster, hash, salt);
        repo.addAuditLog(userId, "STUDENT_ACTIVATED", "USER", String.valueOf(userId),
                "Verified student via college email OTP: " + DemoOtpService.maskEmail(roster.getCollegeEmail()));
        return repo.findUserByEmailOrReg(roster.getCollegeEmail());
    }

    public User loginWithCredentials(String emailOrRegNo, String password) {
        if (emailOrRegNo == null || emailOrRegNo.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Enter your college email or registration number and password.");
        }
        String key = emailOrRegNo.trim().toLowerCase();
        LocalDateTime locked = lockoutUntil.get(key);
        if (locked != null && LocalDateTime.now().isBefore(locked)) {
            long secs = Duration.between(LocalDateTime.now(), locked).getSeconds();
            throw new IllegalStateException("Too many failed attempts. Please wait " + Math.max(1, secs) + "s before retrying.");
        }

        User user = repo.findUserByEmailOrReg(emailOrRegNo.trim());
        if (user == null || !PasswordHasher.verifyPassword(password, user.getPasswordSalt(), user.getPasswordHash())) {
            int fails = failedAttempts.getOrDefault(key, 0) + 1;
            failedAttempts.put(key, fails);
            if (fails >= 5) {
                lockoutUntil.put(key, LocalDateTime.now().plusSeconds(120));
                failedAttempts.put(key, 0);
                throw new IllegalStateException("Too many failed attempts. Account login temporarily locked for 2 minutes.");
            }
            throw new IllegalArgumentException("Incorrect email, registration number or password.");
        }
        requireActiveAccount(user);
        failedAttempts.remove(key);
        lockoutUntil.remove(key);
        repo.addAuditLog(user.getId(), "USER_LOGIN", "USER", String.valueOf(user.getId()), "Credential login");
        return user;
    }

    private void requireActiveAccount(User user) {
        if (!user.isActive() || "DEACTIVATED".equalsIgnoreCase(user.getVerificationStatus())) {
            throw new IllegalArgumentException("Account is deactivated. Contact your college Admin/TPO.");
        }
        if ("SUSPENDED".equalsIgnoreCase(user.getVerificationStatus())) {
            throw new IllegalArgumentException("Account is suspended. Contact your college Admin/TPO.");
        }
    }

    public EmailOtpService.OtpDispatchResult requestPasswordResetOtp(String emailOrRegNo) {
        User user = passwordResetAccount(emailOrRegNo);
        return issueOtpForEmail(user.getEmail(), user.getRegistrationNumber(), user.getCollegeId(), "RESET_PASSWORD");
    }

    private User passwordResetAccount(String emailOrRegNo) {
        if (emailOrRegNo == null || emailOrRegNo.isBlank()) {
            throw new IllegalArgumentException("Enter your college email or registration number.");
        }
        // A roster import can change the email for a registration number. Only
        // the address on the account being reset may receive its reset code.
        User user = repo.findUserByEmailOrReg(emailOrRegNo.trim());
        if (user == null) {
            throw new IllegalArgumentException("Account not found. Check your college email or activate your account first.");
        }
        requireActiveAccount(user);
        return user;
    }

    public void resetPasswordWithOtp(String emailOrRegNo, String otpInput, String newPassword) {
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        User user = passwordResetAccount(emailOrRegNo);
        verifyOtpChallenge(user.getEmail(), "RESET_PASSWORD", otpInput);

        String salt = PasswordHasher.generateSalt();
        String hash = PasswordHasher.hashPassword(newPassword, salt);
        repo.updateUserPassword(user.getId(), hash, salt);
        repo.addAuditLog(user.getId(), "PASSWORD_RESET", "USER", String.valueOf(user.getId()), "Password reset via college email OTP");
    }

    // =========================================================
    // 2. OTP CORE (6-digit, 5m expiry, 60s cooldown, max 3 tries)
    // =========================================================

    private EmailOtpService.OtpDispatchResult issueOtpForEmail(String email, String regNo, Integer collegeId, String purpose) {
        if (!ValidationUtil.isValidEmail(email)) throw new IllegalArgumentException("Enter a valid college or work email.");
        LocalDateTime now = LocalDateTime.now();
        String lastIso = repo.getLastOtpCreatedAt(email, purpose);
        if (lastIso != null) {
            LocalDateTime last = LocalDateTime.parse(lastIso);
            long secs = Duration.between(last, now).getSeconds();
            if (secs < OTP_RESEND_COOLDOWN_SECONDS) {
                long wait = OTP_RESEND_COOLDOWN_SECONDS - secs;
                throw new IllegalStateException("Please wait " + wait + "s before requesting another OTP.");
            }
        }
        int recentCount = repo.countRecentOtpRequests(email, now.minusMinutes(15).toString());
        if (recentCount >= OTP_RATE_LIMIT_MAX_PER_15M) {
            throw new IllegalStateException("Too many OTP requests. Please try again after 15 minutes.");
        }

        String plainOtp = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String otpHash = DatabaseManager.sha256(plainOtp + ":" + email.toLowerCase(Locale.ROOT));
        String expiresAt = now.plusMinutes(OTP_EXPIRY_MINUTES).withNano(0).toString();
        EmailOtpService.OtpDispatchResult result = otpService.sendOtp(email, purpose, plainOtp);
        if (!result.sent()) throw new IllegalStateException(result.noticeMessage());
        repo.createOtpChallenge(email, regNo, collegeId, purpose, otpHash, expiresAt, now.withNano(0).toString());
        repo.addAuditLog(null, "OTP_REQUESTED", "OTP", DemoOtpService.maskEmail(email), "Purpose: " + purpose);

        return result;
    }

    public void verifyOtpChallenge(String targetEmail, String purpose, String otpInput) {
        verifyOtpChallenge(targetEmail, purpose, otpInput, null);
    }

    private void verifyOtpChallenge(String targetEmail, String purpose, String otpInput, StudentRosterEntry roster) {
        if (otpInput == null || !otpInput.trim().matches("\\d{6}")) {
            throw new IllegalArgumentException("Enter the 6-digit OTP.");
        }
        TrustGateRepository.OtpRecord rec = repo.findLatestOtpChallenge(targetEmail, purpose);
        if (rec == null || rec.used()) {
            throw new IllegalArgumentException("No active OTP found. Please request a new OTP.");
        }
        if (roster != null && (roster.getCollegeId() != rec.collegeId()
                || !roster.getRegistrationNumber().equalsIgnoreCase(rec.registrationNumber()))) {
            throw new IllegalArgumentException("Use the college and registration number you requested the OTP for.");
        }
        if (rec.attempts() >= OTP_MAX_ATTEMPTS) {
            throw new IllegalStateException("Maximum OTP attempts (3) exceeded. Please request a new OTP.");
        }
        LocalDateTime exp = LocalDateTime.parse(rec.expiresAt());
        if (LocalDateTime.now().isAfter(exp)) {
            throw new IllegalStateException("OTP expired (5 minute limit). Please request a new OTP.");
        }

        String providedHash = DatabaseManager.sha256(otpInput.trim() + ":" + targetEmail.toLowerCase(Locale.ROOT));
        if (!providedHash.equals(rec.otpHash())) {
            repo.incrementOtpAttempts(rec.id());
            int left = OTP_MAX_ATTEMPTS - (rec.attempts() + 1);
            throw new IllegalArgumentException("Incorrect OTP. " + Math.max(0, left) + " attempt(s) remaining.");
        }
        repo.markOtpUsed(rec.id());
    }

    // =========================================================
    // 3. TEACHER / ALUMNI / INDUSTRY / SENIOR MENTOR FLOW
    // =========================================================

    public EmailOtpService.OtpDispatchResult requestMentorEmailOtp(String email) {
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Enter a valid official/college email address.");
        }
        return issueOtpForEmail(email.trim(), null, null, "MENTOR_APPLY");
    }

    public int submitMentorApplication(User existingStudentOrNull, String fullName, String email, String password,
                                        int collegeId, String mentorType, String empId, String dept,
                                        String designation, String companyOrCollege, String headline,
                                        String bio, String topics, String langs, String proofDetails,
                                        int requestedPriceInr, String otpInput) {
        if ("Senior Student Mentor".equalsIgnoreCase(mentorType)) {
            if (existingStudentOrNull == null || !"STUDENT".equalsIgnoreCase(existingStudentOrNull.getRole())
                    || !existingStudentOrNull.isVerifiedStudent()) {
                throw new SecurityException("Senior Student Mentor must already be a Verified Student.");
            }
        } else {
            if (existingStudentOrNull == null && (password == null || password.isBlank() || password.length() < 6)) {
                throw new IllegalArgumentException("Password must be at least 6 characters.");
            }
            verifyOtpChallenge(email.trim(), "MENTOR_APPLY", otpInput);
        }

        int userId;
        if (existingStudentOrNull != null) {
            userId = existingStudentOrNull.getId();
        } else {
            String salt = PasswordHasher.generateSalt();
            String hash = PasswordHasher.hashPassword(password, salt);
            userId = repo.createPendingMentorUser(fullName, email.trim(), hash, salt, collegeId);
        }

        int price = "Verified Faculty Mentor".equalsIgnoreCase(mentorType) ? 0 : Math.max(0, requestedPriceInr);
        int reqId = repo.createMentorApprovalApplication(userId, mentorType, email.trim(), empId, dept,
                designation, companyOrCollege, headline, bio, topics, langs, proofDetails, price);
        repo.addAuditLog(userId, "MENTOR_APPLICATION_SUBMITTED", "MENTOR_REQUEST", String.valueOf(reqId),
                "Type: " + mentorType + " | Dept: " + dept);
        return reqId;
    }

    public void approveMentorRequest(User admin, int requestId, String reason) {
        requireAdmin(admin);
        repo.updateMentorApprovalStatus(requestId, admin.getId(), "APPROVED",
                (reason == null || reason.isBlank()) ? "Verified by College Admin/TPO" : reason);
        repo.addAuditLog(admin.getId(), "MENTOR_APPROVED", "MENTOR_REQUEST", String.valueOf(requestId), reason);
    }

    public void rejectMentorRequest(User admin, int requestId, String reason) {
        requireAdmin(admin);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required.");
        }
        repo.updateMentorApprovalStatus(requestId, admin.getId(), "REJECTED", reason);
        repo.addAuditLog(admin.getId(), "MENTOR_REJECTED", "MENTOR_REQUEST", String.valueOf(requestId), reason);
    }

    public void suspendMentorRequest(User admin, int requestId, String reason) {
        requireAdmin(admin);
        repo.updateMentorApprovalStatus(requestId, admin.getId(), "SUSPENDED",
                (reason == null || reason.isBlank()) ? "Suspended by Admin" : reason);
        repo.addAuditLog(admin.getId(), "MENTOR_SUSPENDED", "MENTOR_REQUEST", String.valueOf(requestId), reason);
    }

    // =========================================================
    // 4. ADMIN ROSTER IMPORT & ACCOUNT CONTROL + RBAC
    // =========================================================

    public int importStudentRosterCsv(User admin, Path csvPath, int collegeId) throws IOException {
        requireAdmin(admin);
        List<String[]> rows = CsvReader.readFromFile(csvPath);
        int count = 0;
        String today = LocalDate.now().toString();
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (r.length < 5) continue;
            StudentRosterEntry entry = new StudentRosterEntry();
            entry.setCollegeId(collegeId);
            entry.setRegistrationNumber(r[0].trim());
            entry.setFullName(r[1].trim());
            entry.setCollegeEmail(r[2].trim());
            entry.setBranch(r[3].trim());
            entry.setYear(parseInt(r[4].trim(), 1));
            entry.setSection(r.length > 5 ? r[5].trim() : "A");
            entry.setMobileOptional(r.length > 6 ? r[6].trim() : "");
            entry.setStatus(r.length > 7 && !r[7].isBlank() ? r[7].trim().toUpperCase() : "ACTIVE");
            entry.setCreatedAt(today);
            if (!entry.getRegistrationNumber().isEmpty() && !entry.getCollegeEmail().isEmpty()) {
                repo.upsertRosterEntry(entry);
                count++;
            }
        }
        repo.addAuditLog(admin.getId(), "ROSTER_IMPORT", "COLLEGE", String.valueOf(collegeId),
                "Imported/updated " + count + " roster records from " + csvPath.getFileName());
        return count;
    }

    public void setStudentActiveStatus(User admin, int targetUserId, boolean active) {
        requireAdmin(admin);
        repo.setUserActive(targetUserId, active);
        repo.addAuditLog(admin.getId(), active ? "STUDENT_ACTIVATED_ADMIN" : "STUDENT_DEACTIVATED_ADMIN",
                "USER", String.valueOf(targetUserId), "Active=" + active);
    }

    public void requireVerifiedStudent(User user) {
        if (user == null || user.isGuest() || !user.isActive()
                || (!user.isVerifiedStudent() && !"ADMIN".equalsIgnoreCase(user.getRole()) && !"MENTOR".equalsIgnoreCase(user.getRole()))) {
            throw new SecurityException("Verified student account required for this action.");
        }
    }

    public void requireVerifiedMentor(User user) {
        if (user == null || !user.isActive()
                || (!"MENTOR".equalsIgnoreCase(user.getRole()) && !"ADMIN".equalsIgnoreCase(user.getRole()))
                || "PENDING_APPROVAL".equalsIgnoreCase(user.getVerificationStatus())
                || "REJECTED".equalsIgnoreCase(user.getVerificationStatus())
                || "DEACTIVATED".equalsIgnoreCase(user.getVerificationStatus())
                || "SUSPENDED".equalsIgnoreCase(user.getVerificationStatus())) {
            throw new SecurityException("Approved Verified Mentor account required.");
        }
    }

    public void requireAdmin(User user) {
        if (user == null || !user.isActive() || !"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new SecurityException("College Admin / TPO permission required.");
        }
    }

    public List<StudentRosterEntry> getAllRosterEntries() { return repo.findAllRosterEntries(); }
    public List<MentorApprovalRequest> getAllMentorApprovalRequests() { return repo.findAllMentorApprovalRequests(); }
    public List<User> getAllStudentsForAdmin() { return repo.findAllStudentsForAdmin(); }
    public List<AuditLogEntry> getRecentAuditLogs(int limit) { return repo.findRecentAuditLogs(limit); }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }
}
