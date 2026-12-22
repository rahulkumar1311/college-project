package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.ImportBatch;
import com.rahul.jodaan.model.ImportedOpportunity;
import com.rahul.jodaan.model.ModelRunMetrics;
import com.rahul.jodaan.model.OpportunitySource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC repository for Opportunity Sources, Imported Opportunities, Import Batches, and ML Model Runs.
 */
public class SourceRepository {

    public List<OpportunitySource> findAllSources() {
        List<OpportunitySource> list = new ArrayList<>();
        String sql = "SELECT * FROM opportunity_sources ORDER BY id ASC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                OpportunitySource s = new OpportunitySource();
                s.setId(rs.getInt("id"));
                s.setName(rs.getString("name"));
                s.setCategory(rs.getString("category"));
                s.setBestFor(rs.getString("best_for"));
                s.setOfficialUrl(rs.getString("official_url"));
                s.setAccessMethod(rs.getString("access_method"));
                s.setTrustLevel(rs.getString("trust_level"));
                s.setTypicalTypes(rs.getString("typical_types"));
                s.setLastImportedAt(rs.getString("last_imported_at"));
                s.setImportedCount(rs.getInt("imported_count"));
                s.setNotes(rs.getString("notes"));
                list.add(s);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading opportunity sources", e);
        }
        return list;
    }

    public OpportunitySource findSourceById(int id) {
        String sql = "SELECT * FROM opportunity_sources WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    OpportunitySource s = new OpportunitySource();
                    s.setId(rs.getInt("id"));
                    s.setName(rs.getString("name"));
                    s.setCategory(rs.getString("category"));
                    s.setBestFor(rs.getString("best_for"));
                    s.setOfficialUrl(rs.getString("official_url"));
                    s.setAccessMethod(rs.getString("access_method"));
                    s.setTrustLevel(rs.getString("trust_level"));
                    s.setTypicalTypes(rs.getString("typical_types"));
                    s.setLastImportedAt(rs.getString("last_imported_at"));
                    s.setImportedCount(rs.getInt("imported_count"));
                    s.setNotes(rs.getString("notes"));
                    return s;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding opportunity source", e);
        }
        return null;
    }

    public List<ImportedOpportunity> findAllImportedOpportunities() {
        List<ImportedOpportunity> list = new ArrayList<>();
        String sql = "SELECT io.*, os.name AS source_name, os.trust_level AS source_trust " +
                     "FROM imported_opportunities io " +
                     "JOIN opportunity_sources os ON io.source_id = os.id " +
                     "ORDER BY io.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapImported(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading imported opportunities", e);
        }
        return list;
    }

    public List<ImportedOpportunity> findByDuplicateGroup(String dupGroupId) {
        List<ImportedOpportunity> list = new ArrayList<>();
        String sql = "SELECT io.*, os.name AS source_name, os.trust_level AS source_trust " +
                     "FROM imported_opportunities io " +
                     "JOIN opportunity_sources os ON io.source_id = os.id " +
                     "WHERE io.duplicate_group_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dupGroupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapImported(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding duplicate group", e);
        }
        return list;
    }

    public void insertImportedOpportunity(ImportedOpportunity opp) {
        String sql = "INSERT INTO imported_opportunities(source_id, external_id, title, organization, type, description, " +
                     "skills, eligible_branches, min_year, max_year, location, is_remote, stipend_amount, fee_amount, " +
                     "deadline, posted_date, applicants_count, source_url, imported_at, duplicate_group_id, is_primary, also_found_on) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, opp.getSourceId());
            ps.setString(2, opp.getExternalId());
            ps.setString(3, opp.getTitle());
            ps.setString(4, opp.getOrganization());
            ps.setString(5, opp.getType());
            ps.setString(6, opp.getDescription());
            ps.setString(7, opp.getSkills());
            ps.setString(8, opp.getEligibleBranches());
            ps.setInt(9, opp.getMinYear());
            ps.setInt(10, opp.getMaxYear());
            ps.setString(11, opp.getLocation());
            ps.setInt(12, opp.isRemote() ? 1 : 0);
            ps.setDouble(13, opp.getStipendAmount());
            ps.setDouble(14, opp.getFeeAmount());
            ps.setString(15, opp.getDeadline());
            ps.setString(16, opp.getPostedDate());
            ps.setInt(17, opp.getApplicantsCount());
            ps.setString(18, opp.getSourceUrl());
            ps.setString(19, opp.getImportedAt());
            ps.setString(20, opp.getDuplicateGroupId());
            ps.setInt(21, opp.isPrimary() ? 1 : 0);
            ps.setString(22, opp.getAlsoFoundOn());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error inserting imported opportunity", e);
        }
    }

    public void updateDuplicateGroupMetadata(String dupGroupId, int primaryId, String alsoFoundOn) {
        String resetSql = "UPDATE imported_opportunities SET is_primary = CASE WHEN id = ? THEN 1 ELSE 0 END, also_found_on = ? " +
                          "WHERE duplicate_group_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(resetSql)) {
            ps.setInt(1, primaryId);
            ps.setString(2, alsoFoundOn);
            ps.setString(3, dupGroupId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating duplicate group", e);
        }
    }

    public void saveImportBatch(ImportBatch batch) {
        String sql = "INSERT INTO opportunity_import_batches(source_id, file_name, format, total_rows, imported_rows, " +
                     "duplicate_rows, rejected_rows, error_summary, imported_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, batch.getSourceId());
            ps.setString(2, batch.getFileName());
            ps.setString(3, batch.getFormat());
            ps.setInt(4, batch.getTotalRows());
            ps.setInt(5, batch.getImportedRows());
            ps.setInt(6, batch.getDuplicateRows());
            ps.setInt(7, batch.getRejectedRows());
            ps.setString(8, batch.getErrorSummary());
            ps.setString(9, batch.getImportedAt());
            ps.executeUpdate();

            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE opportunity_sources SET last_imported_at = ?, imported_count = imported_count + ? WHERE id = ?")) {
                upd.setString(1, LocalDate.now().toString());
                upd.setInt(2, batch.getImportedRows());
                upd.setInt(3, batch.getSourceId());
                upd.executeUpdate();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error saving import batch", e);
        }
    }

    public List<ImportBatch> findRecentBatches() {
        List<ImportBatch> list = new ArrayList<>();
        String sql = "SELECT b.*, s.name AS source_name FROM opportunity_import_batches b " +
                     "JOIN opportunity_sources s ON b.source_id = s.id ORDER BY b.id DESC LIMIT 10";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ImportBatch b = new ImportBatch();
                b.setId(rs.getInt("id"));
                b.setSourceId(rs.getInt("source_id"));
                b.setSourceName(rs.getString("source_name"));
                b.setFileName(rs.getString("file_name"));
                b.setFormat(rs.getString("format"));
                b.setTotalRows(rs.getInt("total_rows"));
                b.setImportedRows(rs.getInt("imported_rows"));
                b.setDuplicateRows(rs.getInt("duplicate_rows"));
                b.setRejectedRows(rs.getInt("rejected_rows"));
                b.setErrorSummary(rs.getString("error_summary"));
                b.setImportedAt(rs.getString("imported_at"));
                list.add(b);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading import batches", e);
        }
        return list;
    }

    public void saveModelRun(ModelRunMetrics metrics) {
        String sql = "INSERT INTO ml_model_runs(model_name, model_version, dataset_source, dataset_size, train_size, " +
                     "test_size, macro_f1, accuracy, metrics_json, confusion_matrix, feature_importances, run_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, metrics.getModelName());
            ps.setString(2, metrics.getModelVersion());
            ps.setString(3, metrics.getDatasetSource());
            ps.setInt(4, metrics.getDatasetSize());
            ps.setInt(5, metrics.getTrainSize());
            ps.setInt(6, metrics.getTestSize());
            ps.setDouble(7, metrics.getMacroF1());
            ps.setDouble(8, metrics.getAccuracy());
            ps.setString(9, formatPerClass(metrics));
            ps.setString(10, formatMatrix(metrics.getConfusionMatrix()));
            ps.setString(11, formatImportances(metrics.getFeatureImportances()));
            ps.setString(12, metrics.getRunAt());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error saving ML model run", e);
        }
    }

    public Map<String, Integer> countImportedBySource() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT os.name, COUNT(io.id) AS cnt " +
                     "FROM opportunity_sources os " +
                     "LEFT JOIN imported_opportunities io ON os.id = io.source_id " +
                     "GROUP BY os.name HAVING cnt > 0 ORDER BY cnt DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("name"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting by source", e);
        }
        return map;
    }

    public int countDuplicateSnapshots() {
        String sql = "SELECT COUNT(*) FROM imported_opportunities WHERE is_primary = 0";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            return 0;
        }
    }

    private String formatPerClass(ModelRunMetrics m) {
        StringBuilder sb = new StringBuilder();
        m.getPerClassMetrics().forEach((k, v) ->
                sb.append(k).append(":").append(String.format("%.3f/%.3f/%.3f", v[0], v[1], v[2])).append(";"));
        return sb.toString();
    }

    private String formatMatrix(int[][] cm) {
        StringBuilder sb = new StringBuilder();
        for (int[] row : cm) {
            sb.append(row[0]).append(",").append(row[1]).append(",").append(row[2]).append(";");
        }
        return sb.toString();
    }

    private String formatImportances(Map<String, Double> imp) {
        StringBuilder sb = new StringBuilder();
        imp.forEach((k, v) -> sb.append(k).append("=").append(String.format("%.4f", v)).append(";"));
        return sb.toString();
    }

    private ImportedOpportunity mapImported(ResultSet rs) throws SQLException {
        ImportedOpportunity o = new ImportedOpportunity();
        o.setId(rs.getInt("id"));
        o.setSourceId(rs.getInt("source_id"));
        o.setSourceName(rs.getString("source_name"));
        o.setSourceTrustLevel(rs.getString("source_trust"));
        o.setExternalId(rs.getString("external_id"));
        o.setTitle(rs.getString("title"));
        o.setOrganization(rs.getString("organization"));
        o.setType(rs.getString("type"));
        o.setDescription(rs.getString("description"));
        o.setSkills(rs.getString("skills"));
        o.setEligibleBranches(rs.getString("eligible_branches"));
        o.setMinYear(rs.getInt("min_year"));
        o.setMaxYear(rs.getInt("max_year"));
        o.setLocation(rs.getString("location"));
        o.setRemote(rs.getInt("is_remote") == 1);
        o.setStipendAmount(rs.getDouble("stipend_amount"));
        o.setFeeAmount(rs.getDouble("fee_amount"));
        o.setDeadline(rs.getString("deadline"));
        o.setPostedDate(rs.getString("posted_date"));
        o.setApplicantsCount(rs.getInt("applicants_count"));
        o.setSourceUrl(rs.getString("source_url"));
        o.setImportedAt(rs.getString("imported_at"));
        o.setDuplicateGroupId(rs.getString("duplicate_group_id"));
        o.setPrimary(rs.getInt("is_primary") == 1);
        o.setAlsoFoundOn(rs.getString("also_found_on"));
        return o;
    }
}
