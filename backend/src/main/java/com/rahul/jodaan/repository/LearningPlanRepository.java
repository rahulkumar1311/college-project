package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.LearningMilestone;
import com.rahul.jodaan.model.LearningPlan;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for persistent Avsar Simulator learning plans and milestones.
 * Enforces user_id ownership on every mutation and uses transactions for plan + milestone creation.
 */
public class LearningPlanRepository {

    public int createPlanWithMilestones(LearningPlan plan, List<LearningMilestone> milestones) {
        String now = LocalDateTime.now().toString();
        String insertPlanSql = """
                INSERT INTO learning_plans(user_id, skill_name, start_date, target_date, status,
                related_opportunities_count, notes, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String insertMilestoneSql = """
                INSERT INTO learning_milestones(plan_id, title, due_date, completed, sort_order)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(insertPlanSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, plan.getUserId());
                ps.setString(2, plan.getSkillName());
                ps.setString(3, plan.getStartDate());
                ps.setString(4, plan.getTargetDate());
                ps.setString(5, plan.getStatus() == null || plan.getStatus().isBlank() ? "ACTIVE" : plan.getStatus());
                ps.setInt(6, plan.getRelatedOpportunitiesCount());
                ps.setString(7, plan.getNotes() == null ? "" : plan.getNotes());
                ps.setString(8, now);
                ps.setString(9, now);
                ps.executeUpdate();

                int planId;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("Failed to retrieve learning plan id.");
                    planId = rs.getInt(1);
                }

                if (milestones != null && !milestones.isEmpty()) {
                    try (PreparedStatement ms = conn.prepareStatement(insertMilestoneSql)) {
                        int order = 1;
                        for (LearningMilestone m : milestones) {
                            ms.setInt(1, planId);
                            ms.setString(2, m.getTitle());
                            ms.setString(3, m.getDueDate());
                            ms.setInt(4, m.isCompleted() ? 1 : 0);
                            ms.setInt(5, order++);
                            ms.addBatch();
                        }
                        ms.executeBatch();
                    }
                }
                conn.commit();
                return planId;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error creating learning plan", e);
        }
    }

    public List<LearningPlan> findByUserId(int userId) {
        List<LearningPlan> plans = new ArrayList<>();
        String sql = "SELECT * FROM learning_plans WHERE user_id = ? ORDER BY id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LearningPlan plan = mapPlan(rs);
                    plan.setMilestones(findMilestonesByPlanId(conn, plan.getId()));
                    plans.add(plan);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading learning plans", e);
        }
        return plans;
    }

    public LearningPlan findByIdForUser(int planId, int userId) {
        String sql = "SELECT * FROM learning_plans WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, planId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LearningPlan plan = mapPlan(rs);
                    plan.setMilestones(findMilestonesByPlanId(conn, plan.getId()));
                    return plan;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading learning plan", e);
        }
        return null;
    }

    public void updatePlanStatus(int planId, int userId, String status) {
        String sql = "UPDATE learning_plans SET status = ?, updated_at = ? WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, LocalDateTime.now().toString());
            ps.setInt(3, planId);
            ps.setInt(4, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating learning plan status", e);
        }
    }

    public void updateMilestoneCompleted(int milestoneId, int userId, boolean completed) {
        String sql = """
                UPDATE learning_milestones
                SET completed = ?
                WHERE id = ? AND plan_id IN (SELECT id FROM learning_plans WHERE user_id = ?)
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, completed ? 1 : 0);
            ps.setInt(2, milestoneId);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating milestone status", e);
        }
    }

    public void updateMilestoneTitle(int milestoneId, int userId, String title) {
        String sql = """
                UPDATE learning_milestones
                SET title = ?
                WHERE id = ? AND plan_id IN (SELECT id FROM learning_plans WHERE user_id = ?)
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, title.trim());
            ps.setInt(2, milestoneId);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating milestone title", e);
        }
    }

    public void addMilestone(int planId, int userId, String title, String dueDate) {
        if (findByIdForUser(planId, userId) == null) {
            throw new SecurityException("Cannot modify a learning plan owned by another student.");
        }
        String sql = """
                INSERT INTO learning_milestones(plan_id, title, due_date, completed, sort_order)
                VALUES (?, ?, ?, 0, COALESCE((SELECT MAX(sort_order) + 1 FROM learning_milestones WHERE plan_id = ?), 1))
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, planId);
            ps.setString(2, title.trim());
            ps.setString(3, dueDate);
            ps.setInt(4, planId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error adding milestone", e);
        }
    }

    public boolean deletePlan(int planId, int userId) {
        String sql = "DELETE FROM learning_plans WHERE id = ? AND user_id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, planId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error deleting learning plan", e);
        }
    }

    private List<LearningMilestone> findMilestonesByPlanId(Connection conn, int planId) throws SQLException {
        List<LearningMilestone> list = new ArrayList<>();
        String sql = "SELECT * FROM learning_milestones WHERE plan_id = ? ORDER BY sort_order ASC, id ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, planId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new LearningMilestone(
                            rs.getInt("id"),
                            rs.getInt("plan_id"),
                            rs.getString("title"),
                            rs.getString("due_date"),
                            rs.getInt("completed") == 1,
                            rs.getInt("sort_order")
                    ));
                }
            }
        }
        return list;
    }

    private LearningPlan mapPlan(ResultSet rs) throws SQLException {
        LearningPlan p = new LearningPlan();
        p.setId(rs.getInt("id"));
        p.setUserId(rs.getInt("user_id"));
        p.setSkillName(rs.getString("skill_name"));
        p.setStartDate(rs.getString("start_date"));
        p.setTargetDate(rs.getString("target_date"));
        p.setStatus(rs.getString("status"));
        p.setRelatedOpportunitiesCount(rs.getInt("related_opportunities_count"));
        p.setNotes(rs.getString("notes"));
        p.setCreatedAt(rs.getString("created_at"));
        p.setUpdatedAt(rs.getString("updated_at"));
        return p;
    }
}
