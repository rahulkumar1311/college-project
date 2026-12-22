package com.rahul.jodaan;

import com.rahul.jodaan.model.LearningPlan;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.SimulationResult;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.AvsarSimulatorService;
import com.rahul.jodaan.service.LearningPlanService;
import com.rahul.jodaan.service.OpportunityMatchingService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive unit & SQLite persistence tests for the Avsar Simulator flagship feature.
 */
public class AvsarSimulatorTests {

    private static Path tempDb;

    @BeforeAll
    static void setupDb() throws Exception {
        tempDb = Files.createTempFile("jodaan-avsar-sim-test-", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanupDb() throws Exception {
        DatabaseManager.setJdbcUrl("jdbc:sqlite:data/jodaan.db");
        if (tempDb != null) Files.deleteIfExists(tempDb);
    }

    private StudentProfile rahulProfile() {
        StudentProfile p = new StudentProfile();
        p.setUserId(1);
        p.setBranch("CSE");
        p.setYear(2);
        p.setGoal("Backend internship");
        p.setDistrict("Jamui");
        p.getHaveSkills().add("Java");
        return p;
    }

    private Opportunity makeOpp(int id, String title, String org, String branches,
                                int minY, int maxY, String deadline, double fee, String... skills) {
        Opportunity o = new Opportunity();
        o.setId(id);
        o.setTitle(title);
        o.setOrganization(org);
        o.setType("Internship");
        o.setDescription("Legitimate engineering internship with technical interview.");
        o.setEligibleBranches(branches);
        o.setMinYear(minY);
        o.setMaxYear(maxY);
        o.setDeadline(deadline);
        o.setFeeAmount(fee);
        o.setLocation("Remote");
        o.setRemote(true);
        o.getRequiredSkills().addAll(List.of(skills));
        return o;
    }

    @Test
    void testDeterministicRahulScenario() {
        LocalDate target = LocalDate.now().plusDays(30);
        String futureDl = target.plusDays(10).toString();

        StudentProfile rahul = rahulProfile();
        List<Opportunity> opps = List.of(
                makeOpp(1, "Opportunity A", "OrgA", "CSE", 1, 4, futureDl, 0, "Java", "SQL"),
                makeOpp(2, "Opportunity B", "OrgB", "CSE", 1, 4, futureDl, 0, "Java", "SQL"),
                makeOpp(3, "Opportunity C", "OrgC", "CSE", 1, 4, futureDl, 0, "Java", "Git"),
                makeOpp(4, "Opportunity D", "OrgD", "CSE", 1, 4, futureDl, 0, "Java", "SQL", "Git")
        );

        AvsarSimulatorService sim = new AvsarSimulatorService();

        // SQL alone = 2 new skill matches (A, B)
        SimulationResult sqlOnly = sim.simulate(rahul, opps, List.of("SQL"), target, List.of(), List.of(), false);
        assertEquals(0, sqlOnly.getCurrentMatches());
        assertEquals(2, sqlOnly.getAdditionalMatches());
        assertEquals(1, sqlOnly.getPartialImprovements()); // D is partially improved

        // Git alone = 1 new skill match (C)
        SimulationResult gitOnly = sim.simulate(rahul, opps, List.of("Git"), target, List.of(), List.of(), false);
        assertEquals(0, gitOnly.getCurrentMatches());
        assertEquals(1, gitOnly.getAdditionalMatches());
        assertEquals(1, gitOnly.getPartialImprovements()); // D is partially improved

        // SQL + Git = 4 new skill matches (A, B, C, D) and combination-only benefit = 1 (D)
        SimulationResult both = sim.simulate(rahul, opps, List.of("SQL", "Git"), target, List.of(), List.of(), false);
        assertEquals(0, both.getCurrentMatches());
        assertEquals(4, both.getProjectedMatches());
        assertEquals(4, both.getAdditionalMatches());
        assertEquals(0, both.getPartialImprovements());
        assertFalse(both.getTopCombinations().isEmpty());
        var bestPair = both.getTopCombinations().getFirst();
        assertEquals(4, bestPair.getTotalNewMatches());
        assertEquals(1, bestPair.getCombinationOnlyGain());
        assertEquals(2, bestPair.getSingleGainFirst() == 2 ? bestPair.getSingleGainFirst() : bestPair.getSingleGainSecond());

        // Real student profile MUST still contain only Java
        assertEquals(List.of("Java"), rahul.getHaveSkills());
    }

    @Test
    void testDuplicateSkillsCaseInsensitiveAndDuplicateOpportunities() {
        String futureDl = LocalDate.now().plusDays(40).toString();
        StudentProfile rahul = rahulProfile();
        List<Opportunity> opps = List.of(
                makeOpp(1, "Backend Intern", "TechCorp", "CSE", 1, 4, futureDl, 0, "java", "sql", "SQL"),
                makeOpp(2, "Backend Intern", "TechCorp", "CSE", 1, 4, futureDl, 0, "Java", "SQL") // exact duplicate
        );

        AvsarSimulatorService sim = new AvsarSimulatorService();
        SimulationResult res = sim.simulate(rahul, opps, List.of("sql", "SQL"), LocalDate.now().plusDays(30), List.of(), List.of(), false);

        assertEquals(1, res.getTotalConsideredOpportunities());
        assertEquals(1, res.getSimulatedSkills().size());
        assertEquals(1, res.getAdditionalMatches());
    }

    @Test
    void testTargetDateExcludesEarlierDeadlinesAndFlagsUnknownDeadlines() {
        LocalDate target = LocalDate.now().plusDays(30);
        StudentProfile rahul = rahulProfile();
        List<Opportunity> opps = List.of(
                makeOpp(1, "Soon Closed", "OrgA", "CSE", 1, 4, LocalDate.now().plusDays(5).toString(), 0, "Java", "SQL"),
                makeOpp(2, "In Window", "OrgB", "CSE", 1, 4, target.plusDays(5).toString(), 0, "Java", "SQL"),
                makeOpp(3, "Unknown Deadline", "OrgC", "CSE", 1, 4, "", 0, "Java", "SQL")
        );

        AvsarSimulatorService sim = new AvsarSimulatorService();
        SimulationResult res = sim.simulate(rahul, opps, List.of("SQL"), target, List.of(), List.of(), false);

        assertEquals(1, res.getExcludedBeforeTargetCount());
        assertEquals(1, res.getUnknownDeadlineCount());
        assertEquals(2, res.getAdditionalMatches()); // In Window + Unknown
    }

    @Test
    void testBranchYearSafetyAndMissingRequirements() {
        String futureDl = LocalDate.now().plusDays(40).toString();
        StudentProfile rahul = rahulProfile();
        List<Opportunity> opps = List.of(
                makeOpp(1, "ME Only", "CoreOrg", "ME", 1, 4, futureDl, 0, "Java", "SQL"),
                makeOpp(2, "Final Year Only", "SrOrg", "CSE", 4, 4, futureDl, 0, "Java", "SQL"),
                makeOpp(3, "Paid Fee Trap", "BadOrg", "CSE", 1, 4, futureDl, 1500, "Java", "SQL"),
                makeOpp(4, "[SCAM DEMO] Fake", "ScamOrg", "CSE", 1, 4, futureDl, 0, "Java", "SQL"),
                makeOpp(5, "No Skills Listed", "OpenOrg", "CSE", 1, 4, futureDl, 0),
                makeOpp(6, "Valid Match", "GoodOrg", "CSE", 1, 4, futureDl, 0, "Java", "SQL")
        );

        AvsarSimulatorService sim = new AvsarSimulatorService();
        SimulationResult res = sim.simulate(rahul, opps, List.of("SQL"), LocalDate.now().plusDays(30), List.of(), List.of(), false);

        assertEquals(1, res.getAdditionalMatches());
        assertEquals("Valid Match", res.getNewlyMatchedOpportunities().getFirst().getOpportunity().getTitle());
    }

    @Test
    void testEmptyProfileAndMaxFiveSimulatedSkills() {
        String futureDl = LocalDate.now().plusDays(40).toString();
        StudentProfile empty = new StudentProfile();
        empty.setBranch("CSE");
        empty.setYear(2);
        List<Opportunity> opps = List.of(
                makeOpp(1, "Single SQL", "OrgA", "CSE", 1, 4, futureDl, 0, "SQL")
        );

        AvsarSimulatorService sim = new AvsarSimulatorService();
        SimulationResult res = sim.simulate(empty, opps,
                List.of("SQL", "React", "Python", "Git", "Docker", "Kubernetes"),
                LocalDate.now().plusDays(30), List.of(), List.of(), false);

        assertEquals(5, res.getSimulatedSkills().size()); // Capped at 5
        assertEquals(0, res.getCurrentMatches());
        assertEquals(1, res.getAdditionalMatches());
    }

    @Test
    void testExistingMatchScoringFormulaUnchanged() {
        OpportunityMatchingService matcher = new OpportunityMatchingService();
        StudentProfile rahul = rahulProfile();
        Opportunity o = makeOpp(1, "Java Backend", "GoodOrg", "CSE", 1, 4, LocalDate.now().plusDays(15).toString(), 0, "Java", "SQL");
        var rec = matcher.evaluateMatch(rahul, o);
        assertTrue(rec.getMatchScore() > 0 && rec.getMatchScore() <= 96);
        assertTrue(rec.isEligible());
        assertEquals(List.of("SQL"), rec.getMissingSkills());
    }

    @Test
    void testLearningPlanPersistenceAndStudentDataIsolation() {
        UserRepository users = new UserRepository();
        User rahul = users.findByEmail("rahul@gecjamui.ac.in");
        User ananya = users.findByEmail("ananya@bcebhagalpur.ac.in");
        assertNotNull(rahul);
        assertNotNull(ananya);

        LearningPlanService service = new LearningPlanService();
        int planId = service.createPlan(rahul.getId(), "SQL", LocalDate.now().plusDays(30), 2, "Demo test plan");
        assertTrue(planId > 0);

        List<LearningPlan> rahulPlans = service.getPlansForStudent(rahul.getId());
        assertTrue(rahulPlans.stream().anyMatch(p -> p.getId() == planId && "SQL".equals(p.getSkillName())));

        // Isolation: Ananya cannot see or delete Rahul's plan
        assertTrue(service.getPlansForStudent(ananya.getId()).stream().noneMatch(p -> p.getId() == planId));
        assertFalse(service.deletePlan(planId, ananya.getId()));

        // Pause, resume, complete milestones
        service.pausePlan(planId, rahul.getId());
        assertEquals("PAUSED", service.getPlansForStudent(rahul.getId()).stream()
                .filter(p -> p.getId() == planId).findFirst().orElseThrow().getStatus());
        service.resumePlan(planId, rahul.getId());

        LearningPlan created = service.getPlansForStudent(rahul.getId()).stream()
                .filter(p -> p.getId() == planId).findFirst().orElseThrow();
        boolean completed = false;
        for (var m : created.getMilestones()) {
            completed = service.toggleMilestone(planId, m.getId(), rahul.getId(), true);
        }
        assertTrue(completed);

        // Clean up test plan
        assertTrue(service.deletePlan(planId, rahul.getId()));
    }
}
