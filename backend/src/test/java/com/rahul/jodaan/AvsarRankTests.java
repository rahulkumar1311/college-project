package com.rahul.jodaan;

import com.rahul.jodaan.model.AvsarRankPrediction;
import com.rahul.jodaan.model.ImportBatch;
import com.rahul.jodaan.model.ImportedOpportunity;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunitySource;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.repository.SourceRepository;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.ApiKeySourceConnector;
import com.rahul.jodaan.service.AvsarRankFeatureExtractor;
import com.rahul.jodaan.service.AvsarRankService;
import com.rahul.jodaan.service.EligibilityExtractor;
import com.rahul.jodaan.service.ImageAssetService;
import com.rahul.jodaan.service.OpportunityImageService;
import com.rahul.jodaan.service.OpportunityImportService;
import com.rahul.jodaan.service.OpportunityMatchingService;
import com.rahul.jodaan.service.RandomForestClassifier;
import com.rahul.jodaan.service.ScamShieldService;
import com.rahul.jodaan.service.SourceAuthConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 tests for AvsarRank ML, Source Registry, CSV/JSON Import, and Deduplication.
 */
class AvsarRankTests {

    private static Path tempDb;

    @BeforeAll
    static void setupDb() throws Exception {
        tempDb = Files.createTempFile("jodaan_avsar_test_", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanupDb() throws Exception {
        Files.deleteIfExists(tempDb);
    }

    @Test
    void testSourceRegistrySeedData() {
        List<OpportunitySource> sources = new SourceRepository().findAllSources();
        assertEquals(23, sources.size(), "All 23 opportunity sources should be seeded");
    }

    @Test
    void testCsvImportValidation() throws Exception {
        Path csv = Files.createTempFile("test_import_", ".csv");
        String d = LocalDate.now().plusDays(5).toString();
        Files.writeString(csv,
                "title,organization,type,deadline,skills\n" +
                "Valid CSV Hack,Patna Tech,Hackathon," + d + ",Java\n" +
                ",Missing Title Org,Internship," + d + ",Java\n",
                StandardCharsets.UTF_8);

        OpportunityImportService service = new OpportunityImportService();
        ImportBatch batch = service.importFromCsv(csv, 1);
        assertEquals(2, batch.getTotalRows());
        assertEquals(1, batch.getImportedRows());
        assertEquals(1, batch.getRejectedRows());
        Files.deleteIfExists(csv);
    }

    @Test
    void testJsonImportValidation() throws Exception {
        Path json = Files.createTempFile("test_import_", ".json");
        String d = LocalDate.now().plusDays(7).toString();
        Files.writeString(json,
                "[" +
                "{\"title\":\"Valid JSON Intern\",\"organization\":\"Bihar Labs\",\"type\":\"Internship\",\"deadline\":\"" + d + "\"}," +
                "{\"title\":\"Bad Date Intern\",\"organization\":\"Bihar Labs\",\"type\":\"Internship\",\"deadline\":\"not-a-date\"}" +
                "]",
                StandardCharsets.UTF_8);

        OpportunityImportService service = new OpportunityImportService();
        ImportBatch batch = service.importFromJson(json, 2);
        assertEquals(2, batch.getTotalRows());
        assertEquals(1, batch.getImportedRows());
        assertEquals(1, batch.getRejectedRows());
        Files.deleteIfExists(json);
    }

    @Test
    void testDeduplicationLogic() throws Exception {
        String d = LocalDate.now().plusDays(9).toString();
        OpportunityImportService service = new OpportunityImportService();

        Path csv1 = Files.createTempFile("dup1_", ".csv");
        Files.writeString(csv1, "title,organization,type,deadline\nSmart Krishi Hack!,DST Bihar," + "Hackathon," + d + "\n", StandardCharsets.UTF_8);
        Path csv2 = Files.createTempFile("dup2_", ".csv");
        Files.writeString(csv2, "title,organization,type,deadline\nsmart krishi hack,DST Bihar," + "Hackathon," + d + "\n", StandardCharsets.UTF_8);

        // Source 8 = Internshala (Medium), Source 1 = Unstop (High)
        service.importFromCsv(csv1, 8);
        ImportBatch second = service.importFromCsv(csv2, 1);

        assertEquals(1, second.getDuplicateRows());
        String key = service.computeDuplicateGroupId("Smart Krishi Hack", "DST Bihar", d);
        List<ImportedOpportunity> group = new SourceRepository().findByDuplicateGroup(key);
        assertEquals(2, group.size());

        ImportedOpportunity primary = group.stream().filter(ImportedOpportunity::isPrimary).findFirst().orElse(null);
        assertNotNull(primary);
        assertEquals("Unstop", primary.getSourceName(), "Highest-trust source (Unstop) should be kept as primary");
        assertTrue(primary.getAlsoFoundOn().contains("Internshala"));

        Files.deleteIfExists(csv1);
        Files.deleteIfExists(csv2);
    }

    @Test
    void testFeatureExtraction() {
        AvsarRankFeatureExtractor extractor = new AvsarRankFeatureExtractor(
                new OpportunityMatchingService(), new ScamShieldService());
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        Opportunity opp = new OpportunityRepository().findAllForUser(1).get(0);

        double[] features = extractor.extract(rahul, opp, 0.95, 200, true);
        assertEquals(20, features.length);
        assertTrue(features[0] >= 0.0 && features[0] <= 1.0);
    }

    @Test
    void testRandomForestTrainingOnSampleData() {
        RandomForestClassifier rf = new RandomForestClassifier(10, 4, 1);
        List<double[]> X = List.of(
                new double[]{1.0, 0.0, 1.0},
                new double[]{0.9, 0.0, 1.0},
                new double[]{0.5, 1.0, 0.5},
                new double[]{0.1, 3.0, 0.0}
        );
        List<Integer> y = List.of(0, 0, 1, 2);
        rf.train(X, y, 42L);

        assertEquals(0, rf.predictClass(new double[]{0.95, 0.0, 1.0}));
        assertEquals(2, rf.predictClass(new double[]{0.05, 3.0, 0.0}));
    }

    @Test
    void guestPreviewDoesNotInheritTheFirstStudentsApplications() {
        OpportunityMatchingService service = new OpportunityMatchingService();
        var guest = service.getRankedOpportunities(null, false);
        assertFalse(guest.isEmpty());
        assertTrue(guest.stream().allMatch(rec -> "NONE".equals(rec.getOpportunity().getApplicationStatus())));
        assertTrue(service.getRankedOpportunities(1, null, false).stream()
                .anyMatch(rec -> "APPLIED".equals(rec.getOpportunity().getApplicationStatus())));
        assertThrows(IllegalArgumentException.class, () -> service.saveOpportunity(0, 1));
    }

    @Test
    void savingAgainCannotUndoAnApplication() {
        OpportunityMatchingService service = new OpportunityMatchingService();
        int id = service.getRankedOpportunities(1, null, false).stream()
                .filter(rec -> "APPLIED".equals(rec.getOpportunity().getApplicationStatus()))
                .findFirst().orElseThrow().getTargetId();
        service.saveOpportunity(1, id);
        assertEquals("APPLIED", service.getRankedOpportunities(1, null, false).stream()
                .filter(rec -> rec.getTargetId() == id).findFirst().orElseThrow().getOpportunity().getApplicationStatus());
    }

    @Test
    void batchRankingUsesDatesAndDoesNotRequireADistrict() {
        StudentProfile profile = new StudentProfile(1, "CSE", 2, "Developer", "English", null, "");
        OpportunityMatchingService service = new OpportunityMatchingService();
        var matches = service.getRankedOpportunities(profile, false);
        Opportunity first = matches.get(0).getOpportunity();
        first.setStatus("ACTIVE");
        first.setLocation("Mumbai");
        first.setRemote(false);
        first.setDeadline(LocalDate.now().toString());
        assertFalse(first.isClosed(), "A listing stays open through its deadline");
        first.setDeadline(LocalDate.now().minusDays(1).toString());
        assertTrue(first.isClosed());

        AvsarRankService ranker = new AvsarRankService();
        var predictions = ranker.predictAll(profile, matches);
        assertEquals(matches.size(), predictions.size());
        assertEquals(AvsarRankPrediction.SKIP, predictions.get(first.getId()).getPriorityClass());
        for (var rec : matches) {
            assertEquals(ranker.predict(profile, rec.getOpportunity()).getPriorityScore(),
                    predictions.get(rec.getTargetId()).getPriorityScore());
        }
    }

    @Test
    void eligibilityChecksWholeBranchesAndStructuredYearLimits() {
        var extractor = new EligibilityExtractor();
        var profile = new StudentProfile(1, "CE", 2, "", "English", null, "");
        Opportunity listing = new Opportunity();
        listing.setTitle("Engineering opportunity");
        listing.setEligibleBranches("ECE,ME");
        var eligibility = extractor.extract(listing);
        assertEquals("NOT_ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
        profile.setBranch("ECE");
        assertEquals("ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
        eligibility.setMinCgpa(7.5);
        assertEquals("PARTIALLY_ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
        profile.setCgpa(7.0);
        assertEquals("NOT_ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
        profile.setCgpa(7.5);
        assertEquals("ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
        listing.setMinYear(3);
        listing.setMaxYear(4);
        assertEquals("NOT_ELIGIBLE", extractor.evaluateStudentEligibility(profile, eligibility, listing).status());
    }

    @Test
    void wordsInsideOtherWordsDoNotBecomeBranchOrSkillRequirements() {
        Opportunity listing = new Opportunity();
        listing.setTitle("JavaScript for digital services");
        listing.setDescription("Recent graduates can try it. Pre-final year applicants welcome. CGPA 10.");
        var eligibility = new EligibilityExtractor().extract(listing);
        assertEquals("UNKNOWN", eligibility.getEligibleBranches());
        assertEquals("3rd", eligibility.getEligibleYears());
        assertEquals(10.0, eligibility.getMinCgpa());
        assertEquals(List.of("JavaScript"), listing.getRequiredSkills());
    }

    @Test
    void testPredictionReturnsValidClassAndScore() {
        AvsarRankService service = new AvsarRankService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        Opportunity opp = new OpportunityRepository().findAllForUser(1).get(0);

        AvsarRankPrediction pred = service.predict(rahul, opp);
        assertTrue(List.of("APPLY_NOW", "CONSIDER", "SKIP").contains(pred.getPriorityClass()));
        assertTrue(pred.getPriorityScore() >= 0 && pred.getPriorityScore() <= 100);
        assertFalse(pred.getReasons().isEmpty());
    }

    @Test
    void testScamRiskOverrideWarning() {
        AvsarRankService service = new AvsarRankService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);

        Opportunity scamOpp = new Opportunity();
        scamOpp.setTitle("Guaranteed Google Internship - Pay Rs 1570");
        scamOpp.setOrganization("FastTrack Hub");
        scamOpp.setType("Internship");
        scamOpp.setDescription("Pay Rs 1570 enrolment fee via UPI immediately and share OTP.");
        scamOpp.setEligibleBranches("ALL");
        scamOpp.setMinYear(1);
        scamOpp.setMaxYear(4);
        scamOpp.setDeadline(LocalDate.now().plusDays(3).toString());
        scamOpp.setFeeAmount(1570);
        scamOpp.setContactEmail("fasttrack@gmail.com");
        scamOpp.setRequiredSkills(List.of("Java"));

        AvsarRankPrediction pred = service.predict(rahul, scamOpp);
        assertTrue(pred.isScamOverride(), "High scam risk must trigger Scam Shield override");
        assertEquals(AvsarRankPrediction.SKIP, pred.getPriorityClass());
    }

    @Test
    void testAvsarRankSorting() {
        AvsarRankService service = new AvsarRankService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        List<Opportunity> all = new ArrayList<>(new OpportunityRepository().findAllForUser(1));
        all.sort((a, b) -> Integer.compare(
                service.predict(rahul, b).getPriorityScore(),
                service.predict(rahul, a).getPriorityScore()));

        for (int i = 1; i < all.size(); i++) {
            int prev = service.predict(rahul, all.get(i - 1)).getPriorityScore();
            int curr = service.predict(rahul, all.get(i)).getPriorityScore();
            assertTrue(prev >= curr, "AvsarRank sorting must be descending by priority score");
        }
    }

    @Test
    void testAll18PosterAssetsExistAndLoad() {
        List<String> expected = List.of(
                "hackathon-ai.png", "hackathon-campus.png",
                "internship-backend.png", "internship-genai.png", "internship-campus.png",
                "job-skyline.png", "job-startup.png",
                "scholarship-book.png", "scholarship-rise.png",
                "research-orbit.png", "competition-code.png",
                "mentor-network.png", "resource-library.png",
                "hero-genai.png", "hero-hackathon.png", "hero-internship.png",
                "hero-scholarship.png", "hero-mentor.png"
        );
        ImageAssetService imgService = new ImageAssetService();
        for (String name : expected) {
            Path p = Path.of("src/main/resources/com/rahul/jodaan/images/posters", name);
            assertTrue(Files.exists(p), "Poster PNG missing: " + name);
            javafx.scene.image.Image img = imgService.getPosterByName(name);
            assertNotNull(img, "Image failed to load: " + name);
            assertFalse(img.isError(), "Image has load error: " + name);
            assertTrue(img.getWidth() > 0 && img.getHeight() > 0, "Image has zero dimensions: " + name);
        }
    }

    @Test
    void testSourceAuthConfigMissingKeysDoNotCrash() {
        SourceAuthConfig cfg = new SourceAuthConfig(Path.of("config/nonexistent-source-api.properties"));
        assertNull(cfg.getKey("DEVPOST_API_KEY"));
        assertEquals("API key not configured", cfg.getConnectionStatus("Devpost", "API_KEY"));
        assertEquals("Import only", cfg.getConnectionStatus("Internshala", "CSV_IMPORT"));
        assertEquals("Link only", cfg.getConnectionStatus("LinkedIn Jobs", "MANUAL_LINK_ONLY"));
    }

    @Test
    void testApiKeySourceConnectorFallback() {
        SourceAuthConfig cfg = new SourceAuthConfig(Path.of("config/nonexistent-source-api.properties"));
        ApiKeySourceConnector connector = new ApiKeySourceConnector();
        OpportunitySource src = new OpportunitySource();
        src.setName("Devpost");
        src.setAccessMethod("API_KEY");
        assertFalse(connector.isAvailable(src, cfg));
        assertTrue(connector.getStatusMessage(src, cfg).contains("API key not configured"));
    }

    @Test
    void testPortraitPostersAndLogoTilesExistAndLoad() {
        OpportunityImageService svc = new OpportunityImageService();
        List<String> portraits = List.of(
                "poster-hackathon-ai.png", "poster-hackathon-campus.png",
                "poster-internship-genai.png", "poster-internship-backend.png",
                "poster-job-startup.png", "poster-scholarship.png",
                "poster-competition-quiz.png", "poster-research.png"
        );
        for (String name : portraits) {
            Path p = Path.of("src/main/resources/com/rahul/jodaan/images/posters", name);
            assertTrue(Files.exists(p), "Portrait poster missing: " + name);
            javafx.scene.image.Image img = svc.loadLocalOrFallback("/com/rahul/jodaan/images/posters/" + name, "Hackathon");
            assertNotNull(img);
            assertFalse(img.isError());
        }

        List<String> logos = List.of(
                "logo-tile-teal.png", "logo-tile-blue.png", "logo-tile-amber.png",
                "logo-tile-violet.png", "logo-tile-emerald.png", "logo-tile-coral.png"
        );
        for (String name : logos) {
            Path p = Path.of("src/main/resources/com/rahul/jodaan/images/logos", name);
            assertTrue(Files.exists(p), "Logo tile missing: " + name);
            javafx.scene.image.Image img = svc.loadLocalOrFallback("/com/rahul/jodaan/images/logos/" + name, "Internship");
            assertNotNull(img);
            assertFalse(img.isError());
        }
    }

    @Test
    void testRemoteImageFailureFallsBackSafely() throws Exception {
        OpportunityImageService svc = new OpportunityImageService();
        assertFalse(svc.isValidRemoteUrl("ftp://bad-host/img.png"));
        assertNull(svc.loadRemoteAsync("not-a-url", null).get());
        assertNull(svc.loadRemoteAsync("https://127.0.0.1:1/nonexistent.png", null).get());

        Opportunity opp = new Opportunity();
        opp.setOrganization("Bihar Tech Lab");
        opp.setType("Internship");
        assertEquals("BT", svc.computeInitials(opp));
        assertNotNull(svc.getPortraitPosterForOpportunity(opp));
    }

    @Test
    void testImportRejectsUnsafePathsAndInvalidImageUrls() {
        OpportunityImportService svc = new OpportunityImportService();
        assertTrue(svc.isValidHttpUrl("https://example.org/poster.png"));
        assertFalse(svc.isValidHttpUrl("javascript:alert(1)"));
        assertTrue(svc.isSafeRelativePath("posters/demo.png"));
        assertFalse(svc.isSafeRelativePath("../../etc/passwd"));
        assertFalse(svc.isSafeRelativePath("C:\\Windows\\System32\\a.png"));
    }
}
