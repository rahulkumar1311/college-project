package com.rahul.jodaan.service;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.MatchRequest;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.MatchRepository;
import com.rahul.jodaan.repository.UserRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Graph-based matching service connecting students, mentors, skills, and goals.
 */
public class MentorMatchingService {

    public static class GraphEdge {
        private final int targetUserId;
        private final String relationType; // MENTOR_MATCH or TEAMMATE_MATCH
        private final int weight;

        public GraphEdge(int targetUserId, String relationType, int weight) {
            this.targetUserId = targetUserId;
            this.relationType = relationType;
            this.weight = weight;
        }

        public int getTargetUserId() { return targetUserId; }
        public String getRelationType() { return relationType; }
        public int getWeight() { return weight; }
    }

    private final MatchRepository matchRepository = new MatchRepository();
    private final UserRepository userRepository = new UserRepository();

    // Adjacency list representing the Jodaan Mentor & Team Graph
    private final Map<Integer, List<GraphEdge>> adjacencyGraph = new HashMap<>();

    public List<MatchRecommendation> recommendMentors(StudentProfile student) {
        List<Mentor> mentors = matchRepository.findAllMentors();
        List<MatchRecommendation> recs = new ArrayList<>();
        if (student == null) return recs;

        List<GraphEdge> edges = adjacencyGraph.computeIfAbsent(student.getUserId(), k -> new ArrayList<>());
        edges.removeIf(e -> "MENTOR_MATCH".equals(e.getRelationType()));

        Set<String> studentInterests = new HashSet<>();
        for (String s : student.getHaveSkills()) studentInterests.add(s.toLowerCase(Locale.ROOT));
        for (String s : student.getNeedSkills()) studentInterests.add(s.toLowerCase(Locale.ROOT));

        for (Mentor m : mentors) {
            if (m.getUserId() == student.getUserId()) continue;

            int score = 0;
            List<String> reasons = new ArrayList<>();

            // 1. Expertise & skill overlap (up to 45)
            int overlap = 0;
            List<String> matchedSkills = new ArrayList<>();
            for (String ms : m.getSkills()) {
                if (studentInterests.contains(ms.toLowerCase(Locale.ROOT))) {
                    overlap++;
                    matchedSkills.add(ms);
                }
            }
            int skillPoints = Math.min(45, overlap * 15);
            score += skillPoints;
            if (!matchedSkills.isEmpty()) {
                reasons.add("Expertise match (" + skillPoints + "/45): " + String.join(", ", matchedSkills));
            }

            // 2. Goal alignment (up to 25)
            String goal = student.getGoal() == null ? "" : student.getGoal().toLowerCase(Locale.ROOT);
            String exp = m.getExpertise() == null ? "" : m.getExpertise().toLowerCase(Locale.ROOT);
            int goalPoints = 10;
            for (String word : goal.split("[\\s,/]+")) {
                if (word.length() >= 2 && exp.contains(word)) {
                    goalPoints = 25;
                    break;
                }
            }
            score += goalPoints;
            reasons.add("Goal alignment (" + goalPoints + "/25): " + m.getExpertise());

            // 3. Language & availability (up to 15)
            boolean speaksLanguage = m.getLanguage() != null && java.util.Arrays.stream(m.getLanguage().split(","))
                    .anyMatch(language -> language.strip().equalsIgnoreCase(student.getLanguage()));
            int langPoints = speaksLanguage ? 10 : 5;
            int slotPoints = m.getAvailableSlots() > 0 ? 5 : 0;
            score += langPoints + slotPoints;
            reasons.add("Language (" + m.getLanguage() + ") & " + m.getAvailableSlots() + " slots available");

            // 4. Rating (up to 15)
            int ratingPoints = (int) Math.round((m.getRating() / 5.0) * 15);
            score += ratingPoints;
            reasons.add(String.format("Mentor rating: %.1f/5.0 (%d yrs exp)", m.getRating(), m.getExperienceYears()));

            score = Math.min(100, score);
            edges.add(new GraphEdge(m.getUserId(), "MENTOR_MATCH", score));

            MatchRecommendation rec = new MatchRecommendation();
            rec.setTargetId(m.getUserId());
            rec.setTitle(m.getName());
            rec.setSubtitle(m.getCollegeName() + " • " + m.getExpertise());
            rec.setCategory("MENTOR");
            rec.setMatchScore(score);
            rec.setReasons(reasons);
            rec.setMentor(m);
            recs.add(rec);
        }

        recs.sort(Comparator.comparingInt(MatchRecommendation::getMatchScore).reversed());
        return recs;
    }

