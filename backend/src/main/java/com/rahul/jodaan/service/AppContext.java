package com.rahul.jodaan.service;

import com.rahul.jodaan.repository.SourceRepository;
import com.rahul.jodaan.repository.UserRepository;

/**
 * Shared application context holding service instances across MVC controllers.
 */
public final class AppContext {

    private static final AuthService AUTH_SERVICE = new AuthService();
    private static final OpportunityMatchingService OPPORTUNITY_SERVICE = new OpportunityMatchingService();
    private static final ScamShieldService SCAM_SHIELD_SERVICE = new ScamShieldService();
    private static final MentorMatchingService MENTOR_SERVICE = new MentorMatchingService();
    private static final ResourceService RESOURCE_SERVICE = new ResourceService();
    private static final PortfolioService PORTFOLIO_SERVICE = new PortfolioService();
    private static final AnalyticsService ANALYTICS_SERVICE = new AnalyticsService();
    private static final OpportunityImportService IMPORT_SERVICE = new OpportunityImportService();
    private static final AvsarRankService AVSAR_RANK_SERVICE = new AvsarRankService();
    private static final AvsarSimulatorService AVSAR_SIMULATOR_SERVICE = new AvsarSimulatorService();
    private static final SkillRecommendationService SKILL_RECOMMENDATION_SERVICE = new SkillRecommendationService();
    private static final LearningPlanService LEARNING_PLAN_SERVICE = new LearningPlanService();
    private static final UserRepository USER_REPOSITORY = new UserRepository();
    private static final SourceRepository SOURCE_REPOSITORY = new SourceRepository();
    private static final ImageAssetService IMAGE_ASSET_SERVICE = new ImageAssetService();
    private static final OpportunityImageService OPPORTUNITY_IMAGE_SERVICE = new OpportunityImageService();
    private static final SourceAuthConfig SOURCE_AUTH_CONFIG = new SourceAuthConfig();
    private static final TrustGateService TRUST_GATE_SERVICE = new TrustGateService();
    private static final MentorBookingService MENTOR_BOOKING_SERVICE = new MentorBookingService(TRUST_GATE_SERVICE);
    private static final PaymentService PAYMENT_SERVICE = new GatewayPaymentService();
    private static final LiveOpportunitySyncService LIVE_SYNC_SERVICE = new LiveOpportunitySyncService(SOURCE_AUTH_CONFIG);
    private static final EligibilityExtractor ELIGIBILITY_EXTRACTOR = new EligibilityExtractor();
    private static final RoleProfileService ROLE_PROFILE_SERVICE = new RoleProfileService();

    private static boolean reduceMotion = false;
    private static String requestedMentorGoal = null;
    private static boolean focusTeammatesOnMentorScreen = false;

    private AppContext() {}

    public static boolean isReduceMotion() { return reduceMotion; }
    public static void setReduceMotion(boolean reduce) { reduceMotion = reduce; }

    public static String consumeRequestedMentorGoal() {
        String g = requestedMentorGoal;
        requestedMentorGoal = null;
        return g;
    }
    public static void setRequestedMentorGoal(String goal) { requestedMentorGoal = goal; }

    public static boolean consumeFocusTeammates() {
        boolean v = focusTeammatesOnMentorScreen;
        focusTeammatesOnMentorScreen = false;
        return v;
    }
    public static void setFocusTeammatesOnMentorScreen(boolean focus) { focusTeammatesOnMentorScreen = focus; }

    public static AuthService auth() { return AUTH_SERVICE; }
    public static OpportunityMatchingService opportunities() { return OPPORTUNITY_SERVICE; }
    public static ScamShieldService scamShield() { return SCAM_SHIELD_SERVICE; }
    public static MentorMatchingService mentors() { return MENTOR_SERVICE; }
    public static ResourceService resources() { return RESOURCE_SERVICE; }
    public static PortfolioService portfolio() { return PORTFOLIO_SERVICE; }
    public static AnalyticsService analytics() { return ANALYTICS_SERVICE; }
    public static OpportunityImportService imports() { return IMPORT_SERVICE; }
    public static AvsarRankService avsarRank() { return AVSAR_RANK_SERVICE; }
    public static AvsarSimulatorService avsarSimulator() { return AVSAR_SIMULATOR_SERVICE; }
    public static SkillRecommendationService skillRecommendations() { return SKILL_RECOMMENDATION_SERVICE; }
    public static LearningPlanService learningPlans() { return LEARNING_PLAN_SERVICE; }
    public static UserRepository users() { return USER_REPOSITORY; }
    public static SourceRepository sources() { return SOURCE_REPOSITORY; }
    public static ImageAssetService images() { return IMAGE_ASSET_SERVICE; }
    public static OpportunityImageService opportunityImages() { return OPPORTUNITY_IMAGE_SERVICE; }
    public static SourceAuthConfig sourceAuth() { return SOURCE_AUTH_CONFIG; }
    public static TrustGateService trustGate() { return TRUST_GATE_SERVICE; }
    public static MentorBookingService mentorBooking() { return MENTOR_BOOKING_SERVICE; }
    public static PaymentService payment() { return PAYMENT_SERVICE; }
    public static LiveOpportunitySyncService liveSync() { return LIVE_SYNC_SERVICE; }
    public static EligibilityExtractor eligibility() { return ELIGIBILITY_EXTRACTOR; }
    public static RoleProfileService roleProfile() { return ROLE_PROFILE_SERVICE; }
}
