package com.rahul.jodaan;

import com.rahul.jodaan.connector.AdzunaConnector;
import com.rahul.jodaan.connector.ArbeitnowConnector;
import com.rahul.jodaan.connector.AshbyConnector;
import com.rahul.jodaan.connector.CodeforcesContestConnector;
import com.rahul.jodaan.connector.GreenhouseConnector;
import com.rahul.jodaan.connector.KaggleConnector;
import com.rahul.jodaan.connector.LeverConnector;
import com.rahul.jodaan.connector.OpportunitySourceConnector;
import com.rahul.jodaan.connector.RemotiveConnector;
import com.rahul.jodaan.connector.WeWorkRemotelyRssConnector;
import com.rahul.jodaan.model.AvsarRankPrediction;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunityEligibility;
import com.rahul.jodaan.model.SourceSyncRun;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.AvsarRankService;
import com.rahul.jodaan.service.EligibilityExtractor;
import com.rahul.jodaan.service.LiveOpportunitySyncService;
import com.rahul.jodaan.service.SourceAuthConfig;
import com.rahul.jodaan.util.HtmlSanitizer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LiveOpportunityEngineTests {

    private static Path tempDb;

    @BeforeAll
    static void setup() throws Exception {
        tempDb = Files.createTempFile("jodaan-live-test-", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanup() throws Exception {
        DatabaseManager.setJdbcUrl("jdbc:sqlite:data/jodaan.db");
        if (tempDb != null) Files.deleteIfExists(tempDb);
    }

    @Test
    void testRemotiveArbeitnowRssAndCodeforcesFixtureParsing() throws Exception {
        String remotiveJson = """
            {"jobs":[{"id":101,"title":"Java Backend Intern","company_name":"CloudCraft",
            "url":"https://remotive.com/jobs/101","candidate_required_location":"Worldwide",
            "salary":"$1500/mo","publication_date":"2026-12-01T10:00:00",
            "description":"<p>Looking for <b>Java</b> and <strong>Spring Boot</strong> intern.<script>alert(1)</script></p>"}]}
            """;
        List<Opportunity> rJobs = new RemotiveConnector().parseRawPayload(remotiveJson);
        assertEquals(1, rJobs.size());
        assertEquals("Internship", rJobs.get(0).getType());
        assertFalse(rJobs.get(0).getDescription().contains("<script>"));
        assertTrue(rJobs.get(0).getDescription().contains("Java"));

        String arbeitJson = """
            {"data":[{"slug":"ab-1","title":"Junior Python Engineer","company_name":"DataFlow",
            "url":"https://arbeitnow.com/jobs/ab-1","remote":true,"location":"Remote",
            "description":"<p>Python and SQL role for freshers.</p>"}]}
            """;
        List<Opportunity> aJobs = new ArbeitnowConnector().parseRawPayload(arbeitJson);
        assertEquals(1, aJobs.size());
        assertTrue(aJobs.get(0).isRemote());

        String rssXml = """
            <rss version="2.0"><channel><item>
            <title>Acme: React Frontend Intern</title>
            <link>https://weworkremotely.com/jobs/1</link>
            <guid>wwr-1</guid>
            <description><![CDATA[<p>React and TypeScript remote internship</p>]]></description>
            </item></channel></rss>
            """;
        List<Opportunity> rssJobs = new WeWorkRemotelyRssConnector().parseRawPayload(rssXml);
        assertEquals(1, rssJobs.size());
        assertEquals("Acme", rssJobs.get(0).getOrganization());
        assertEquals("Internship", rssJobs.get(0).getType());

        long futureSec = Instant.now().plusSeconds(86400 * 5L).getEpochSecond();
        String cfJson = "{\"status\":\"OK\",\"result\":[{\"id\":999,\"name\":\"Codeforces Round 1000\",\"phase\":\"BEFORE\",\"durationSeconds\":7200,\"startTimeSeconds\":" + futureSec + "}]}";
        List<Opportunity> cf = new CodeforcesContestConnector().parseRawPayload(cfJson);
        assertEquals(1, cf.size());
        assertEquals("Competition", cf.get(0).getType());
    }

    @Test
    void testGreenhouseLeverAshbyFixtureParsing() {
        String ghJson = """
            {"jobs":[{"id":55,"title":"Software Engineer Intern (Backend)","absolute_url":"https://boards.greenhouse.io/acme/55",
            "location":{"name":"Remote"},"content":"<p>B.Tech CSE 2027 batch, Java, SQL, CGPA 7.5.</p>"}]}
            """;
        List<Opportunity> gh = new GreenhouseConnector("Acme", "acme").parseRawPayload(ghJson);
        assertEquals(1, gh.size());
        assertEquals("Internship", gh.get(0).getType());

        String leverJson = """
            [{"id":"lv-1","text":"Junior Full Stack Developer","hostedUrl":"https://jobs.lever.co/beta/1",
            "categories":{"location":"Bengaluru"},"descriptionPlain":"React, Node.js and REST API."}]
            """;
        List<Opportunity> lv = new LeverConnector("Beta", "beta").parseRawPayload(leverJson);
        assertEquals(1, lv.size());

        String ashbyJson = """
            {"jobs":[{"id":"as-1","title":"AI/ML Engineer Intern","jobUrl":"https://jobs.ashbyhq.com/gamma/1",
            "location":"Remote","isRemote":true,"descriptionPlain":"Python, GenAI, PyTorch."}]}
            """;
        List<Opportunity> as = new AshbyConnector("Gamma", "gamma").parseRawPayload(ashbyJson);
        assertEquals(1, as.size());
        assertTrue(as.get(0).isRemote());
    }

    @Test
    void manualListingsRejectInvalidLinksAndDeadlines() {
        var sync = new LiveOpportunitySyncService(new SourceAuthConfig(Path.of("config/missing.properties")));
        var listing = new Opportunity();
        listing.setTitle("Internship");
        listing.setOrganization("Campus");
        listing.setSourceUrl("http-no-host");
        assertThrows(IllegalArgumentException.class, () -> sync.submitManualOrOrganizerListing(listing, true));
        listing.setSourceUrl("https://example.org/apply");
        listing.setDeadline("2025-02-31");
        assertThrows(IllegalArgumentException.class, () -> sync.submitManualOrOrganizerListing(listing, true));
        listing.setDeadline(LocalDate.now().minusDays(1).toString());
        assertThrows(IllegalArgumentException.class, () -> sync.submitManualOrOrganizerListing(listing, true));
    }

    @Test
    void testHtmlSanitization() {
        String cleaned = HtmlSanitizer.toPlainText("<div>Hello<script>evil()</script> &amp; <b>World</b></div>");
        assertEquals("Hello & World", cleaned);
    }

    @Test
    void testDeduplicationSameSourceAndCrossSourceAndExpiry() {
        LiveOpportunitySyncService sync = new LiveOpportunitySyncService(new SourceAuthConfig(Path.of("config/missing.properties")));

        Opportunity o1 = new Opportunity();
        o1.setExternalId("ext-1");
        o1.setSourceName("Remotive");
        o1.setSourceUrl("https://remotive.com/1");
        o1.setTitle("Software Engineer Intern Java Backend");
        o1.setOrganization("TechNova Labs");
        o1.setType("Internship");
        o1.setDescription("Java and Spring Boot internship.");
        o1.setDeadline(LocalDate.now().plusDays(10).toString());
        o1.setLive(true);

        Opportunity o2Same = new Opportunity();
        o2Same.setExternalId("ext-1");
        o2Same.setSourceName("Remotive");
        o2Same.setSourceUrl("https://remotive.com/1");
        o2Same.setTitle("Software Engineer Intern Java Backend");
        o2Same.setOrganization("TechNova Labs");
        o2Same.setType("Internship");
        o2Same.setDescription("Updated Java and Spring Boot internship.");
        o2Same.setDeadline(LocalDate.now().plusDays(10).toString());
        o2Same.setLive(true);

        Opportunity o3Cross = new Opportunity();
        o3Cross.setExternalId("arb-9");
        o3Cross.setSourceName("Arbeitnow");
        o3Cross.setSourceUrl("https://arbeitnow.com/9");
        o3Cross.setTitle("Software Engineer Intern Java Backend");
        o3Cross.setOrganization("TechNova Labs");
        o3Cross.setType("Internship");
        o3Cross.setDescription("Duplicate listing on Arbeitnow.");
        o3Cross.setDeadline(LocalDate.now().plusDays(10).toString());
        o3Cross.setLive(true);

        SourceSyncRun run = new SourceSyncRun();
        sync.ingestNormalizedOpportunities(List.of(o1, o2Same, o3Cross), "Test", run);
        assertEquals(1, run.getInsertedCount());
        assertEquals(1, run.getUpdatedCount());
        assertEquals(1, run.getDuplicateCount());

        // Expired opportunity deactivation
        Opportunity expired = new Opportunity();
        expired.setExternalId("exp-1");
        expired.setSourceName("Remotive");
        expired.setSourceUrl("https://remotive.com/exp-1");
        expired.setTitle("Old Expired Role");
        expired.setOrganization("OldCorp");
        expired.setType("Job");
        expired.setDeadline(LocalDate.now().minusDays(2).toString());
        expired.setLive(true);
        SourceSyncRun r2 = new SourceSyncRun();
        sync.ingestNormalizedOpportunities(List.of(expired), "Test", r2);
        assertEquals(1, r2.getInsertedCount());
        assertTrue(sync.getRepository().findAllActiveSummaries().stream()
                .anyMatch(o -> "Old Expired Role".equals(o.getTitle()) && "EXPIRED".equals(o.getStatus())));
    }

    @Test
    void testEligibilityExtractionUnknownAndEvaluation() {
        EligibilityExtractor ext = new EligibilityExtractor();

        Opportunity rich = new Opportunity();
        rich.setTitle("B.Tech CSE 2nd Year Java Internship 2027");
        rich.setDescription("Open for B.Tech CSE and IT 2nd year / 2027 batch. Minimum CGPA 7.5. Skills: Java, Spring Boot, SQL.");
        rich.setDeadline(LocalDate.now().plusDays(3).toString());

        OpportunityEligibility el = ext.extract(rich);
        assertTrue(el.getEligibleBranches().contains("CSE"));
        assertTrue(el.getGraduationYears().contains("2027"));
        assertEquals(7.5, el.getMinCgpa());
        assertTrue(el.getRequiredSkills().contains("Java"));
        assertFalse(el.getEvidenceList().isEmpty());

        // Unstated criteria must remain UNKNOWN
        Opportunity vague = new Opportunity();
        vague.setTitle("General Trainee Opportunity");
        vague.setDescription("Apply online on our portal.");
        OpportunityEligibility vagueEl = ext.extract(vague);
        assertEquals("UNKNOWN", vagueEl.getEligibleBranches());
        assertEquals("UNKNOWN", vagueEl.getDegree());

        StudentProfile rahul = new UserRepository().findProfileByUserId(1);
        assertEquals("UNKNOWN", ext.evaluateStudentEligibility(rahul, vagueEl, vague).status());

        // Branch mismatch -> NOT_ELIGIBLE
        Opportunity mechOnly = new Opportunity();
        mechOnly.setTitle("Mechanical Engineering Design Intern");
        mechOnly.setDescription("Only for Mechanical (ME) students.");
        OpportunityEligibility mechEl = ext.extract(mechOnly);
        assertEquals("NOT_ELIGIBLE", ext.evaluateStudentEligibility(rahul, mechEl, mechOnly).status());
    }

    @Test
    void testAvsarRankOverridesAndFeedback() {
        AvsarRankService svc = new AvsarRankService();
        StudentProfile rahul = new UserRepository().findProfileByUserId(1);

        Opportunity notEligOpp = new Opportunity();
        notEligOpp.setTitle("Mechanical Plant Engineer");
        notEligOpp.setOrganization("HeavyMech");
        notEligOpp.setType("Job");
        notEligOpp.setDescription("Only for Mechanical (ME) students with 4 years of experience.");
        notEligOpp.setDeadline(LocalDate.now().plusDays(10).toString());
        AvsarRankPrediction pred = svc.predict(rahul, notEligOpp);
        assertEquals(AvsarRankPrediction.SKIP, pred.getPriorityClass());

        // Feedback recording
        LiveOpportunitySyncService sync = new LiveOpportunitySyncService(new SourceAuthConfig(Path.of("config/missing.properties")));
        sync.getRepository().recordStudentFeedback(1, 1, "APPLY_CLICK", "APPLY_NOW");
    }

    @Test
    void testSourceFailureKeepsCacheAndMissingApiKeysDisableSafely() {
        SourceAuthConfig missing = new SourceAuthConfig(Path.of("config/nonexistent-live.properties"));
        AdzunaConnector adzuna = new AdzunaConnector(missing);
        KaggleConnector kaggle = new KaggleConnector(missing);
        assertFalse(adzuna.isConfigured());
        assertFalse(kaggle.isConfigured());

        LiveOpportunitySyncService sync = new LiveOpportunitySyncService(missing);
        SourceSyncRun skipped = sync.syncConnector(adzuna, true, 6);
        assertEquals("SKIPPED_UNCONFIGURED", skipped.getStatus());

        OpportunitySourceConnector failing = new OpportunitySourceConnector() {
            @Override public String sourceName() { return "BrokenFeed"; }
            @Override public String accessMethod() { return "PUBLIC_API"; }
            @Override public String rateLimitPolicy() { return "Test"; }
            @Override public String attributionText() { return "Test"; }
            @Override public boolean isConfigured() { return true; }
            @Override public List<Opportunity> fetchOpportunities() { throw new RuntimeException("Network timeout"); }
            @Override public List<Opportunity> parseRawPayload(String rawPayload) { return List.of(); }
        };
        SourceSyncRun failed = sync.syncConnector(failing, true, 6);
        assertEquals("FAILED", failed.getStatus());
        assertTrue(failed.getErrorMessage().contains("Network timeout"));
    }
}
