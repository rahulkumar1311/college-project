package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.CompanyWatchlistItem;
import com.rahul.jodaan.model.EligibilityEvidence;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunityEligibility;
import com.rahul.jodaan.model.PermittedFeed;
import com.rahul.jodaan.model.SourceSyncRun;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for live opportunity persistence, deduplication links,
 * eligibility evidence, company ATS watchlist, permitted feeds, sync runs, and student feedback.
 */
public class LiveOpportunityRepository {

    public Integer findBySourceAndExternalId(String sourceName, String externalId) {
        if (sourceName == null || externalId == null || externalId.isBlank()) return null;
        String sql = "SELECT id FROM opportunities WHERE source_name = ? AND external_id = ? LIMIT 1";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, sourceName);
            ps.setString(2, externalId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<Opportunity> findAllActiveSummaries() {
        List<Opportunity> list = new ArrayList<>();
        String sql = "SELECT id, title, organization, type, description, deadline, location, is_remote, mode, " +
                "source_name, source_url, also_found_on, status, is_live FROM opportunities WHERE status != 'REMOVED'";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Opportunity o = new Opportunity();
                o.setId(rs.getInt("id"));
                o.setTitle(rs.getString("title"));
                o.setOrganization(rs.getString("organization"));
                o.setType(rs.getString("type"));
                o.setDescription(rs.getString("description"));
                o.setDeadline(rs.getString("deadline"));
                o.setLocation(rs.getString("location"));
                o.setRemote(rs.getInt("is_remote") == 1);
                o.setMode(rs.getString("mode"));
                o.setSourceName(rs.getString("source_name"));
                o.setSourceUrl(rs.getString("source_url"));
                o.setAlsoFoundOn(rs.getString("also_found_on"));
                o.setStatus(rs.getString("status"));
                o.setLive(rs.getInt("is_live") == 1);
                list.add(o);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public int insertLiveOpportunity(Opportunity o) {
        String now = LocalDateTime.now().withNano(0).toString();
        String sql = "INSERT INTO opportunities(title, organization, type, description, hinglish_summary, " +
                "eligible_branches, min_year, max_year, deadline, location, is_remote, fee_amount, contact_email, source_url, created_by, " +
                "external_id, source_name, apply_url, mode, salary_text, prize_text, posted_at, start_at, exp_min_years, " +
                "employment_type, poster_image_url, logo_image_url, image_attribution, raw_payload_hash, " +
                "first_seen_at, last_seen_at, last_fetched_at, status, is_live, also_found_on) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, o.getTitle());
            ps.setString(2, o.getOrganization());
            ps.setString(3, o.getType());
            ps.setString(4, o.getDescription() == null ? "" : o.getDescription());
            ps.setString(5, o.getHinglishSummary() == null ? o.getTitle() : o.getHinglishSummary());
            ps.setString(6, o.getEligibleBranches() == null ? "ALL" : o.getEligibleBranches());
            ps.setInt(7, Math.max(1, o.getMinYear()));
            ps.setInt(8, Math.max(1, o.getMaxYear()));
            ps.setString(9, o.getDeadline());
            ps.setString(10, o.getLocation() == null ? "Online" : o.getLocation());
            ps.setInt(11, o.isRemote() ? 1 : 0);
            ps.setDouble(12, o.getFeeAmount());
            ps.setString(13, o.getContactEmail());
            ps.setString(14, o.getSourceUrl());
            ps.setString(15, o.getExternalId());
            ps.setString(16, o.getSourceName());
            ps.setString(17, o.getApplyUrl() != null ? o.getApplyUrl() : o.getSourceUrl());
            ps.setString(18, o.getMode() != null ? o.getMode() : "UNKNOWN");
            ps.setString(19, o.getSalaryText());
            ps.setString(20, o.getPrizeText());
            ps.setString(21, o.getPostedAt());
            ps.setString(22, o.getStartAt());
            ps.setInt(23, o.getExpMinYears());
            ps.setString(24, o.getEmploymentType());
            ps.setString(25, o.getPosterImageUrl());
            ps.setString(26, o.getLogoImageUrl());
            ps.setString(27, o.getImageAttribution());
            ps.setString(28, o.getRawPayloadHash());
            ps.setString(29, now);
            ps.setString(30, now);
            ps.setString(31, now);
            ps.setString(32, o.getStatus() != null ? o.getStatus() : "ACTIVE");
            ps.setInt(33, o.isLive() ? 1 : 0);
            ps.setString(34, o.getSourceName());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                int id = rs.getInt(1);
                linkOpportunitySkills(conn, id, o.getRequiredSkills());
                return id;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed inserting live opportunity: " + e.getMessage(), e);
        }
    }

    public void updateLiveOpportunity(int id, Opportunity o) {
        String now = LocalDateTime.now().withNano(0).toString();
        String sql = "UPDATE opportunities SET title=?, description=?, deadline=?, location=?, is_remote=?, mode=?, " +
                "salary_text=?, prize_text=?, poster_image_url=COALESCE(?, poster_image_url), " +
                "logo_image_url=COALESCE(?, logo_image_url), last_seen_at=?, last_fetched_at=?, status='ACTIVE' WHERE id=?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, o.getTitle());
            ps.setString(2, o.getDescription() == null ? "" : o.getDescription());
            ps.setString(3, o.getDeadline());
            ps.setString(4, o.getLocation() == null ? "Online" : o.getLocation());
            ps.setInt(5, o.isRemote() ? 1 : 0);
            ps.setString(6, o.getMode());
            ps.setString(7, o.getSalaryText());
            ps.setString(8, o.getPrizeText());
            ps.setString(9, o.getPosterImageUrl());
            ps.setString(10, o.getLogoImageUrl());
            ps.setString(11, now);
            ps.setString(12, now);
            ps.setInt(13, id);
            ps.executeUpdate();
            linkOpportunitySkills(conn, id, o.getRequiredSkills());
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private void linkOpportunitySkills(Connection conn, int oppId, List<String> skills) throws SQLException {
        if (skills == null || skills.isEmpty()) return;
        for (String skill : skills) {
            if (skill == null || skill.isBlank()) continue;
            try (PreparedStatement insSk = conn.prepareStatement(
                    "INSERT OR IGNORE INTO skills(name, category) VALUES (?, 'Technical')")) {
                insSk.setString(1, skill.trim());
                insSk.executeUpdate();
            }
            try (PreparedStatement link = conn.prepareStatement(
                    "INSERT OR IGNORE INTO opportunity_skills(opportunity_id, skill_id, importance) " +
                    "SELECT ?, id, 'Required' FROM skills WHERE LOWER(name) = LOWER(?)")) {
                link.setInt(1, oppId);
                link.setString(2, skill.trim());
                link.executeUpdate();
            }
        }
    }

    public void addDuplicateSourceLink(int primaryOppId, String sourceName, String externalId, String sourceUrl, String attribution) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR IGNORE INTO opportunity_sources_link(primary_opportunity_id, source_name, external_id, source_url, attribution, linked_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setInt(1, primaryOppId);
                ps.setString(2, sourceName);
                ps.setString(3, externalId);
                ps.setString(4, sourceUrl);
                ps.setString(5, attribution);
                ps.setString(6, now);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE opportunities SET also_found_on = CASE WHEN also_found_on IS NULL OR also_found_on = '' THEN ? " +
                    "WHEN INSTR(also_found_on, ?) = 0 THEN also_found_on || ', ' || ? ELSE also_found_on END WHERE id = ?")) {
                ps.setString(1, sourceName);
                ps.setString(2, sourceName);
                ps.setString(3, sourceName);
                ps.setInt(4, primaryOppId);
                ps.executeUpdate();
            }
        } catch (SQLException ignored) {
        }
    }

    public int markExpiredOpportunities() {
        String today = LocalDate.now().toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE opportunities SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND deadline < ?")) {
            ps.setString(1, today);
            return ps.executeUpdate();
        } catch (SQLException e) {
            return 0;
        }
    }

    public void saveEligibility(OpportunityEligibility el) {
        try (Connection conn = DatabaseManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO opportunity_eligibility(opportunity_id, eligible_branches, eligible_years, graduation_years, degree, min_cgpa, " +
                    "required_skills, preferred_skills, experience_text, location_requirement, remote_eligibility, team_size, documents_required, fee_required, confidence_score, extraction_method, manual_override) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON CONFLICT(opportunity_id) DO UPDATE SET " +
                    "eligible_branches=CASE WHEN manual_override=1 THEN opportunity_eligibility.eligible_branches ELSE excluded.eligible_branches END, " +
                    "eligible_years=CASE WHEN manual_override=1 THEN opportunity_eligibility.eligible_years ELSE excluded.eligible_years END, " +
                    "min_cgpa=CASE WHEN manual_override=1 THEN opportunity_eligibility.min_cgpa ELSE excluded.min_cgpa END, " +
                    "required_skills=excluded.required_skills, confidence_score=excluded.confidence_score")) {
                ps.setInt(1, el.getOpportunityId());
                ps.setString(2, el.getEligibleBranches());
                ps.setString(3, el.getEligibleYears());
                ps.setString(4, el.getGraduationYears());
                ps.setString(5, el.getDegree());
                if (el.getMinCgpa() != null) ps.setDouble(6, el.getMinCgpa()); else ps.setNull(6, java.sql.Types.REAL);
                ps.setString(7, el.getRequiredSkills());
                ps.setString(8, el.getPreferredSkills());
                ps.setString(9, el.getExperienceText());
                ps.setString(10, el.getLocationRequirement());
                ps.setString(11, el.getRemoteEligibility());
                ps.setString(12, el.getTeamSize());
                ps.setString(13, el.getDocumentsRequired());
                ps.setString(14, el.getFeeRequired());
                ps.setDouble(15, el.getConfidenceScore());
                ps.setString(16, el.getExtractionMethod());
                ps.setInt(17, el.isManualOverride() ? 1 : 0);
                ps.executeUpdate();
            }

            if (el.getEvidenceList() != null && !el.getEvidenceList().isEmpty()) {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM eligibility_evidence WHERE opportunity_id = ?")) {
                    del.setInt(1, el.getOpportunityId());
                    del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO eligibility_evidence(opportunity_id, field_name, extracted_value, confidence, evidence_snippet, method) VALUES (?, ?, ?, ?, ?, ?)")) {
                    for (EligibilityEvidence ev : el.getEvidenceList()) {
                        ins.setInt(1, el.getOpportunityId());
                        ins.setString(2, ev.getFieldName());
                        ins.setString(3, ev.getExtractedValue());
                        ins.setDouble(4, ev.getConfidence());
                        ins.setString(5, ev.getEvidenceSnippet());
                        ins.setString(6, ev.getMethod());
                        ins.executeUpdate();
                    }
                }
            }
        } catch (SQLException ignored) {
        }
    }

    public void saveManualEligibilityOverride(int opportunityId, String branches, String years, String degree, Double minCgpa) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO opportunity_eligibility(opportunity_id, eligible_branches, eligible_years, degree, min_cgpa, confidence_score, extraction_method, manual_override) " +
                     "VALUES (?, ?, ?, ?, ?, 1.0, 'MANUAL', 1) " +
                     "ON CONFLICT(opportunity_id) DO UPDATE SET eligible_branches=excluded.eligible_branches, eligible_years=excluded.eligible_years, " +
                     "degree=excluded.degree, min_cgpa=excluded.min_cgpa, confidence_score=1.0, extraction_method='MANUAL', manual_override=1")) {
            ps.setInt(1, opportunityId);
            ps.setString(2, branches);
            ps.setString(3, years);
            ps.setString(4, degree);
            if (minCgpa != null) ps.setDouble(5, minCgpa); else ps.setNull(5, java.sql.Types.REAL);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public OpportunityEligibility findEligibilityForOpportunity(int opportunityId) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM opportunity_eligibility WHERE opportunity_id = ?")) {
            ps.setInt(1, opportunityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    OpportunityEligibility el = new OpportunityEligibility();
                    el.setOpportunityId(opportunityId);
                    el.setEligibleBranches(rs.getString("eligible_branches"));
                    el.setEligibleYears(rs.getString("eligible_years"));
                    el.setGraduationYears(rs.getString("graduation_years"));
                    el.setDegree(rs.getString("degree"));
                    double cgpa = rs.getDouble("min_cgpa");
                    el.setMinCgpa(rs.wasNull() ? null : cgpa);
                    el.setRequiredSkills(rs.getString("required_skills"));
                    el.setPreferredSkills(rs.getString("preferred_skills"));
                    el.setExperienceText(rs.getString("experience_text"));
                    el.setLocationRequirement(rs.getString("location_requirement"));
                    el.setRemoteEligibility(rs.getString("remote_eligibility"));
                    el.setTeamSize(rs.getString("team_size"));
                    el.setDocumentsRequired(rs.getString("documents_required"));
                    el.setFeeRequired(rs.getString("fee_required"));
                    el.setConfidenceScore(rs.getDouble("confidence_score"));
                    el.setExtractionMethod(rs.getString("extraction_method"));
                    el.setManualOverride(rs.getInt("manual_override") == 1);

                    try (PreparedStatement evPs = conn.prepareStatement("SELECT * FROM eligibility_evidence WHERE opportunity_id = ?")) {
                        evPs.setInt(1, opportunityId);
                        try (ResultSet evRs = evPs.executeQuery()) {
                            while (evRs.next()) {
                                el.getEvidenceList().add(new EligibilityEvidence(
                                        evRs.getString("field_name"), evRs.getString("extracted_value"),
                                        evRs.getDouble("confidence"), evRs.getString("evidence_snippet"), evRs.getString("method")));
                            }
                        }
                    }
                    return el;
                }
            }
        } catch (SQLException ignored) {
        }
        return null;
    }

    // =========================================================
    // SYNC RUNS, COMPANY WATCHLIST, PERMITTED FEEDS, FEEDBACK
    // =========================================================

    public void saveSyncRun(SourceSyncRun run) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO source_sync_runs(source_name, started_at, finished_at, fetched_count, inserted_count, updated_count, duplicate_count, expired_count, status, error_message) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, run.getSourceName());
            ps.setString(2, run.getStartedAt());
            ps.setString(3, run.getFinishedAt());
            ps.setInt(4, run.getFetchedCount());
            ps.setInt(5, run.getInsertedCount());
            ps.setInt(6, run.getUpdatedCount());
            ps.setInt(7, run.getDuplicateCount());
            ps.setInt(8, run.getExpiredCount());
            ps.setString(9, run.getStatus());
            ps.setString(10, run.getErrorMessage());
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public String getLastSuccessfulSyncTime(String sourceName) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT finished_at FROM source_sync_runs WHERE source_name = ? AND status = 'SUCCESS' ORDER BY id DESC LIMIT 1")) {
            ps.setString(1, sourceName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            return null;
        }
    }

    public List<SourceSyncRun> findRecentSyncRuns(int limit) {
        List<SourceSyncRun> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM source_sync_runs ORDER BY id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SourceSyncRun r = new SourceSyncRun();
                    r.setId(rs.getInt("id"));
                    r.setSourceName(rs.getString("source_name"));
                    r.setStartedAt(rs.getString("started_at"));
                    r.setFinishedAt(rs.getString("finished_at"));
                    r.setFetchedCount(rs.getInt("fetched_count"));
                    r.setInsertedCount(rs.getInt("inserted_count"));
                    r.setUpdatedCount(rs.getInt("updated_count"));
                    r.setDuplicateCount(rs.getInt("duplicate_count"));
                    r.setExpiredCount(rs.getInt("expired_count"));
                    r.setStatus(rs.getString("status"));
                    r.setErrorMessage(rs.getString("error_message"));
                    list.add(r);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public List<CompanyWatchlistItem> findActiveCompanyWatchlist() {
        List<CompanyWatchlistItem> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM company_watchlist WHERE is_active = 1 ORDER BY id DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                CompanyWatchlistItem c = new CompanyWatchlistItem();
                c.setId(rs.getInt("id"));
                c.setCompanyName(rs.getString("company_name"));
                c.setAtsType(rs.getString("ats_type"));
                c.setBoardToken(rs.getString("board_token"));
                c.setCareersUrl(rs.getString("careers_url"));
                c.setCategories(rs.getString("categories"));
                c.setLastSyncedAt(rs.getString("last_synced_at"));
                c.setActive(true);
                list.add(c);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void addCompanyWatchlist(String companyName, String atsType, String boardToken, String careersUrl, String categories) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT OR IGNORE INTO company_watchlist(company_name, ats_type, board_token, careers_url, categories, is_active) VALUES (?, ?, ?, ?, ?, 1)")) {
            ps.setString(1, companyName.trim());
            ps.setString(2, atsType.trim().toUpperCase());
            ps.setString(3, boardToken.trim());
            ps.setString(4, careersUrl.trim());
            ps.setString(5, categories);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<PermittedFeed> findActivePermittedFeeds() {
        List<PermittedFeed> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM permitted_feeds WHERE is_active = 1 ORDER BY id DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PermittedFeed f = new PermittedFeed();
                f.setId(rs.getInt("id"));
                f.setFeedName(rs.getString("feed_name"));
                f.setFeedUrl(rs.getString("feed_url"));
                f.setFeedFormat(rs.getString("feed_format"));
                f.setOwnerName(rs.getString("owner_name"));
                f.setPermissionNote(rs.getString("permission_note"));
                f.setAttribution(rs.getString("attribution"));
                f.setRefreshHours(rs.getInt("refresh_hours"));
                f.setLastSyncedAt(rs.getString("last_synced_at"));
                f.setActive(true);
                list.add(f);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }

    public void addPermittedFeed(PermittedFeed f) {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO permitted_feeds(feed_name, feed_url, feed_format, owner_name, permission_note, attribution, refresh_hours, is_active) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, 1)")) {
            ps.setString(1, f.getFeedName());
            ps.setString(2, f.getFeedUrl());
            ps.setString(3, f.getFeedFormat());
            ps.setString(4, f.getOwnerName());
            ps.setString(5, f.getPermissionNote());
            ps.setString(6, f.getAttribution());
            ps.setInt(7, Math.max(1, f.getRefreshHours()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void recordStudentFeedback(int studentId, int opportunityId, String action, String featureSnapshot) {
        String now = LocalDateTime.now().withNano(0).toString();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO student_opportunity_feedback(student_id, opportunity_id, action, feature_snapshot, created_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, studentId);
            ps.setInt(2, opportunityId);
            ps.setString(3, action);
            ps.setString(4, featureSnapshot);
            ps.setString(5, now);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public int countLiveOpportunities() {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM opportunities WHERE is_live = 1 AND status = 'ACTIVE'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            return 0;
        }
    }

    public String getLatestGlobalSyncTime() {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT finished_at FROM source_sync_runs WHERE status = 'SUCCESS' ORDER BY id DESC LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            return null;
        }
    }
}
