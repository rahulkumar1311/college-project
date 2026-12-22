package com.rahul.jodaan.service;

import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ResourceRequest;
import com.rahul.jodaan.repository.ResourceRepository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Business logic for Inter-College Resource Exchange and approval workflow.
 */
public class ResourceService {

    private final ResourceRepository resourceRepository = new ResourceRepository();

    public List<ResourceItem> getResources(String categoryFilter, String collegeFilter) {
        return resourceRepository.findAllResources().stream()
                .filter(r -> categoryFilter == null || "All Categories".equals(categoryFilter)
                        || categoryFilter.equalsIgnoreCase(r.getCategory()))
                .filter(r -> collegeFilter == null || "All Colleges".equals(collegeFilter)
                        || collegeFilter.equalsIgnoreCase(r.getCollegeName()))
                .collect(Collectors.toList());
    }

    public int requestResource(int resourceId, int requesterId, String purpose, String requestedDate) {
        return resourceRepository.createRequest(resourceId, requesterId, purpose, requestedDate);
    }

    public List<ResourceRequest> getAllRequests() {
        return resourceRepository.findAllRequests();
    }

    public int countPendingRequests() {
        return (int) resourceRepository.findAllRequests().stream()
                .filter(r -> "PENDING".equalsIgnoreCase(r.getStatus()))
                .count();
    }

    public void approveRequest(int requestId) {
        resourceRepository.updateRequestStatus(requestId, "APPROVED");
    }

    public void rejectRequest(int requestId) {
        resourceRepository.updateRequestStatus(requestId, "REJECTED");
    }
}
