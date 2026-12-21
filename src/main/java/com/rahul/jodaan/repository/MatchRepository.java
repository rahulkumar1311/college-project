package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.MatchRequest;
import com.rahul.jodaan.model.Mentor;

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
 * Data access for mentors and mentor/teammate match requests.
 */
public class MatchRepository {

    public List<Mentor> findAllMentors() {
        // The dashboard and mentor directory must use the same approval, rating and price data.
        return new MentorBookingRepository().findAllRichMentors();
    }

    public void createMatchRequest(int senderId, int receiverId, String purpose, String message) {
        String sql = "INSERT INTO match_requests(sender_id, receiver_id, purpose, message, status, created_at) " +
                     "VALUES (?, ?, ?, ?, 'PENDING', ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, senderId);
            ps.setInt(2, receiverId);
            ps.setString(3, purpose);
            ps.setString(4, message);
            ps.setString(5, LocalDate.now().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error creating match request", e);
        }
    }

    public List<MatchRequest> findRequestsForUser(int userId) {
        List<MatchRequest> list = new ArrayList<>();
        String sql = "SELECT mr.*, s.name AS sender_name, r.name AS receiver_name " +
                     "FROM match_requests mr " +
                     "JOIN users s ON mr.sender_id = s.id " +
                     "JOIN users r ON mr.receiver_id = r.id " +
                     "WHERE mr.sender_id = ? OR mr.receiver_id = ? " +
                     "ORDER BY mr.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MatchRequest req = new MatchRequest();
                    req.setId(rs.getInt("id"));
                    req.setSenderId(rs.getInt("sender_id"));
                    req.setSenderName(rs.getString("sender_name"));
                    req.setReceiverId(rs.getInt("receiver_id"));
                    req.setReceiverName(rs.getString("receiver_name"));
                    req.setPurpose(rs.getString("purpose"));
                    req.setMessage(rs.getString("message"));
                    req.setStatus(rs.getString("status"));
                    req.setCreatedAt(rs.getString("created_at"));
                    list.add(req);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading match requests", e);
        }
        return list;
    }

    public void updateRequestStatus(int requestId, String status) {
        String sql = "UPDATE match_requests SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, requestId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating match request status", e);
        }
    }

    public Map<String, Integer> countStudentsNeedingGuidanceByBranch() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT sp.branch, COUNT(DISTINCT sp.user_id) AS cnt " +
                     "FROM student_profiles sp " +
                     "JOIN users u ON sp.user_id = u.id " +
                     "WHERE u.role = 'STUDENT' " +
                     "GROUP BY sp.branch ORDER BY cnt DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("branch"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting branch mentor demand", e);
        }
        return map;
    }

}
