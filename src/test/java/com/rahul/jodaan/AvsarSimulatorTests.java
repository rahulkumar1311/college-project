package com.rahul.jodaan;

import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.service.AvsarSimulatorService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class AvsarSimulatorTests {

    private Opportunity opp(String title, String... skills) {
        Opportunity o = new Opportunity();
        o.setTitle(title);
        o.getRequiredSkills().addAll(List.of(skills));
        return o;
    }

    @Test
    void testSkillGainsAndBestCombinationAvoidDoubleCounting() {
        AvsarSimulatorService sim = new AvsarSimulatorService();
        List<Opportunity> opps = List.of(
                opp("Java Backend Intern", "Java", "Spring Boot"), // already matched via Java
                opp("SQL Data Intern", "SQL"),                      // unlocked by SQL
                opp("Full-Stack SQL+React", "SQL", "React"),        // unlocked by SQL OR React (must not double count)
                opp("React Frontend Intern", "React"),              // unlocked by React
                opp("Python AI Intern", "Python"),                  // unlocked by Python
                opp("SQL Analytics", "SQL")                         // unlocked by SQL
        );

        var result = sim.simulate(List.of("Java", "HTML"), Set.of("java", "html"), opps, 30);

        assertEquals(1, result.currentMatches());
        assertEquals(6, result.totalOpportunities());
        assertFalse(result.skillGains().isEmpty());
        assertEquals("SQL", result.skillGains().getFirst().skill());
        assertEquals(3, result.skillGains().getFirst().additionalMatches());

        var best = result.bestCombination();
        assertNotNull(best);
        assertEquals(1, best.beforeMatches());
        assertEquals(5, best.afterMatches()); // SQL (3) + React (1 non-overlapping) = +4
        assertEquals(4, best.additionalMatches());
        assertTrue(best.label().contains("SQL") && best.label().contains("React"));
    }

    @Test
    void testBuildLearningPlanIncludesTargetDaysAndSkills() {
        AvsarSimulatorService sim = new AvsarSimulatorService();
        List<Opportunity> opps = List.of(
                opp("SQL Role", "SQL"),
                opp("React Role", "React")
        );
        var result = sim.simulate(List.of("Java"), Set.of("java"), opps, 60);
        String plan = sim.buildLearningPlan(result);

        assertTrue(plan.contains("60-Day Learning Plan"));
        assertTrue(plan.contains("SQL"));
        assertTrue(plan.contains("React"));
        assertTrue(plan.contains("Days 1-20"));
    }

    @Test
    void testAllMatchedReturnsNullBestCombination() {
        AvsarSimulatorService sim = new AvsarSimulatorService();
        List<Opportunity> opps = List.of(opp("Java Role", "Java"));
        var result = sim.simulate(List.of("Java"), Set.of("java"), opps, 30);

        assertEquals(1, result.currentMatches());
        assertTrue(result.skillGains().isEmpty());
        assertNull(result.bestCombination());
    }
}