    public List<MatchRecommendation> recommendTeammates(StudentProfile student) {
        List<StudentProfile> peers = userRepository.findAllStudentProfiles();
        List<MatchRecommendation> recs = new ArrayList<>();
        if (student == null) return recs;

        List<GraphEdge> edges = adjacencyGraph.computeIfAbsent(student.getUserId(), k -> new ArrayList<>());
        edges.removeIf(e -> "TEAMMATE_MATCH".equals(e.getRelationType()));

        Set<String> myNeeds = toLowerSet(student.getNeedSkills());
        Set<String> myOffers = toLowerSet(student.getOfferSkills());
        if (myOffers.isEmpty()) myOffers = toLowerSet(student.getHaveSkills());

        for (StudentProfile peer : peers) {
            if (peer.getUserId() == student.getUserId()) continue;
            if ("PRIVATE".equalsIgnoreCase(peer.getPrivacyVisibility())) continue;
            if ("COLLEGE_ONLY".equalsIgnoreCase(peer.getPrivacyVisibility())
                    && peer.getCollegeId() != student.getCollegeId()) continue;

            Set<String> peerOffers = toLowerSet(peer.getOfferSkills());
            if (peerOffers.isEmpty()) peerOffers = toLowerSet(peer.getHaveSkills());
            Set<String> peerNeeds = toLowerSet(peer.getNeedSkills());

            int score = 20; // base inter-college synergy
            List<String> reasons = new ArrayList<>();

            // Complementary: peer offers what I need
            List<String> theyHelpMe = new ArrayList<>();
            for (String n : myNeeds) {
                if (peerOffers.contains(n)) theyHelpMe.add(n);
            }
            if (!theyHelpMe.isEmpty()) {
                int pts = Math.min(35, theyHelpMe.size() * 20);
                score += pts;
                reasons.add("Complementary match: Offers " + String.join(", ", theyHelpMe) + " that you need");
            }

            // Complementary: I offer what peer needs
            List<String> iHelpThem = new ArrayList<>();
            for (String pn : peerNeeds) {
                if (myOffers.contains(pn)) iHelpThem.add(pn);
            }
            if (!iHelpThem.isEmpty()) {
                int pts = Math.min(30, iHelpThem.size() * 15);
                score += pts;
                reasons.add("Mutual benefit: Needs " + String.join(", ", iHelpThem) + " that you have");
            }

            // Cross-college or same-goal bonus
            if (peer.getCollegeId() != student.getCollegeId()) {
                score += 8;
                reasons.add("Cross-college collaboration (" + peer.getCollegeName() + ")");
            }
            if (student.getLanguage() != null && student.getLanguage().equalsIgnoreCase(peer.getLanguage())) {
                score += 7;
                reasons.add("Shared language: " + peer.getLanguage());
            }

            if (reasons.isEmpty()) {
                reasons.add("Active " + peer.getBranch() + " Year " + peer.getYear() + " peer");
            }

            score = Math.min(100, score);
            edges.add(new GraphEdge(peer.getUserId(), "TEAMMATE_MATCH", score));

            MatchRecommendation rec = new MatchRecommendation();
            rec.setTargetId(peer.getUserId());
            rec.setTitle(peer.getUserName());
            rec.setSubtitle(peer.getBranch() + " Year " + peer.getYear() + " • " + peer.getCollegeName());
            rec.setCategory("TEAMMATE");
            rec.setMatchScore(score);
            rec.setReasons(reasons);
            rec.setTeammate(peer);
            recs.add(rec);
        }

        recs.sort(Comparator.comparingInt(MatchRecommendation::getMatchScore).reversed());
        return recs;
    }

    public Map<Integer, List<GraphEdge>> getAdjacencyGraph() {
        return adjacencyGraph;
    }

    public void sendMatchRequest(int senderId, int receiverId, String purpose, String message) {
        matchRepository.createMatchRequest(senderId, receiverId, purpose, message);
    }

    public List<MatchRequest> getRequestsForUser(int userId) {
        return matchRepository.findRequestsForUser(userId);
    }

    public void respondToRequest(int requestId, String status) {
        matchRepository.updateRequestStatus(requestId, status);
    }

    private Set<String> toLowerSet(List<String> items) {
        Set<String> set = new HashSet<>();
        if (items != null) {
            for (String s : items) {
                set.add(s.toLowerCase(Locale.ROOT).trim());
            }
        }
        return set;
    }
}
