package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.Achievement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for student proof portfolio achievements.
 */
public class AchievementRepository {

    public List<Achievement> findByUserId(int userId) {
        List<Achievement> list = new ArrayList<>();
        String sql = "SELECT a.*, u.name AS user_name, COALESCE(sp.branch, 'N/A') AS branch " +
                     "FROM achievements a " +
                     "JOIN users u ON a.user_id = u.id " +
                     "LEFT JOIN student_profiles sp ON u.id = sp.user_id " +
                     "WHERE a.user_id = ? ORDER BY a.achievement_date DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAchievement(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading user achievements", e);
        }
        return list;
    }

    public List<Achievement> findAll() {
        List<Achievement> list = new ArrayList<>();
        String sql = "SELECT a.*, u.name AS user_name, COALESCE(sp.branch, 'N/A') AS branch " +
                     "FROM achievements a " +
                     "JOIN users u ON a.user_id = u.id " +
                     "LEFT JOIN student_profiles sp ON u.id = sp.user_id " +
                     "ORDER BY a.achievement_date DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapAchievement(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading all achievements", e);
        }
        return list;
    }

    public void addAchievement(Achievement a) {
        String sql = "INSERT INTO achievements(user_id, title, type, organization, achievement_date, proof_url, verified) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, a.getUserId());
            ps.setString(2, a.getTitle());
            ps.setString(3, a.getType());
            ps.setString(4, a.getOrganization());
            ps.setString(5, a.getAchievementDate());
            ps.setString(6, a.getProofUrl());
            ps.setInt(7, a.isVerified() ? 1 : 0);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error adding achievement", e);
        }
    }

    public void toggleVerified(int achievementId, boolean verified) {
        String sql = "UPDATE achievements SET verified = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, verified ? 1 : 0);
            ps.setInt(2, achievementId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating achievement verification", e);
        }
    }

    private Achievement mapAchievement(ResultSet rs) throws SQLException {
        Achievement a = new Achievement();
        a.setId(rs.getInt("id"));
        a.setUserId(rs.getInt("user_id"));
        a.setUserName(rs.getString("user_name"));
        a.setBranch(rs.getString("branch"));
        a.setTitle(rs.getString("title"));
        a.setType(rs.getString("type"));
        a.setOrganization(rs.getString("organization"));
        a.setAchievementDate(rs.getString("achievement_date"));
        a.setProofUrl(rs.getString("proof_url"));
        a.setVerified(rs.getInt("verified") == 1);
        return a;
    }
}
