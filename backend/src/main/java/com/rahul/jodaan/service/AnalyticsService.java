package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ResourceRequest;
import com.rahul.jodaan.repository.MatchRepository;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.repository.ResourceRepository;
import com.rahul.jodaan.util.DateFormatter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Provides data-driven analytics and Hinglish ecosystem gap insights for Admin Insights.
 */
public class AnalyticsService {

    private final OpportunityRepository opportunityRepository = new OpportunityRepository();
    private final MatchRepository matchRepository = new MatchRepository();
    private final ResourceRepository resourceRepository = new ResourceRepository();

    public Map<String, Integer> getMostDemandedSkills() {
        return opportunityRepository.countMostDemandedSkills();
    }

    public Map<String, Integer> getOpportunityTypesDistribution() {
        return opportunityRepository.countOpportunityTypes();
    }

    public Map<String, Integer> getMentorDemandByBranch() {
        return matchRepository.countStudentsNeedingGuidanceByBranch();
    }

    public Map<String, Integer> getApplicationsOverTime() {
        return opportunityRepository.countApplicationsOverTime();
    }

    public List<String> generateEcosystemGapInsights() {
        List<String> insights = new ArrayList<>();

        Map<String, Integer> branchDemand = getMentorDemandByBranch();
        if (!branchDemand.isEmpty()) {
            String topBranch = branchDemand.keySet().iterator().next();
            insights.add(topBranch + " students need the most internship and career guidance ("
                    + branchDemand.get(topBranch) + " active students).");
        }

        Map<String, Integer> skills = getMostDemandedSkills();
        if (!skills.isEmpty()) {
            String topSkill = skills.keySet().iterator().next();
            insights.add("'" + topSkill + "' is the most demanded skill (required in " + skills.get(topSkill)
                    + " opportunities), while UI Design and Cloud skills have lower student supply.");
        }

        List<Opportunity> allOpps = opportunityRepository.findAllForUser(1);
        long urgentCount = allOpps.stream()
                .filter(o -> !o.getTitle().contains("[SCAM DEMO]"))
                .filter(o -> {
                    long d = DateFormatter.daysUntil(o.getDeadline());
                    return d >= 0 && d <= 7;
                }).count();
        insights.add(urgentCount + " verified demo opportunities have deadlines within the next 7 days.");

        List<ResourceItem> resources = resourceRepository.findAllResources();
        List<ResourceRequest> requests = resourceRepository.findAllRequests();
        Set<Integer> requestedIds = requests.stream().map(ResourceRequest::getResourceId).collect(Collectors.toSet());
        long unusedCount = resources.stream().filter(r -> !requestedIds.contains(r.getId())).count();
        insights.add(unusedCount + " inter-college resources are currently unused — consider promoting sharing across campuses.");

        return insights;
    }
}
