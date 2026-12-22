package com.rahul.jodaan;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.AvsarRankService;
import com.rahul.jodaan.service.OpportunityImageService;
import com.rahul.jodaan.service.OpportunityMatchingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DemoOpportunityTests {
    private static final Set<String> CATEGORIES = Set.of("Internship", "Hackathon", "Competition", "Job",
            "Scholarship", "Govt Scheme", "Research", "Workshop");
    private final OpportunityRepository repository = new OpportunityRepository();
    private final String previousUrl = DatabaseManager.getJdbcUrl();

    @BeforeEach
    void setUp(@TempDir Path directory) {
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + directory.resolve("catalog.db"));
        DatabaseManager.initializeDatabase();
    }

    @AfterEach
    void restoreDatabase() {
        DatabaseManager.setJdbcUrl(previousUrl);
    }

    @Test
    void olderDemoDatabaseGetsDistinctOpenPicksWithoutChangingHistory() throws Exception {
        // Recreate the original demo catalog after its first 16 listings have closed.
        try (var db = DatabaseManager.getConnection(); var sql = db.createStatement()) {
            sql.executeUpdate("DELETE FROM opportunities WHERE id > 16");
            sql.executeUpdate("UPDATE opportunities SET deadline = '2000-01-01'");
        }
        DatabaseManager.initializeDatabase();
        var profile = new UserRepository().findProfileByUserId(1);
        var ranked = new OpportunityMatchingService().getRankedOpportunities(profile, false).stream()
                .filter(rec -> !rec.getOpportunity().isClosed()).toList();
        var predictions = new AvsarRankService().predictAll(profile, ranked);
        var picks = ranked.stream().filter(rec -> !predictions.get(rec.getTargetId()).isScamOverride())
                .map(MatchRecommendation::getOpportunity)
                .filter(opp -> !"NOT_ELIGIBLE".equals(opp.getEligibilityStatus())).toList();
        assertTrue(picks.stream().allMatch(opp -> !opp.isLive() && opp.getTitle().startsWith("[DEMO] ")));
        assertFullRows(picks);

        int savedId = picks.getFirst().getId();
        repository.saveOrUpdateApplication(1, savedId, "SAVED");
        DatabaseManager.initializeDatabase();
        var all = repository.findAllForUser(1);
        assertEquals(16 + ranked.size(), all.size());
        assertTrue(all.stream().anyMatch(opp -> opp.getId() == savedId && "SAVED".equals(opp.getApplicationStatus())));
        assertTrue(all.stream().anyMatch(opp -> opp.getId() == 6 && "APPLIED".equals(opp.getApplicationStatus())
                && "2000-01-01".equals(opp.getDeadline())));
    }

    @Test
    void freshAndResetDatabasesIncludeAllCategories() {
        assertFullRows(repository.findAllForUser(1));
        DatabaseManager.resetDemoData();
        assertFullRows(repository.findAllForUser(1));
    }

    @Test
    void everyCuratedOpportunityHasItsOwnBundledPhoto() {
        var images = new OpportunityImageService();
        var paths = new HashSet<String>();
        for (var opp : repository.findAllForUser(1)) {
            if (!opp.getTitle().startsWith("[DEMO]")) continue;
            String path = images.resolvePosterPath(opp, false, false);
            assertTrue(path.endsWith(".jpg") && paths.add(path), opp.getTitle());
            assertNotNull(getClass().getResource(path), path);
            assertEquals(path, images.resolvePosterPath(opp, true, false));
        }
        assertTrue(paths.size() >= 4 * CATEGORIES.size());
    }

    @Test
    void databaseWithOnlyLiveListingsGetsNoDemos() throws Exception {
        try (var db = DatabaseManager.getConnection(); var sql = db.createStatement()) {
            sql.executeUpdate("UPDATE opportunities SET is_live = 1, source_name = 'Campus feed'");
        }
        DatabaseManager.initializeDatabase();
        assertTrue(repository.findAllForUser(1).stream().allMatch(Opportunity::isLive));
    }

    private void assertFullRows(List<Opportunity> opportunities) {
        var titles = opportunities.stream().collect(Collectors.groupingBy(Opportunity::getType,
                Collectors.mapping(Opportunity::getTitle, Collectors.toSet())));
        for (String type : CATEGORIES) {
            assertTrue(titles.getOrDefault(type, Set.of()).size() >= 4, "Missing demo listings for " + type);
        }
    }
}
