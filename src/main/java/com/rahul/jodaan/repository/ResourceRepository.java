package com.rahul.jodaan.repository;

import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ResourceRequest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for inter-college resources and resource requests.
 */
public class ResourceRepository {

    public List<ResourceItem> findAllResources() {
        List<ResourceItem> list = new ArrayList<>();
        String sql = "SELECT r.*, c.name AS college_name FROM resources r " +
                     "JOIN colleges c ON r.college_id = c.id ORDER BY r.id";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ResourceItem item = new ResourceItem();
                item.setId(rs.getInt("id"));
                item.setCollegeId(rs.getInt("college_id"));
                item.setCollegeName(rs.getString("college_name"));
                item.setTitle(rs.getString("title"));
                item.setCategory(rs.getString("category"));
                item.setDescription(rs.getString("description"));
                item.setQuantity(rs.getInt("quantity"));
                item.setAvailableFrom(rs.getString("available_from"));
                item.setAvailableTo(rs.getString("available_to"));
                item.setStatus(rs.getString("status"));
                list.add(item);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading resources", e);
        }
        return list;
    }

    public int createRequest(int resourceId, int requesterId, String purpose, String requestedDate) {
        String sql = "INSERT INTO resource_requests(resource_id, requester_id, purpose, requested_date, status, created_at) " +
                     "VALUES (?, ?, ?, ?, 'PENDING', ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, resourceId);
            ps.setInt(2, requesterId);
            ps.setString(3, purpose);
            ps.setString(4, requestedDate);
            ps.setString(5, LocalDate.now().toString());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error creating resource request", e);
        }
        return -1;
    }

    public List<ResourceRequest> findAllRequests() {
        List<ResourceRequest> list = new ArrayList<>();
        String sql = "SELECT rr.*, r.title AS resource_title, c.name AS college_name, u.name AS requester_name " +
                     "FROM resource_requests rr " +
                     "JOIN resources r ON rr.resource_id = r.id " +
                     "JOIN colleges c ON r.college_id = c.id " +
                     "JOIN users u ON rr.requester_id = u.id " +
                     "ORDER BY rr.id DESC";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ResourceRequest req = new ResourceRequest();
                req.setId(rs.getInt("id"));
                req.setResourceId(rs.getInt("resource_id"));
                req.setResourceTitle(rs.getString("resource_title"));
                req.setCollegeName(rs.getString("college_name"));
                req.setRequesterId(rs.getInt("requester_id"));
                req.setRequesterName(rs.getString("requester_name"));
                req.setPurpose(rs.getString("purpose"));
                req.setRequestedDate(rs.getString("requested_date"));
                req.setStatus(rs.getString("status"));
                req.setCreatedAt(rs.getString("created_at"));
                list.add(req);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading resource requests", e);
        }
        return list;
    }

    public void updateRequestStatus(int requestId, String status) {
        String sql = "UPDATE resource_requests SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, requestId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating resource request status", e);
        }
    }
}
