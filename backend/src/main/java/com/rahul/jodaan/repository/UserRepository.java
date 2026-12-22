package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.College;
import com.rahul.jodaan.model.NotificationItem;
import com.rahul.jodaan.model.Skill;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for users, student profiles, skills, colleges, and notifications.
 */
public class UserRepository {

    public User findByEmail(String email) {
        String sql = "SELECT u.*, c.name AS college_name FROM users u " +
                     "JOIN colleges c ON u.college_id = c.id WHERE u.email = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding user by email", e);
        }
        return null;
    }

    public User findFirstByRole(String role) {
        String sql = "SELECT u.*, c.name AS college_name FROM users u " +
                     "JOIN colleges c ON u.college_id = c.id WHERE u.role = ? ORDER BY u.id LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding user by role", e);
        }
        return null;
    }

    public List<User> findAllDemoUsers() {
        List<User> list = new ArrayList<>();
        String sql = "SELECT u.*, c.name AS college_name FROM users u " +
                     "JOIN colleges c ON u.college_id = c.id ORDER BY u.id";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapUser(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading users", e);
        }
        return list;
    }

    public StudentProfile findProfileByUserId(int userId) {
        String sql = "SELECT sp.*, u.name AS user_name, u.college_id, c.name AS college_name " +
                     "FROM student_profiles sp " +
                     "JOIN users u ON sp.user_id = u.id " +
                     "JOIN colleges c ON u.college_id = c.id " +
                     "WHERE sp.user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    StudentProfile profile = mapProfile(rs);
                    loadUserSkills(conn, profile);
                    return profile;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading student profile", e);
        }
        return null;
    }

    public List<StudentProfile> findAllStudentProfiles() {
        List<StudentProfile> list = new ArrayList<>();
        String sql = "SELECT sp.*, u.name AS user_name, u.college_id, c.name AS college_name " +
                     "FROM student_profiles sp " +
                     "JOIN users u ON sp.user_id = u.id " +
                     "JOIN colleges c ON u.college_id = c.id " +
                     "WHERE u.role = 'STUDENT' AND u.is_active = 1 " +
                     "AND u.verification_status NOT IN ('DEACTIVATED', 'SUSPENDED') ORDER BY u.id";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudentProfile p = mapProfile(rs);
                loadUserSkills(conn, p);
                list.add(p);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading student profiles", e);
        }
        return list;
    }

    public void updateProfile(StudentProfile profile) {
        String sql = "UPDATE student_profiles SET branch = ?, year = ?, goal = ?, language = ?, district = ?, bio = ? WHERE user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, profile.getBranch());
            ps.setInt(2, profile.getYear());
            ps.setString(3, profile.getGoal());
            ps.setString(4, profile.getLanguage());
            ps.setString(5, profile.getDistrict());
            ps.setString(6, profile.getBio());
            ps.setInt(7, profile.getUserId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating profile", e);
        }
    }

    public List<Skill> findAllSkills() {
        List<Skill> skills = new ArrayList<>();
        String sql = "SELECT id, name, category FROM skills ORDER BY name";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                skills.add(new Skill(rs.getInt("id"), rs.getString("name"), rs.getString("category")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading skills", e);
        }
        return skills;
    }

    public void addUserSkill(int userId, String skillName, String skillType, String proficiency) {
        try (Connection conn = DatabaseManager.getConnection()) {
            int skillId = ensureSkillExists(conn, skillName);
            String sql = "INSERT OR REPLACE INTO user_skills(user_id, skill_id, skill_type, proficiency) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setInt(2, skillId);
                ps.setString(3, skillType);
                ps.setString(4, proficiency == null ? "Intermediate" : proficiency);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error adding user skill", e);
        }
    }

    public void removeUserSkill(int userId, String skillName, String skillType) {
        String sql = "DELETE FROM user_skills WHERE user_id = ? AND skill_type = ? " +
                     "AND skill_id = (SELECT id FROM skills WHERE name = ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, skillType);
            ps.setString(3, skillName);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error removing user skill", e);
        }
    }

    public List<College> findAllColleges() {
        List<College> colleges = new ArrayList<>();
        String sql = "SELECT id, name, district, type FROM colleges ORDER BY name";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                colleges.add(new College(rs.getInt("id"), rs.getString("name"),
                        rs.getString("district"), rs.getString("type")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading colleges", e);
        }
        return colleges;
    }

    public List<NotificationItem> findNotificationsForUser(int userId) {
        List<NotificationItem> list = new ArrayList<>();
        String sql = "SELECT * FROM notifications WHERE user_id = ? ORDER BY id DESC LIMIT 10";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    NotificationItem item = new NotificationItem();
                    item.setId(rs.getInt("id"));
                    item.setUserId(rs.getInt("user_id"));
                    item.setTitle(rs.getString("title"));
                    item.setMessage(rs.getString("message"));
                    item.setRead(rs.getInt("is_read") == 1);
                    item.setCreatedAt(rs.getString("created_at"));
                    list.add(item);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading notifications", e);
        }
        return list;
    }

    public void markNotificationsRead(int userId) {
        String sql = "UPDATE notifications SET is_read = 1 WHERE user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error marking notifications read", e);
        }
    }

    private int ensureSkillExists(Connection conn, String skillName) throws SQLException {
        String findSql = "SELECT id FROM skills WHERE LOWER(name) = LOWER(?)";
        try (PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setString(1, skillName.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        }
        String insertSql = "INSERT INTO skills(name, category) VALUES (?, 'Custom')";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, skillName.trim());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private void loadUserSkills(Connection conn, StudentProfile profile) throws SQLException {
        String sql = "SELECT s.name, us.skill_type FROM user_skills us " +
                     "JOIN skills s ON us.skill_id = s.id WHERE us.user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, profile.getUserId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString("name");
                    String type = rs.getString("skill_type");
                    switch (type) {
                        case "HAVE" -> profile.getHaveSkills().add(name);
                        case "NEED" -> profile.getNeedSkills().add(name);
                        case "OFFER" -> profile.getOfferSkills().add(name);
                    }
                }
            }
        }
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

    private StudentProfile mapProfile(ResultSet rs) throws SQLException {
        StudentProfile p = new StudentProfile();
        p.setUserId(rs.getInt("user_id"));
        p.setBranch(rs.getString("branch"));
        p.setYear(rs.getInt("year"));
        p.setGoal(rs.getString("goal"));
        p.setLanguage(rs.getString("language"));
        p.setDistrict(rs.getString("district"));
        p.setBio(rs.getString("bio"));
        p.setUserName(rs.getString("user_name"));
        p.setCollegeId(rs.getInt("college_id"));
        p.setCollegeName(rs.getString("college_name"));
        try { p.setHeadline(rs.getString("headline")); } catch (SQLException ignored) {}
        try { p.setAdmissionYear(rs.getInt("admission_year")); } catch (SQLException ignored) {}
        try { p.setGraduationYear(rs.getInt("graduation_year")); } catch (SQLException ignored) {}
        try {
            double cg = rs.getDouble("cgpa");
            p.setCgpa(rs.wasNull() ? null : cg);
        } catch (SQLException ignored) {}
        try {
            double p10 = rs.getDouble("percentage_10");
            p.setPercentage10(rs.wasNull() ? null : p10);
        } catch (SQLException ignored) {}
        try {
            double p12 = rs.getDouble("percentage_12");
            p.setPercentage12(rs.wasNull() ? null : p12);
        } catch (SQLException ignored) {}
        try { if (rs.getString("status_badge") != null) p.setStatusBadge(rs.getString("status_badge")); } catch (SQLException ignored) {}
        try { if (rs.getString("preferred_roles") != null) p.setPreferredRoles(rs.getString("preferred_roles")); } catch (SQLException ignored) {}
        try { if (rs.getString("preferred_mode") != null) p.setPreferredMode(rs.getString("preferred_mode")); } catch (SQLException ignored) {}
        try { p.setGithubUrl(rs.getString("github_url")); } catch (SQLException ignored) {}
        try { p.setLinkedinUrl(rs.getString("linkedin_url")); } catch (SQLException ignored) {}
        try { p.setPortfolioUrl(rs.getString("portfolio_url")); } catch (SQLException ignored) {}
        try { p.setLeetcodeUrl(rs.getString("leetcode_url")); } catch (SQLException ignored) {}
        try { p.setResumePath(rs.getString("resume_path")); } catch (SQLException ignored) {}
        try { p.setResumeUpdatedAt(rs.getString("resume_updated_at")); } catch (SQLException ignored) {}
        try { p.setPhotoPath(rs.getString("photo_path")); } catch (SQLException ignored) {}
        try { if (rs.getString("cover_theme") != null) p.setCoverTheme(rs.getString("cover_theme")); } catch (SQLException ignored) {}
        try { if (rs.getString("privacy_visibility") != null) p.setPrivacyVisibility(rs.getString("privacy_visibility")); } catch (SQLException ignored) {}
        try { p.setShareCgpa(rs.getInt("share_cgpa") == 1); } catch (SQLException ignored) {}
        try { p.setShowMobile(rs.getInt("show_mobile") == 1); } catch (SQLException ignored) {}
        return p;
    }
}
