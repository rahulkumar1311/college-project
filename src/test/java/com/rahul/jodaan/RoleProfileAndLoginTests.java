package com.rahul.jodaan;

import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.DemoOtpService;
import com.rahul.jodaan.service.MentorBookingService;
import com.rahul.jodaan.service.MentorMatchingService;
import com.rahul.jodaan.service.RoleProfileService;
import com.rahul.jodaan.service.TrustGateService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class RoleProfileAndLoginTests {

    private static Path tempDb;

    @BeforeAll
    static void setup() throws Exception {
        tempDb = Files.createTempFile("jodaan-role-profile-test-", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanup() throws Exception {
        DatabaseManager.setJdbcUrl("jdbc:sqlite:data/jodaan.db");
        if (tempDb != null) Files.deleteIfExists(tempDb);
    }

    @Test
    void testRoleModeResolutionAndDualRoleSeniorMentor() {
        UserRepository userRepo = new UserRepository();
        RoleProfileService roleProfile = new RoleProfileService();

        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        assertNotNull(rahul);
        assertEquals(RoleProfileService.ProfileMode.STUDENT, roleProfile.resolveDefaultMode(rahul));
        assertFalse(roleProfile.isDualRoleSeniorMentor(rahul));

        User mentor = userRepo.findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        assertNotNull(mentor);
        assertEquals(RoleProfileService.ProfileMode.MENTOR, roleProfile.resolveDefaultMode(mentor));

        User admin = userRepo.findByEmail("admin@jodaan.bihar.edu");
        assertNotNull(admin);
        assertEquals(RoleProfileService.ProfileMode.ADMIN, roleProfile.resolveDefaultMode(admin));

        User rishabh = userRepo.findByEmail("rishabh.senior@gecjamui.ac.in");
        assertNotNull(rishabh);
        assertTrue(roleProfile.isDualRoleSeniorMentor(rishabh));
    }

    @Test
    void testLockedRosterFieldsCannotBeModifiedByStudent() {
        UserRepository userRepo = new UserRepository();
        RoleProfileService roleProfile = new RoleProfileService();

        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        StudentProfile profile = userRepo.findProfileByUserId(rahul.getId());
        assertNotNull(profile);

        assertThrows(SecurityException.class, () ->
                roleProfile.saveStudentAcademicAndDetails(rahul, profile, "99999999999", rahul.getCollegeName()));

        assertThrows(SecurityException.class, () ->
                roleProfile.saveStudentAcademicAndDetails(rahul, profile, rahul.getRegistrationNumber(), "Fake College"));
    }

    @Test
    void testAcademicValidationRejectsOutOfRangeValues() {
        UserRepository userRepo = new UserRepository();
        RoleProfileService roleProfile = new RoleProfileService();

        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        StudentProfile profile = userRepo.findProfileByUserId(rahul.getId());
        assertNotNull(profile);

        Double oldCgpa = profile.getCgpa();
        profile.setCgpa(11.2);
        assertThrows(IllegalArgumentException.class, () ->
                roleProfile.saveStudentAcademicAndDetails(rahul, profile, rahul.getRegistrationNumber(), rahul.getCollegeName()));
        profile.setCgpa(oldCgpa);

        Double old10 = profile.getPercentage10();
        profile.setPercentage10(105.0);
        assertThrows(IllegalArgumentException.class, () ->
                roleProfile.saveStudentAcademicAndDetails(rahul, profile, rahul.getRegistrationNumber(), rahul.getCollegeName()));
        profile.setPercentage10(old10);

        Integer oldGrad = profile.getGraduationYear();
        profile.setAdmissionYear(2024);
        profile.setGraduationYear(2022);
        assertThrows(IllegalArgumentException.class, () ->
                roleProfile.saveStudentAcademicAndDetails(rahul, profile, rahul.getRegistrationNumber(), rahul.getCollegeName()));
        profile.setGraduationYear(oldGrad);
    }

    @Test
    void mentorEditsRoundTripWithoutErasingEarlierChanges() {
        User mentor = new UserRepository().findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        MentorBookingService bookings = new MentorBookingService(new TrustGateService(new DemoOtpService()));
        RoleProfileService profiles = new RoleProfileService();
        Mentor first = bookings.getMentorForUser(mentor.getId());
        first.setPortfolioUrl("https://example.org/portfolio");
        first.setEducation("B.Tech");
        first.setLanguage("English,Hindi");
        profiles.saveMentorProfileDetails(mentor, first);

        Mentor next = bookings.getMentorForUser(mentor.getId());
        next.setHeadline("Career guidance");
        profiles.saveMentorProfileDetails(mentor, next);
        Mentor saved = bookings.getMentorForUser(mentor.getId());
        assertEquals("https://example.org/portfolio", saved.getPortfolioUrl());
        assertEquals("English,Hindi", saved.getLanguage());
        assertEquals("B.Tech", saved.getEducation());
        assertEquals("Career guidance", saved.getHeadline());
    }

    @Test
    void teammateRecommendationsRespectChangesToProfileVisibility() throws Exception {
        UserRepository users = new UserRepository();
        StudentProfile viewer = users.findProfileByUserId(users.findByEmail("rahul@gecjamui.ac.in").getId());
        StudentProfile peer = users.findAllStudentProfiles().stream()
                .filter(p -> p.getCollegeId() != viewer.getCollegeId()).findFirst().orElseThrow();
        MentorMatchingService matching = new MentorMatchingService();
        try (var conn = DatabaseManager.getConnection();
             var update = conn.prepareStatement("UPDATE student_profiles SET privacy_visibility = ? WHERE user_id = ?")) {
            update.setInt(2, peer.getUserId());
            try {
                update.setString(1, "COLLEGE_ONLY");
                assertEquals(1, update.executeUpdate());
                assertFalse(matching.recommendTeammates(viewer).stream().anyMatch(r -> r.getTargetId() == peer.getUserId()));
                viewer.setCollegeId(peer.getCollegeId());
                assertTrue(matching.recommendTeammates(viewer).stream().anyMatch(r -> r.getTargetId() == peer.getUserId()));

                update.setString(1, "PRIVATE");
                assertEquals(1, update.executeUpdate());
                assertFalse(matching.recommendTeammates(viewer).stream().anyMatch(r -> r.getTargetId() == peer.getUserId()));
                assertTrue(matching.getAdjacencyGraph().get(viewer.getUserId()).stream()
                        .noneMatch(edge -> edge.getTargetUserId() == peer.getUserId()));
            } finally {
                update.setString(1, peer.getPrivacyVisibility());
                update.executeUpdate();
            }
        }
    }

    @Test
    void testProfileCompletenessAndCgpaPrivacy() {
        UserRepository userRepo = new UserRepository();
        RoleProfileService roleProfile = new RoleProfileService();

        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        User mentor = userRepo.findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        StudentProfile profile = userRepo.findProfileByUserId(rahul.getId());
        assertNotNull(profile);

        RoleProfileService.CompletenessReport report = roleProfile.calculateStudentCompleteness(profile);
        assertTrue(report.percent() >= 50 && report.percent() <= 100);

        profile.setShareCgpa(false);
        assertFalse(roleProfile.isCgpaVisibleToViewer(profile, mentor));
        assertTrue(roleProfile.isCgpaVisibleToViewer(profile, rahul));

        profile.setShareCgpa(true);
        profile.setPrivacyVisibility("COLLEGE_ONLY");
        assertFalse(roleProfile.isCgpaVisibleToViewer(profile, mentor));
        assertFalse(roleProfile.isCgpaVisibleToViewer(profile, null));
        profile.setPrivacyVisibility("PRIVATE");
        assertFalse(roleProfile.isCgpaVisibleToViewer(profile, mentor));
        profile.setPrivacyVisibility("PUBLIC");
    }

    @Test
    void testRememberedAccountMasksEmailForDisplayAndClearsCleanly(@TempDir Path dir) {
        UserRepository userRepo = new UserRepository();
        Path rememberedFile = dir.resolve("remembered_user.properties");
        RoleProfileService roleProfile = new RoleProfileService(rememberedFile);

        User rahul = userRepo.findByEmail("rahul@gecjamui.ac.in");
        roleProfile.saveRememberedUser(rahul);
        assertTrue(Files.isRegularFile(rememberedFile));
        RoleProfileService.RememberedUser remembered = roleProfile.loadRememberedUser();
        assertNotNull(remembered);
        assertEquals(rahul.getName(), remembered.name());
        assertEquals(rahul.getEmail(), remembered.email());
        assertTrue(remembered.maskedEmail().contains("***"));

        roleProfile.clearRememberedUser();
        assertFalse(Files.exists(rememberedFile));
        assertNull(roleProfile.loadRememberedUser());
    }

    @Test
    void testFailedLoginRateLimitLockout() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        String testEmail = "ratelimit.test@gecjamui.ac.in";

        for (int i = 0; i < 4; i++) {
            assertThrows(IllegalArgumentException.class, () -> tg.loginWithCredentials(testEmail, "wrong-pass"));
        }
        IllegalStateException lockedEx = assertThrows(IllegalStateException.class,
                () -> tg.loginWithCredentials(testEmail, "wrong-pass"));
        assertTrue(lockedEx.getMessage().toLowerCase().contains("locked")
                || lockedEx.getMessage().toLowerCase().contains("attempt")
                || lockedEx.getMessage().toLowerCase().contains("wait"));
    }

    @Test
    void testPendingMentorHiddenFromApprovedMentorDirectory() {
        DemoOtpService demoOtp = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demoOtp);
        MentorBookingService bookingService = new MentorBookingService(tg);

        String pendingEmail = "pending.faculty@gecjamui.ac.in";
        tg.requestMentorEmailOtp(pendingEmail);
        tg.submitMentorApplication(null, "Prof. Test Pending", pendingEmail, "Pass@1234", 1,
                "Verified Faculty Mentor", "EMP998", "CSE", "Assistant Professor",
                "GEC Jamui", "AI & Java Faculty", "Teaching & mentorship",
                "Java, DSA", "English, Hindi", "College ID EMP998", 0, demoOtp.getLastDemoOtpForUi());

        List<Mentor> approved = bookingService.getAllApprovedMentors();
        assertFalse(approved.isEmpty());
        assertTrue(approved.stream().noneMatch(m -> pendingEmail.equalsIgnoreCase(m.getEmail())));
    }
}
