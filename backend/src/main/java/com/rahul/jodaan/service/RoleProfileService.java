package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.TrustGateRepository;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Role-based profile service:
 * - Enforces Student / Mentor / Dual-Role / Admin access & locked verified fields
 * - Validates CGPA, percentages, graduation year, URLs, photo/resume paths
 * - Calculates profile completeness checklist
 * - Persists privacy settings & remembered device account (without auto-login)
 */
public class RoleProfileService {

    private final Path rememberedFile;
    private final TrustGateRepository trustRepo = new TrustGateRepository();

    public RoleProfileService() {
        this(Path.of("data", "remembered_user.properties"));
    }

    public RoleProfileService(Path rememberedFile) {
        this.rememberedFile = rememberedFile.toAbsolutePath();
    }

    public enum ProfileMode { STUDENT, MENTOR, ADMIN }

    public ProfileMode resolveDefaultMode(User user) {
        if (user == null || user.isGuest()) return ProfileMode.STUDENT;
        if ("ADMIN".equalsIgnoreCase(user.getRole())) return ProfileMode.ADMIN;
        if ("MENTOR".equalsIgnoreCase(user.getRole())) return ProfileMode.MENTOR;
        return ProfileMode.STUDENT;
    }

    public boolean isDualRoleSeniorMentor(User user) {
        if (user == null || user.isGuest()) return false;
        Mentor m = AppContext.mentorBooking().getMentorForUser(user.getId());
        StudentProfile sp = AppContext.users().findProfileByUserId(user.getId());
        return m != null && sp != null && ("Senior Student Mentor".equalsIgnoreCase(m.getMentorType()) || m.isDualRole());
    }

