package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ScamResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data access for opportunities, applications, and scam check history.
 */
public class OpportunityRepository {

    public List<Opportunity> findAllForUser(int userId) {
        List<Opportunity> list = new ArrayList<>();
        String sql = "SELECT o.*, a.status AS app_status FROM opportunities o " +
                     "LEFT JOIN applications a ON o.id = a.opportunity_id AND a.user_id = ? " +
                     "ORDER BY o.deadline ASC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Opportunity opp = mapOpportunity(rs);
                    opp.setApplicationStatus(rs.getString("app_status") == null ? "NONE" : rs.getString("app_status"));
                    loadRequiredSkills(conn, opp);
                    list.add(opp);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading opportunities", e);
        }
        return list;
    }

    public void saveOrUpdateApplication(int userId, int opportunityId, String status) {
        if (userId <= 0) throw new IllegalArgumentException("Sign in to track opportunities.");
        String sql = "INSERT INTO applications(user_id, opportunity_id, status, applied_at) VALUES (?, ?, ?, ?) " +
                     "ON CONFLICT(user_id, opportunity_id) DO UPDATE SET status = excluded.status, applied_at = excluded.applied_at " +
                     "WHERE applications.status = 'SAVED' AND excluded.status = 'APPLIED'";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, opportunityId);
            ps.setString(3, status);
            ps.setString(4, LocalDate.now().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error saving application", e);
        }
    }

    public int countApplicationsForUser(int userId, String status) {
        String sql = "SELECT COUNT(*) FROM applications WHERE user_id = ? AND status = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, status);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting applications", e);
        }
    }

    public void saveScamCheck(ScamResult result) {
        String sql = "INSERT INTO scam_checks(user_id, input_text, risk_score, risk_level, reasons, checked_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, result.getUserId());
            ps.setString(2, result.getInputText());
            ps.setInt(3, result.getRiskScore());
            ps.setString(4, result.getRiskLevel());
            ps.setString(5, String.join(" | ", result.getReasons()));
            ps.setString(6, LocalDateTime.now().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error saving scam check", e);
        }
    }

    public List<ScamResult> findRecentScamChecks(int userId) {
        List<ScamResult> list = new ArrayList<>();
        String sql = "SELECT * FROM scam_checks WHERE user_id = ? ORDER BY id DESC LIMIT 10";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ScamResult r = new ScamResult();
                    r.setId(rs.getInt("id"));
                    r.setUserId(rs.getInt("user_id"));
                    r.setInputText(rs.getString("input_text"));
                    r.setRiskScore(rs.getInt("risk_score"));
                    r.setRiskLevel(rs.getString("risk_level"));
                    String reasonsStr = rs.getString("reasons");
                    if (reasonsStr != null && !reasonsStr.isBlank()) {
                        for (String part : reasonsStr.split("\\s*\\|\\s*")) {
                            r.getReasons().add(part);
                        }
                    }
                    r.setCheckedAt(rs.getString("checked_at"));
                    list.add(r);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading scam checks", e);
        }
        return list;
    }

    public Map<String, Integer> countMostDemandedSkills() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT s.name, COUNT(*) AS cnt FROM opportunity_skills os " +
                     "JOIN skills s ON os.skill_id = s.id " +
                     "GROUP BY s.name ORDER BY cnt DESC LIMIT 8";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("name"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting demanded skills", e);
        }
        return map;
    }

    public Map<String, Integer> countOpportunityTypes() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT type, COUNT(*) AS cnt FROM opportunities GROUP BY type ORDER BY cnt DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("type"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting opportunity types", e);
        }
        return map;
    }

    public Map<String, Integer> countApplicationsOverTime() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT applied_at, COUNT(*) AS cnt FROM applications GROUP BY applied_at ORDER BY applied_at ASC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("applied_at"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting applications over time", e);
        }
        return map;
    }

    private void loadRequiredSkills(Connection conn, Opportunity opp) throws SQLException {
        String sql = "SELECT s.name FROM opportunity_skills os " +
                     "JOIN skills s ON os.skill_id = s.id WHERE os.opportunity_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, opp.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    opp.getRequiredSkills().add(rs.getString("name"));
                }
            }
        }
    }

    private Opportunity mapOpportunity(ResultSet rs) throws SQLException {
        Opportunity o = new Opportunity();
        o.setId(rs.getInt("id"));
        o.setTitle(rs.getString("title"));
        o.setOrganization(rs.getString("organization"));
        o.setType(rs.getString("type"));
        o.setDescription(rs.getString("description"));
        o.setHinglishSummary(rs.getString("hinglish_summary"));
        o.setEligibleBranches(rs.getString("eligible_branches"));
        o.setMinYear(rs.getInt("min_year"));
        o.setMaxYear(rs.getInt("max_year"));
        o.setDeadline(rs.getString("deadline"));
        o.setLocation(rs.getString("location"));
        o.setRemote(rs.getInt("is_remote") == 1);
        o.setFeeAmount(rs.getDouble("fee_amount"));
        o.setContactEmail(rs.getString("contact_email"));
        o.setSourceUrl(rs.getString("source_url"));
        o.setCreatedBy(rs.getInt("created_by"));
        try { o.setExternalId(rs.getString("external_id")); } catch (SQLException ignored) {}
        try { o.setSourceName(rs.getString("source_name")); } catch (SQLException ignored) {}
        try { o.setApplyUrl(rs.getString("apply_url")); } catch (SQLException ignored) {}
        try { o.setMode(rs.getString("mode")); } catch (SQLException ignored) {}
        try { o.setSalaryText(rs.getString("salary_text")); } catch (SQLException ignored) {}
        try { o.setPrizeText(rs.getString("prize_text")); } catch (SQLException ignored) {}
        try { o.setPostedAt(rs.getString("posted_at")); } catch (SQLException ignored) {}
        try { o.setExpMinYears(rs.getInt("exp_min_years")); } catch (SQLException ignored) {}
        try { o.setPosterImageUrl(rs.getString("poster_image_url")); } catch (SQLException ignored) {}
        try { o.setLogoImageUrl(rs.getString("logo_image_url")); } catch (SQLException ignored) {}
        try { o.setImageAttribution(rs.getString("image_attribution")); } catch (SQLException ignored) {}
        try { o.setLastFetchedAt(rs.getString("last_fetched_at")); } catch (SQLException ignored) {}
        try { o.setStatus(rs.getString("status")); } catch (SQLException ignored) {}
        try { o.setLive(rs.getInt("is_live") == 1); } catch (SQLException ignored) {}
        try { o.setAlsoFoundOn(rs.getString("also_found_on")); } catch (SQLException ignored) {}
        return o;
    }
}
