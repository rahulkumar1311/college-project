package com.rahul.jodaan;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ResourceRequest;
import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.ResourceRepository;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.MentorMatchingService;
import com.rahul.jodaan.service.NaiveBayesClassifier;
import com.rahul.jodaan.service.OpportunityMatchingService;
import com.rahul.jodaan.service.ResourceService;
import com.rahul.jodaan.service.ScamShieldService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 test suite covering matching, eligibility, deadlines, Scam Shield,
 * Naive Bayes, mentor ranking, resource workflow, and SQLite persistence.
 */
class JodaanTests {

    private static Path tempDb;

    @BeforeAll
    static void setupTestDb() throws Exception {
        tempDb = Files.createTempFile("jodaan_test_", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanupTestDb() throws Exception {
        Files.deleteIfExists(tempDb);
    }

    @Test
    void testDatabaseInsertAndFetch() {
        UserRepository userRepo = new UserRepository();
        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        assertNotNull(rahul, "Seeded user Rahul should exist");
        assertEquals("STUDENT", rahul.getRole());

        StudentProfile profile = userRepo.findProfileByUserId(rahul.getId());
        assertNotNull(profile);
        assertEquals("CSE", profile.getBranch());
        assertEquals(2, profile.getYear());
        assertTrue(profile.getHaveSkills().contains("Java"));
    }

    @Test
    void testOpportunityMatchScoreCalculation() {
        OpportunityMatchingService service = new OpportunityMatchingService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        List<MatchRecommendation> ranked = service.getRankedOpportunities(rahul, false);

        assertFalse(ranked.isEmpty());
        MatchRecommendation top = ranked.get(0);
        assertTrue(top.getMatchScore() >= 88 && top.getMatchScore() <= 96,
                "Top AI/Java internship should score between 88 and 96 for Rahul, got: " + top.getMatchScore());
        assertFalse(top.getReasons().isEmpty(), "Explainable match reasons must be populated");
    }

    @Test
    void testEligibilityChecking() {
        OpportunityMatchingService service = new OpportunityMatchingService();
        assertTrue(service.isBranchEligible("CSE", "CSE,IT"));
        assertTrue(service.isBranchEligible("ME", "ALL"));
        assertFalse(service.isBranchEligible("CE", "CSE,IT"));
    }

    @Test
    void testDeadlineSorting() {
        OpportunityMatchingService service = new OpportunityMatchingService();
        List<Opportunity> nearest = service.getNearestDeadlines(1, 5);
        assertTrue(nearest.size() >= 2);
        for (int i = 1; i < nearest.size(); i++) {
            LocalDate prev = LocalDate.parse(nearest.get(i - 1).getDeadline());
            LocalDate curr = LocalDate.parse(nearest.get(i).getDeadline());
            assertFalse(curr.isBefore(prev), "Deadlines should be sorted ascending");
        }
    }

    @Test
    void testScamRuleScoring() {
        ScamShieldService scamService = new ScamShieldService();
        ScamResult fakeResult = scamService.analyze(
                "Guaranteed MNC internship! Pay Rs 1,570 enrolment fee via UPI immediately or share OTP.",
                "", "1570", "hr.jobs@gmail.com", "45000");

        assertTrue(fakeResult.getRiskScore() >= 61, "Scam message should be High risk, got: " + fakeResult.getRiskScore());
        assertEquals("High", fakeResult.getRiskLevel());
        assertFalse(fakeResult.getReasons().isEmpty());

        ScamResult realResult = scamService.analyze(
                "6-week Java and GenAI summer internship at BharatTech Labs Patna with technical interview and zero fee.",
                "BharatTech Labs", "0", "careers@bharattechlabs.in", "12000");
        assertEquals("Low", realResult.getRiskLevel());
    }

    @Test
    void testNaiveBayesTrainingAndPredictionOnSampleData() {
        NaiveBayesClassifier nb = new NaiveBayesClassifier();
        List<NaiveBayesClassifier.Sample> samples = List.of(
                new NaiveBayesClassifier.Sample("paid java internship official portal technical interview", "REAL"),
                new NaiveBayesClassifier.Sample("summer research fellowship iit patna free application", "REAL"),
                new NaiveBayesClassifier.Sample("pay 1570 registration fee upi immediately guaranteed job", "FAKE"),
                new NaiveBayesClassifier.Sample("share bank otp security deposit urgent work from home", "FAKE")
        );
        nb.train(samples);

        double fakeProb = nb.predictFakeProbability("pay 1570 registration fee upi urgent");
        double realProb = nb.predictFakeProbability("paid java internship technical interview");

        assertTrue(fakeProb > 0.6, "Fake sample should get high fake probability: " + fakeProb);
        assertTrue(realProb < 0.4, "Real sample should get low fake probability: " + realProb);
    }

    @Test
    void testMentorRecommendationRanking() {
        MentorMatchingService mentorService = new MentorMatchingService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        List<MatchRecommendation> mentors = mentorService.recommendMentors(rahul);

        assertFalse(mentors.isEmpty());
        for (int i = 1; i < mentors.size(); i++) {
            assertTrue(mentors.get(i - 1).getMatchScore() >= mentors.get(i).getMatchScore(),
                    "Mentors must be ranked in descending score order");
        }
    }

    @Test
    void testResourceRequestStatusChange() {
        ResourceService resourceService = new ResourceService();
        List<ResourceItem> resources = resourceService.getResources("All Categories", "All Colleges");
        assertFalse(resources.isEmpty());

        int reqId = resourceService.requestResource(resources.get(0).getId(), 1, "JUnit test request", LocalDate.now().plusDays(4).toString());
        assertTrue(reqId > 0);

        resourceService.approveRequest(reqId);
        List<ResourceRequest> all = new ResourceRepository().findAllRequests();
        ResourceRequest updated = all.stream().filter(r -> r.getId() == reqId).findFirst().orElse(null);
        assertNotNull(updated);
        assertEquals("APPROVED", updated.getStatus());
    }
}