    public void saveStudentAcademicAndDetails(User actor, StudentProfile updated, String attemptedRegNo, String attemptedCollege) {
        if (actor == null || actor.isGuest()) {
            throw new SecurityException("Verified student account required.");
        }
        // Locked roster field protection
        if (attemptedRegNo != null && actor.getRegistrationNumber() != null
                && !attemptedRegNo.trim().equalsIgnoreCase(actor.getRegistrationNumber().trim())) {
            throw new SecurityException("Registration number is verified by college roster and locked.");
        }
        if (attemptedCollege != null && actor.getCollegeName() != null
                && !attemptedCollege.trim().equalsIgnoreCase(actor.getCollegeName().trim())) {
            throw new SecurityException("College name is verified by college roster and locked.");
        }

        if (updated.getYear() < 1 || updated.getYear() > 4) {
            throw new IllegalArgumentException("Year must be between 1 and 4.");
        }
        if (updated.getGraduationYear() < updated.getAdmissionYear()) {
            throw new IllegalArgumentException("Graduation year cannot be before admission year (" + updated.getAdmissionYear() + ").");
        }
        if (updated.getCgpa() != null && (updated.getCgpa() < 0.0 || updated.getCgpa() > 10.0)) {
            throw new IllegalArgumentException("CGPA must be between 0.0 and 10.0.");
        }
        if (updated.getPercentage10() != null && (updated.getPercentage10() < 0.0 || updated.getPercentage10() > 100.0)) {
            throw new IllegalArgumentException("10th percentage must be between 0 and 100.");
        }
        if (updated.getPercentage12() != null && (updated.getPercentage12() < 0.0 || updated.getPercentage12() > 100.0)) {
            throw new IllegalArgumentException("12th percentage must be between 0 and 100.");
        }
        validateOptionalUrl(updated.getGithubUrl(), "GitHub URL");
        validateOptionalUrl(updated.getLinkedinUrl(), "LinkedIn URL");
        validateOptionalUrl(updated.getPortfolioUrl(), "Portfolio URL");
        validateOptionalUrl(updated.getLeetcodeUrl(), "Coding Profile URL");

        String sql = "UPDATE student_profiles SET year=?, goal=?, language=?, district=?, bio=?, headline=?, " +
                "graduation_year=?, cgpa=?, percentage_10=?, percentage_12=?, status_badge=?, preferred_roles=?, preferred_mode=?, " +
                "github_url=?, linkedin_url=?, portfolio_url=?, leetcode_url=?, resume_path=?, resume_updated_at=?, " +
                "photo_path=?, cover_theme=?, privacy_visibility=?, share_cgpa=?, show_mobile=? WHERE user_id=?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, updated.getYear());
            ps.setString(2, nonNull(updated.getGoal()));
            ps.setString(3, nonNull(updated.getLanguage()));
            ps.setString(4, nonNull(updated.getDistrict()));
            ps.setString(5, nonNull(updated.getBio()));
            ps.setString(6, nonNull(updated.getHeadline()));
            ps.setInt(7, updated.getGraduationYear());
            if (updated.getCgpa() != null) ps.setDouble(8, updated.getCgpa()); else ps.setNull(8, java.sql.Types.REAL);
            if (updated.getPercentage10() != null) ps.setDouble(9, updated.getPercentage10()); else ps.setNull(9, java.sql.Types.REAL);
            if (updated.getPercentage12() != null) ps.setDouble(10, updated.getPercentage12()); else ps.setNull(10, java.sql.Types.REAL);
            ps.setString(11, updated.getStatusBadge());
            ps.setString(12, nonNull(updated.getPreferredRoles()));
            ps.setString(13, nonNull(updated.getPreferredMode()));
            ps.setString(14, nonNull(updated.getGithubUrl()));
            ps.setString(15, nonNull(updated.getLinkedinUrl()));
            ps.setString(16, nonNull(updated.getPortfolioUrl()));
            ps.setString(17, nonNull(updated.getLeetcodeUrl()));
            ps.setString(18, nonNull(updated.getResumePath()));
            ps.setString(19, nonNull(updated.getResumeUpdatedAt()));
            ps.setString(20, nonNull(updated.getPhotoPath()));
            ps.setString(21, updated.getCoverTheme() != null ? updated.getCoverTheme() : "CRIMSON");
            ps.setString(22, updated.getPrivacyVisibility() != null ? updated.getPrivacyVisibility() : "PUBLIC");
            ps.setInt(23, updated.isShareCgpa() ? 1 : 0);
            ps.setInt(24, updated.isShowMobile() ? 1 : 0);
            ps.setInt(25, actor.getId());
            ps.executeUpdate();
            trustRepo.addAuditLog(actor.getId(), "STUDENT_PROFILE_UPDATED", "USER", String.valueOf(actor.getId()), "Updated student profile");
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving student profile", e);
        }
    }

    public void saveMentorProfileDetails(User actor, Mentor updated) {
        if (actor == null || actor.isGuest()) {
            throw new SecurityException("Mentor account required.");
        }
        validateOptionalUrl(updated.getLinkedinUrl(), "LinkedIn URL");
        validateOptionalUrl(updated.getScholarUrl(), "Google Scholar URL");
        validateOptionalUrl(updated.getPortfolioUrl(), "Portfolio URL");

        String sql = "UPDATE mentor_profiles SET headline=?, bio=?, topics=?, languages=?, achievements=?, " +
                "status_badge=?, linkedin_url=?, scholar_url=?, portfolio_url=?, education=?, prep_instructions=?, " +
                "branches_mentored=?, levels_mentored=?, photo_path=?, cover_theme=? WHERE user_id=?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nonNull(updated.getHeadline()));
            ps.setString(2, nonNull(updated.getBio()));
            ps.setString(3, nonNull(updated.getTopics()));
            ps.setString(4, nonNull(updated.getLanguage()));
            ps.setString(5, nonNull(updated.getAchievements()));
            ps.setString(6, updated.getStatusBadge());
            ps.setString(7, nonNull(updated.getLinkedinUrl()));
            ps.setString(8, nonNull(updated.getScholarUrl()));
            ps.setString(9, nonNull(updated.getPortfolioUrl()));
            ps.setString(10, nonNull(updated.getEducation()));
            ps.setString(11, nonNull(updated.getPrepInstructions()));
            ps.setString(12, nonNull(updated.getBranchesMentored()));
            ps.setString(13, nonNull(updated.getLevelsMentored()));
            ps.setString(14, nonNull(updated.getPhotoPath()));
            ps.setString(15, updated.getCoverTheme() != null ? updated.getCoverTheme() : "AMBER");
            ps.setInt(16, actor.getId());
            ps.executeUpdate();
            trustRepo.addAuditLog(actor.getId(), "MENTOR_PROFILE_UPDATED", "USER", String.valueOf(actor.getId()), "Updated mentor profile");
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving mentor profile", e);
        }
    }

    public CompletenessReport calculateStudentCompleteness(StudentProfile p) {
        if (p == null) return new CompletenessReport(0, List.of("Complete student profile"));
        int score = 0;
        List<String> missing = new ArrayList<>();

        if (p.getBranch() != null && !p.getBranch().isBlank()) score += 15; else missing.add("Confirm branch");
        if (p.getHeadline() != null && !p.getHeadline().isBlank() && p.getBio() != null && !p.getBio().isBlank()) score += 15;
        else missing.add("Add headline & bio");
        if (p.getCgpa() != null) score += 15; else missing.add("Add CGPA");
        if (p.getHaveSkills() != null && p.getHaveSkills().size() >= 2) score += 20; else missing.add("Add at least 2 skills");
        if (p.getGoal() != null && !p.getGoal().isBlank()) score += 15; else missing.add("Set career goal");
        if ((p.getGithubUrl() != null && !p.getGithubUrl().isBlank()) || (p.getLinkedinUrl() != null && !p.getLinkedinUrl().isBlank())) score += 10;
        else missing.add("Add GitHub or LinkedIn link");
        if (p.getResumePath() != null && !p.getResumePath().isBlank()) score += 10; else missing.add("Upload PDF resume");

        return new CompletenessReport(Math.min(100, score), missing);
    }

    public boolean isCgpaVisibleToViewer(StudentProfile target, User viewer) {
        if (target == null) return false;
        if (viewer != null && (viewer.getId() == target.getUserId() || "ADMIN".equalsIgnoreCase(viewer.getRole()))) return true;
        if ("PRIVATE".equalsIgnoreCase(target.getPrivacyVisibility())) return false;
        if ("COLLEGE_ONLY".equalsIgnoreCase(target.getPrivacyVisibility())
                && (viewer == null || viewer.isGuest() || viewer.getCollegeId() != target.getCollegeId())) return false;
        return target.isShareCgpa();
    }

    public String validateAndCopyAsset(Path sourceFile, String kind, int userId) throws Exception {
        if (sourceFile == null || !Files.exists(sourceFile)) throw new IllegalArgumentException("File does not exist.");
        long size = Files.size(sourceFile);
        String name = sourceFile.getFileName().toString().toLowerCase();
        if ("photo".equals(kind)) {
            if (!(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg"))) {
                throw new IllegalArgumentException("Profile photo must be PNG or JPG.");
            }
            if (size > 5 * 1024 * 1024) throw new IllegalArgumentException("Photo must be under 5 MB.");
        } else {
            if (!name.endsWith(".pdf")) throw new IllegalArgumentException("Resume must be a PDF file.");
            if (size > 10 * 1024 * 1024) throw new IllegalArgumentException("Resume PDF must be under 10 MB.");
        }
        Path dir = Paths.get("data", "user-uploads", String.valueOf(userId));
        Files.createDirectories(dir);
        Path dest = dir.resolve(kind + "_" + LocalDate.now() + "_" + sourceFile.getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_"));
        Files.copy(sourceFile, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return dest.toString();
    }

    // Remembered device user (never auto-login; password or OTP still required)
    public void saveRememberedUser(User user) {
        if (user == null || user.isGuest()) return;
        try {
            Files.createDirectories(rememberedFile.getParent());
            Properties p = new Properties();
            p.setProperty("name", user.getName());
            p.setProperty("email", user.getEmail());
            p.setProperty("initials", user.getInitials());
            try (OutputStream out = Files.newOutputStream(rememberedFile)) {
                p.store(out, "Jodaan remembered account (password/OTP required)");
            }
        } catch (Exception ignored) {}
    }

    public RememberedUser loadRememberedUser() {
        if (!Files.exists(rememberedFile)) return null;
        try (InputStream in = Files.newInputStream(rememberedFile)) {
            Properties p = new Properties();
            p.load(in);
            String email = p.getProperty("email");
            String name = p.getProperty("name");
            String init = p.getProperty("initials");
            if (email != null && !email.isBlank() && name != null) {
                return new RememberedUser(name, email, DemoOtpService.maskEmail(email), init != null ? init : "JD");
            }
        } catch (Exception ignored) {}
        return null;
    }

    public void clearRememberedUser() {
        try { Files.deleteIfExists(rememberedFile); } catch (Exception ignored) {}
    }

    private void validateOptionalUrl(String url, String label) {
        if (url == null || url.isBlank()) return;
        if (!(url.trim().startsWith("http://") || url.trim().startsWith("https://"))) {
            throw new IllegalArgumentException(label + " must start with http:// or https://");
        }
    }

    private String nonNull(String s) { return s == null ? "" : s.trim(); }

    public record CompletenessReport(int percent, List<String> missingItems) {}
    public record RememberedUser(String name, String email, String maskedEmail, String initials) {}
}
