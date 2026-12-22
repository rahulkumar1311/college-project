package com.rahul.jodaan;

import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.MentorAvailabilitySlot;
import com.rahul.jodaan.model.MentorBooking;
import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.model.StudentRosterEntry;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.TrustGateRepository;
import com.rahul.jodaan.repository.UserRepository;
import com.rahul.jodaan.service.DemoOtpService;
import com.rahul.jodaan.service.EmailOtpService;
import com.rahul.jodaan.service.MentorBookingService;
import com.rahul.jodaan.service.SimulatedPaymentService;
import com.rahul.jodaan.service.TrustGateService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class TrustGateAndBookingTests {

    private static Path tempDb;

    @BeforeAll
    static void setup() throws Exception {
        tempDb = Files.createTempFile("jodaan-trust-test-", ".db");
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + tempDb.toAbsolutePath());
        DatabaseManager.initializeDatabase();
    }

    @AfterAll
    static void cleanup() throws Exception {
        DatabaseManager.setJdbcUrl("jdbc:sqlite:data/jodaan.db");
        if (tempDb != null) Files.deleteIfExists(tempDb);
    }

    @Test
    void testNonRosterRegistrationCannotActivate() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        assertThrows(IllegalArgumentException.class,
                () -> tg.requestStudentActivationOtp(1, "99999999999"));
    }

    @Test
    void deactivationPreventsActivationAndPasswordResetEvenWithAnOutstandingCode() {
        TrustGateRepository repo = new TrustGateRepository();
        DemoOtpService demo = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demo);
        User student = repo.findUserByEmailOrReg("ananya@bcebhagalpur.ac.in");
        int college = student.getCollegeId();
        String reg = "22101105012";
        tg.requestStudentActivationOtp(college, reg);
        String activationOtp = demo.getLastDemoOtpForUi();
        tg.requestPasswordResetOtp(student.getEmail());
        String resetOtp = demo.getLastDemoOtpForUi();
        repo.setUserActive(student.getId(), false);
        try {
            assertThrows(IllegalArgumentException.class, () -> tg.requestStudentActivationOtp(college, reg));
            assertThrows(IllegalArgumentException.class,
                    () -> tg.verifyOtpAndActivateStudent(college, reg, activationOtp, "NewPass1"));
            assertThrows(IllegalArgumentException.class,
                    () -> tg.resetPasswordWithOtp(student.getEmail(), resetOtp, "NewPass2"));
            User after = repo.findUserByEmailOrReg(student.getEmail());
            assertFalse(after.isActive());
            assertEquals(student.getPasswordHash(), after.getPasswordHash());
        } finally {
            repo.setUserActive(student.getId(), true);
        }
    }

    @Test
    void studentActivationCannotOverwriteAnAdmin() {
        TrustGateRepository repo = new TrustGateRepository();
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        User admin = repo.findUserByEmailOrReg("admin@jodaan.bihar.edu");
        StudentRosterEntry collision = repo.findActiveRosterEntry(1, "22105126001");
        collision.setCollegeId(admin.getCollegeId());
        collision.setCollegeEmail(admin.getEmail());
        collision.setRegistrationNumber("ADMIN-COLLISION");
        repo.upsertRosterEntry(collision);
        assertThrows(IllegalArgumentException.class,
                () -> tg.requestStudentActivationOtp(admin.getCollegeId(), collision.getRegistrationNumber()));
        assertThrows(IllegalArgumentException.class,
                () -> repo.createOrUpdateVerifiedStudent(collision, "invalid", "invalid"));
        assertEquals(admin.getPasswordHash(), repo.findUserByEmailOrReg(admin.getEmail()).getPasswordHash());
    }

    @Test
    void activationCodeMatchesTheRegistrationAndResetUsesTheAccountEmail() {
        TrustGateRepository repo = new TrustGateRepository();
        DemoOtpService demo = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demo);
        StudentRosterEntry row = repo.findActiveRosterEntry(1, "22105126001");
        row.setCollegeEmail("original@example.org");
        row.setRegistrationNumber("REG-A");
        repo.upsertRosterEntry(row);
        row.setRegistrationNumber("REG-B");
        repo.upsertRosterEntry(row);
        tg.requestStudentActivationOtp(1, "REG-A");
        String otp = demo.getLastDemoOtpForUi();
        assertThrows(IllegalArgumentException.class, () -> tg.verifyOtpAndActivateStudent(1, "REG-B", otp, "Pass1234"));
        User student = tg.verifyOtpAndActivateStudent(1, "REG-A", otp, "Pass1234");
        row.setRegistrationNumber("REG-A");
        row.setCollegeEmail("different@example.org");
        repo.upsertRosterEntry(row);
        assertThrows(IllegalArgumentException.class, () -> tg.requestStudentActivationOtp(1, "REG-A"));
        assertEquals(DemoOtpService.maskEmail(student.getEmail()), tg.requestPasswordResetOtp("REG-A").maskedEmail());
        tg.resetPasswordWithOtp("REG-A", demo.getLastDemoOtpForUi(), "NewPass1");
        assertEquals(student.getId(), tg.loginWithCredentials("REG-A", "NewPass1").getId());
    }

    @Test
    void failedDeliveryDoesNotCreateAnOtpOrBlockAnotherRequest() {
        String email = "delivery@example.org";
        TrustGateService tg = new TrustGateService(new DemoOtpService() {
            @Override
            public OtpDispatchResult sendOtp(String target, String purpose, String otp) {
                return new OtpDispatchResult(false, false, maskEmail(target), "Delivery unavailable");
            }
        });
        assertThrows(IllegalStateException.class, () -> tg.requestMentorEmailOtp(email));
        assertNull(new TrustGateRepository().findLatestOtpChallenge(email, "MENTOR_APPLY"));
        assertTrue(new TrustGateService(new DemoOtpService()).requestMentorEmailOtp(email).sent());
    }

    @Test
    void rejectingMentorshipPreservesStudentAccessAndBlocksMentorActions() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        TrustGateRepository repo = new TrustGateRepository();
        User student = repo.findUserByEmailOrReg("vikash@mitmuzaffarpur.ac.in");
        User admin = repo.findUserByEmailOrReg("admin@jodaan.bihar.edu");
        int id = tg.submitMentorApplication(student, student.getName(), student.getEmail(), null,
                student.getCollegeId(), "Senior Student Mentor", "S123", "ECE", "Student", student.getCollegeName(),
                "Electronics", "Senior student", "IoT", "English", "College ID", 0, null);
        tg.rejectMentorRequest(admin, id, "Incomplete proof");
        User updated = repo.findUserByEmailOrReg(student.getEmail());
        assertEquals("STUDENT", updated.getRole());
        assertTrue(updated.isVerifiedStudent());
        User mentor = repo.findUserByEmailOrReg("rajesh.mishra@gecjamui.ac.in");
        mentor.setVerificationStatus("REJECTED");
        assertThrows(SecurityException.class, () -> tg.requireVerifiedMentor(mentor));
    }

    @Test
    void testStudentActivationOtpSuccessAndPasswordLogin() {
        DemoOtpService demoOtp = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demoOtp);

        // Sneha Singh (22105126045) is in seeded roster for GEC Jamui (college_id=1)
        EmailOtpService.OtpDispatchResult res = tg.requestStudentActivationOtp(1, "22105126045");
        assertTrue(res.sent());
        assertTrue(res.maskedEmail().startsWith("sn***@"));
        String otp = demoOtp.getLastDemoOtpForUi();
        assertNotNull(otp);

        User activated = tg.verifyOtpAndActivateStudent(1, "22105126045", otp, "StrongPass@123");
        assertNotNull(activated);
        assertEquals("VERIFIED_STUDENT", activated.getVerificationStatus());
        assertNotNull(activated.getPasswordSalt());

        User loggedIn = tg.loginWithCredentials("22105126045", "StrongPass@123");
        assertEquals(activated.getId(), loggedIn.getId());
    }

    @Test
    void testOtpAttemptLimitEnforced() {
        DemoOtpService demoOtp = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demoOtp);
        tg.requestStudentActivationOtp(1, "22105126078"); // Aman Kumar

        String wrong = "000000".equals(demoOtp.getLastDemoOtpForUi()) ? "000001" : "000000";
        for (int i = 0; i < TrustGateService.OTP_MAX_ATTEMPTS; i++) {
            assertThrows(IllegalArgumentException.class,
                    () -> tg.verifyOtpAndActivateStudent(1, "22105126078", wrong, "Pass1234"));
        }
        assertThrows(IllegalStateException.class,
                () -> tg.verifyOtpAndActivateStudent(1, "22105126078", demoOtp.getLastDemoOtpForUi(), "Pass1234"));
    }

    @Test
    void testFacultyMentorNotBookableBeforeAdminApproval() {
        DemoOtpService demoOtp = new DemoOtpService();
        TrustGateService tg = new TrustGateService(demoOtp);
        MentorBookingService mb = new MentorBookingService(tg);

        tg.requestMentorEmailOtp("new.prof@gecjamui.ac.in");
        String otp = demoOtp.getLastDemoOtpForUi();

        int reqId = tg.submitMentorApplication(null, "Prof. Kundan Jha", "new.prof@gecjamui.ac.in", "Faculty@123",
                1, "Verified Faculty Mentor", "EMP-99", "CSE", "Assistant Professor",
                "GEC Jamui", "Systems Mentor", "Guides OS & DBMS", "Java,DSA", "English,Hindi", "Official ID", 0, otp);

        // Before approval, not in approved mentors list
        assertFalse(mb.getAllApprovedMentors().stream().anyMatch(m -> "new.prof@gecjamui.ac.in".equals(m.getEmail())));

        User admin = new UserRepository().findFirstByRole("ADMIN");
        tg.approveMentorRequest(admin, reqId, "Verified faculty");

        assertTrue(mb.getAllApprovedMentors().stream().anyMatch(m -> "new.prof@gecjamui.ac.in".equals(m.getEmail())));
    }

    @Test
    void testAvailabilityOverlapValidation() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        MentorBookingService mb = new MentorBookingService(tg);

        User mentorUser = new UserRepository().findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        Mentor mentor = mb.getMentorForUser(mentorUser.getId());
        String d = LocalDate.now().plusDays(10).toString();

        mb.addAvailabilitySlot(mentorUser, mentor.getId(), d, "10:00", "10:45", 45, "Online", "Meet", "DSA", 1, 0, false);
        assertThrows(IllegalStateException.class,
                () -> mb.addAvailabilitySlot(mentorUser, mentor.getId(), d, "10:30", "11:15", 45, "Online", "Meet", "Java", 1, 0, false));
    }

    @Test
    void onlyTheOwningMentorOrAnAdminCanManageAvailabilityAndSessions() {
        MentorBookingService service = new MentorBookingService(new TrustGateService(new DemoOtpService()));
        UserRepository users = new UserRepository();
        User owner = users.findByEmail("rishabh.senior@gecjamui.ac.in");
        User other = users.findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        User admin = users.findFirstByRole("ADMIN");
        int mentor = service.getMentorForUser(owner.getId()).getId();
        String date = LocalDate.now().plusDays(30).toString();
        assertThrows(SecurityException.class, () -> service.addAvailabilitySlot(other, mentor,
                date, "12:00", "12:30", 30, "Online", "Meet", "Java", 1, 0, false));
        int slot = service.addAvailabilitySlot(owner, mentor, date, "12:00", "12:30", 30,
                "Online", "Meet", "Java", 1, 0, false);
        assertThrows(SecurityException.class, () -> service.toggleSlotBlocked(other, slot, true));
        assertThrows(SecurityException.class, () -> service.deleteFutureUnbookedSlot(other, slot));
        service.toggleSlotBlocked(admin, slot, true);
        service.toggleSlotBlocked(owner, slot, false);

        User student = users.findByEmail("rahul@gecjamui.ac.in");
        int booking = service.bookSlot(student, slot, "Java practice").getId();
        assertThrows(SecurityException.class, () -> service.cancelBookingByMentor(other, booking, "Clash"));
        assertThrows(SecurityException.class, () -> service.markSessionCompleted(other, booking));
        assertThrows(IllegalStateException.class, () -> service.toggleSlotBlocked(owner, slot, true));
        assertThrows(IllegalStateException.class, () -> service.deleteFutureUnbookedSlot(owner, slot));
        service.cancelBookingByMentor(owner, booking, "Schedule conflict");
        assertThrows(IllegalStateException.class, () -> service.deleteFutureUnbookedSlot(owner, slot));

        int replacement = service.bookSlot(student, slot, "Java practice").getId();
        assertThrows(IllegalStateException.class, () -> service.markSessionCompleted(owner, booking));
        assertThrows(IllegalStateException.class, () -> service.cancelBookingByMentor(owner, booking, "Repeat"));
        assertThrows(IllegalStateException.class, () -> service.bookSlot(student, slot, "Duplicate"));
        service.markSessionCompleted(owner, replacement);
        assertThrows(IllegalStateException.class, () -> service.markSessionCompleted(owner, replacement));
        assertThrows(IllegalStateException.class, () -> service.cancelBookingByMentor(owner, replacement, "Repeat"));
    }

    @Test
    void testFreeBookingAndDoubleBookingPrevention() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        MentorBookingService mb = new MentorBookingService(tg);

        User rahul = new UserRepository().findByEmail("rahul@gecjamui.ac.in");
        User ananya = new UserRepository().findByEmail("ananya@bcebhagalpur.ac.in");
        User mentorUser = new UserRepository().findByEmail("rishabh.senior@gecjamui.ac.in");
        Mentor mentor = mb.getMentorForUser(mentorUser.getId());

        String d = LocalDate.now().plusDays(12).toString();
        int slotId = mb.addAvailabilitySlot(mentorUser, mentor.getId(), d, "15:00", "15:30", 30, "Online", "Meet", "SIH", 1, 0, false);

        MentorBooking b1 = mb.bookSlot(rahul, slotId, "Need SIH architecture feedback");
        assertEquals("CONFIRMED", b1.getBookingStatus());

        // Second student cannot double-book the same slot
        assertThrows(IllegalStateException.class,
                () -> mb.bookSlot(ananya, slotId, "Also want this slot"));
    }

    @Test
    void testPaidBookingSimulatedPaymentFailureAndSuccessAndRefundPending() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        MentorBookingService mb = new MentorBookingService(tg);
        SimulatedPaymentService paySvc = new SimulatedPaymentService();

        User rahul = new UserRepository().findByEmail("rahul@gecjamui.ac.in");
        User mentorUser = new UserRepository().findByEmail("aditya.alumni@bcebhagalpur.ac.in");
        Mentor mentor = mb.getMentorForUser(mentorUser.getId());
        String d = LocalDate.now().plusDays(14).toString();
        int slotId = mb.addAvailabilitySlot(mentorUser, mentor.getId(), d, "19:00", "19:45", 45, "Online", "Meet", "Backend", 1, 299, false);

        // 1. Hold & simulate failure -> slot released back to AVAILABLE
        MentorBooking held = mb.bookSlot(rahul, slotId, "Spring Boot mock");
        assertEquals("PENDING_PAYMENT", held.getBookingStatus());
        assertThrows(IllegalStateException.class, () -> mb.toggleSlotBlocked(mentorUser, slotId, true));
        assertThrows(IllegalStateException.class, () -> mb.markSessionCompleted(mentorUser, held.getId()));
        PaymentRecord failPay = paySvc.processSessionPayment(held.getId(), rahul.getId(), mentor.getId(), 299, "UPI", false);
        assertEquals("FAILED", failPay.getStatus());

        List<MentorAvailabilitySlot> slots = mb.getSlotsForMentor(mentor.getId());
        assertTrue(slots.stream().anyMatch(s -> s.getId() == slotId && "AVAILABLE".equals(s.getStatus())));

        // 2. Book again & simulate success -> CONFIRMED, then cancel -> REFUND_PENDING
        MentorBooking b2 = mb.bookSlot(rahul, slotId, "Spring Boot mock retry");
        PaymentRecord okPay = paySvc.processSessionPayment(b2.getId(), rahul.getId(), mentor.getId(), 299, "UPI", true);
        assertEquals("SUCCESS", okPay.getStatus());

        mb.cancelBookingByStudent(rahul, b2.getId(), "Exam clash");
        List<PaymentRecord> hist = mb.getPaymentsForStudent(rahul.getId());
        assertTrue(hist.stream().anyMatch(p -> p.getBookingId() == b2.getId() && "REFUND_PENDING".equals(p.getRefundStatus())));
    }

    @Test
    void testReviewOnlyAfterCompletedAndOnePerBookingAndRatingRecalc() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        MentorBookingService mb = new MentorBookingService(tg);

        User rahul = new UserRepository().findByEmail("rahul@gecjamui.ac.in");
        User mentorUser = new UserRepository().findByEmail("shreya.alumni@ncenalanda.ac.in");
        Mentor mentor = mb.getMentorForUser(mentorUser.getId());

        String d = LocalDate.now().plusDays(15).toString();
        int slotId = mb.addAvailabilitySlot(mentorUser, mentor.getId(), d, "16:00", "16:45", 45, "Online", "Meet", "UI Review", 1, 0, false);
        MentorBooking b = mb.bookSlot(rahul, slotId, "Figma review");

        // Cannot review before COMPLETED
        assertThrows(IllegalStateException.class,
                () -> mb.submitReview(rahul, b.getId(), 5, "Helpful", "Great session before complete!", false));

        mb.markSessionCompleted(mentorUser, b.getId());
        mb.submitReview(rahul, b.getId(), 4, "Clear explanation", "Very helpful portfolio critique.", true);

        // Cannot submit duplicate review for same booking
        assertThrows(IllegalStateException.class,
                () -> mb.submitReview(rahul, b.getId(), 5, "Helpful", "Duplicate review attempt.", false));

        Mentor updated = mb.getMentorById(mentor.getId());
        assertEquals(4.0, updated.getRating());
        assertEquals(1, updated.getTotalReviews());
    }

    @Test
    void testGuestCannotBookOrReview() {
        TrustGateService tg = new TrustGateService(new DemoOtpService());
        MentorBookingService mb = new MentorBookingService(tg);
        User guest = new User(0, "Guest", "guest@jodaan.local", "", "GUEST", 1);
        guest.setVerificationStatus("GUEST");

        assertThrows(SecurityException.class, () -> mb.bookSlot(guest, 1, "Attempt as guest"));
        assertThrows(SecurityException.class, () -> mb.submitReview(guest, 1, 5, "Tag", "Guest review attempt", false));
    }
}
