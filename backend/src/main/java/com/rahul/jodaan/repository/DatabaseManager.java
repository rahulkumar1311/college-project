package com.rahul.jodaan.repository;

import com.rahul.jodaan.util.CsvReader;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Manages SQLite connection, schema initialization, and demo seed data.
 */
public class DatabaseManager {

    private static final String DEFAULT_DB_PATH =
            new File("database").isDirectory() ? "database/jodaan.db" : "../database/jodaan.db";
    private static String jdbcUrl = "jdbc:sqlite:" + DEFAULT_DB_PATH;

    private DatabaseManager() {}

    public static void setJdbcUrl(String url) {
        jdbcUrl = url;
    }

    public static String getJdbcUrl() {
        return jdbcUrl;
    }

    public static Connection getConnection() throws SQLException {
        if (jdbcUrl.startsWith("jdbc:sqlite:") && !jdbcUrl.contains(":memory:")) {
            String filePath = jdbcUrl.substring("jdbc:sqlite:".length());
            File dbFile = new File(filePath);
            File parent = dbFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
        }
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    public static void initializeDatabase() {
        try (Connection conn = getConnection()) {
            createTables(conn);
            if (isDatabaseEmpty(conn)) {
                seedDemoData(conn);
            } else {
                if (isTableEmpty(conn, "opportunity_sources")) {
                    seedOpportunitySourcesAndImports(conn);
                }
                if (isTableEmpty(conn, "student_roster")) {
                    seedTrustGateDemoData(conn);
                }
                if (isTableEmpty(conn, "company_watchlist")) {
                    seedLiveEngineConfig(conn);
                }
            }
            ensureDemoOpportunities(conn);
            ensureUpcomingMentorSlots(conn);
            ensureAll38BeuColleges(conn);
            ensureStudentRosterEntry(conn, "Government Engineering College, Jamui", "25155133021",
                    "Rahul Kumar", "rahul.25155133021@gecjamui.ac.in", "CSE", 1, "A");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize SQLite database: " + e.getMessage(), e);
        }
    }

    public static void resetDemoData() {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA foreign_keys = OFF;");
                String[] tables = {
                        "learning_milestones", "learning_plans",
                        "ml_predictions", "student_opportunity_feedback", "eligibility_evidence",
                        "opportunity_eligibility", "opportunity_sources_link", "source_sync_runs",
                        "permitted_feeds", "company_watchlist",
                        "audit_logs", "review_reports", "mentor_reviews", "payments",
                        "payment_methods_masked", "mentor_bookings", "mentor_availability_slots",
                        "mentor_approval_requests", "mentor_profiles", "otp_challenges", "student_roster",
                        "ml_model_runs", "ml_training_records", "opportunity_import_batches",
                        "imported_opportunities", "opportunity_sources",
                        "notifications", "scam_checks", "achievements", "resource_requests",
                        "resources", "match_requests", "mentors", "applications",
                        "opportunity_skills", "opportunities", "user_skills", "skills",
                        "student_profiles", "users", "colleges"
                };
                for (String t : tables) {
                    st.executeUpdate("DELETE FROM " + t);
                    st.executeUpdate("DELETE FROM sqlite_sequence WHERE name='" + t + "'");
                }
                st.execute("PRAGMA foreign_keys = ON;");
            }
            conn.commit();
            conn.setAutoCommit(true);
            seedDemoData(conn);
            ensureDemoOpportunities(conn);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to reset demo data: " + e.getMessage(), e);
        }
    }

    private static boolean isDatabaseEmpty(Connection conn) throws SQLException {
        return isTableEmpty(conn, "users");
    }

    private static boolean isTableEmpty(Connection conn, String tableName) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tableName)) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private static void createTables(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS colleges (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    district TEXT NOT NULL,
                    type TEXT NOT NULL
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    email TEXT NOT NULL UNIQUE,
                    password_hash TEXT NOT NULL,
                    role TEXT NOT NULL,
                    college_id INTEGER NOT NULL,
                    FOREIGN KEY (college_id) REFERENCES colleges(id)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS student_profiles (
                    user_id INTEGER PRIMARY KEY,
                    branch TEXT NOT NULL,
                    year INTEGER NOT NULL,
                    goal TEXT NOT NULL,
                    language TEXT NOT NULL,
                    district TEXT NOT NULL,
                    bio TEXT,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS skills (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    category TEXT NOT NULL
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS user_skills (
                    user_id INTEGER NOT NULL,
                    skill_id INTEGER NOT NULL,
                    skill_type TEXT NOT NULL,
                    proficiency TEXT NOT NULL,
                    PRIMARY KEY (user_id, skill_id, skill_type),
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunities (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL,
                    organization TEXT NOT NULL,
                    type TEXT NOT NULL,
                    description TEXT NOT NULL,
                    hinglish_summary TEXT NOT NULL,
                    eligible_branches TEXT NOT NULL,
                    min_year INTEGER NOT NULL,
                    max_year INTEGER NOT NULL,
                    deadline TEXT NOT NULL,
                    location TEXT NOT NULL,
                    is_remote INTEGER NOT NULL,
                    fee_amount REAL NOT NULL DEFAULT 0,
                    contact_email TEXT,
                    source_url TEXT,
                    created_by INTEGER,
                    FOREIGN KEY (created_by) REFERENCES users(id)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunity_skills (
                    opportunity_id INTEGER NOT NULL,
                    skill_id INTEGER NOT NULL,
                    importance TEXT NOT NULL,
                    PRIMARY KEY (opportunity_id, skill_id),
                    FOREIGN KEY (opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE,
                    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS applications (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    opportunity_id INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    applied_at TEXT NOT NULL,
                    UNIQUE (user_id, opportunity_id),
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    FOREIGN KEY (opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentors (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL UNIQUE,
                    expertise TEXT NOT NULL,
                    experience_years INTEGER NOT NULL,
                    available_slots INTEGER NOT NULL,
                    rating REAL NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS match_requests (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    sender_id INTEGER NOT NULL,
                    receiver_id INTEGER NOT NULL,
                    purpose TEXT NOT NULL,
                    message TEXT,
                    status TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
                    FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS resources (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    college_id INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    category TEXT NOT NULL,
                    description TEXT NOT NULL,
                    quantity INTEGER NOT NULL,
                    available_from TEXT NOT NULL,
                    available_to TEXT NOT NULL,
                    status TEXT NOT NULL,
                    FOREIGN KEY (college_id) REFERENCES colleges(id)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS resource_requests (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    resource_id INTEGER NOT NULL,
                    requester_id INTEGER NOT NULL,
                    purpose TEXT NOT NULL,
                    requested_date TEXT NOT NULL,
                    status TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
                    FOREIGN KEY (requester_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS achievements (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    type TEXT NOT NULL,
                    organization TEXT NOT NULL,
                    achievement_date TEXT NOT NULL,
                    proof_url TEXT,
                    verified INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS scam_checks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    input_text TEXT NOT NULL,
                    risk_score INTEGER NOT NULL,
                    risk_level TEXT NOT NULL,
                    reasons TEXT NOT NULL,
                    checked_at TEXT NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS notifications (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    message TEXT NOT NULL,
                    is_read INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunity_sources (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    category TEXT NOT NULL,
                    best_for TEXT NOT NULL,
                    official_url TEXT NOT NULL,
                    access_method TEXT NOT NULL,
                    trust_level TEXT NOT NULL,
                    typical_types TEXT NOT NULL,
                    last_imported_at TEXT,
                    imported_count INTEGER NOT NULL DEFAULT 0,
                    notes TEXT
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS imported_opportunities (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    source_id INTEGER NOT NULL,
                    external_id TEXT,
                    title TEXT NOT NULL,
                    organization TEXT NOT NULL,
                    type TEXT NOT NULL,
                    description TEXT,
                    skills TEXT,
                    eligible_branches TEXT,
                    min_year INTEGER NOT NULL DEFAULT 1,
                    max_year INTEGER NOT NULL DEFAULT 4,
                    location TEXT,
                    is_remote INTEGER NOT NULL DEFAULT 0,
                    stipend_amount REAL NOT NULL DEFAULT 0,
                    fee_amount REAL NOT NULL DEFAULT 0,
                    deadline TEXT NOT NULL,
                    posted_date TEXT,
                    applicants_count INTEGER NOT NULL DEFAULT 0,
                    source_url TEXT,
                    imported_at TEXT NOT NULL,
                    duplicate_group_id TEXT NOT NULL,
                    is_primary INTEGER NOT NULL DEFAULT 1,
                    also_found_on TEXT,
                    FOREIGN KEY (source_id) REFERENCES opportunity_sources(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunity_import_batches (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    source_id INTEGER NOT NULL,
                    file_name TEXT NOT NULL,
                    format TEXT NOT NULL,
                    total_rows INTEGER NOT NULL,
                    imported_rows INTEGER NOT NULL,
                    duplicate_rows INTEGER NOT NULL,
                    rejected_rows INTEGER NOT NULL,
                    error_summary TEXT,
                    imported_at TEXT NOT NULL,
                    FOREIGN KEY (source_id) REFERENCES opportunity_sources(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS ml_training_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    source_label TEXT NOT NULL,
                    feature_vector TEXT NOT NULL,
                    label TEXT NOT NULL,
                    created_at TEXT NOT NULL
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS ml_model_runs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    model_name TEXT NOT NULL,
                    model_version TEXT NOT NULL,
                    dataset_source TEXT NOT NULL,
                    dataset_size INTEGER NOT NULL,
                    train_size INTEGER NOT NULL,
                    test_size INTEGER NOT NULL,
                    macro_f1 REAL NOT NULL,
                    accuracy REAL NOT NULL,
                    metrics_json TEXT,
                    confusion_matrix TEXT,
                    feature_importances TEXT,
                    run_at TEXT NOT NULL
                )
            """);

            // Campus Trust Gate & Mentor Booking / Payment / Reviews tables
            ensureColumn(conn, "users", "registration_number", "TEXT");
            ensureColumn(conn, "users", "verification_status", "TEXT NOT NULL DEFAULT 'VERIFIED_STUDENT'");
            ensureColumn(conn, "users", "is_active", "INTEGER NOT NULL DEFAULT 1");
            ensureColumn(conn, "users", "password_salt", "TEXT");
            st.execute("CREATE INDEX IF NOT EXISTS idx_users_email ON users(email)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_users_regno ON users(registration_number)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS student_roster (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    college_id INTEGER NOT NULL,
                    registration_number TEXT NOT NULL,
                    full_name TEXT NOT NULL,
                    college_email TEXT NOT NULL,
                    branch TEXT NOT NULL,
                    year INTEGER NOT NULL,
                    section TEXT,
                    mobile_optional TEXT,
                    status TEXT NOT NULL DEFAULT 'ACTIVE',
                    created_at TEXT NOT NULL,
                    UNIQUE (college_id, registration_number),
                    FOREIGN KEY (college_id) REFERENCES colleges(id)
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_roster_email ON student_roster(college_email)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS otp_challenges (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    target_email TEXT NOT NULL,
                    registration_number TEXT,
                    college_id INTEGER,
                    purpose TEXT NOT NULL,
                    otp_hash TEXT NOT NULL,
                    expires_at TEXT NOT NULL,
                    attempts INTEGER NOT NULL DEFAULT 0,
                    used INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_otp_email ON otp_challenges(target_email)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentor_profiles (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL UNIQUE,
                    mentor_type TEXT NOT NULL,
                    verified_status TEXT NOT NULL DEFAULT 'APPROVED',
                    department TEXT,
                    designation TEXT,
                    company_or_college TEXT,
                    headline TEXT,
                    bio TEXT,
                    topics TEXT,
                    languages TEXT,
                    achievements TEXT,
                    session_durations TEXT NOT NULL DEFAULT '30,45,60',
                    price_inr INTEGER NOT NULL DEFAULT 0,
                    allow_paid INTEGER NOT NULL DEFAULT 0,
                    avg_rating REAL NOT NULL DEFAULT 4.8,
                    total_reviews INTEGER NOT NULL DEFAULT 0,
                    completed_sessions INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentor_approval_requests (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    mentor_type TEXT NOT NULL,
                    college_email TEXT NOT NULL,
                    employee_id TEXT,
                    department TEXT,
                    designation TEXT,
                    proof_details TEXT,
                    status TEXT NOT NULL DEFAULT 'PENDING_APPROVAL',
                    reviewed_by INTEGER,
                    review_reason TEXT,
                    created_at TEXT NOT NULL,
                    reviewed_at TEXT,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentor_availability_slots (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    mentor_id INTEGER NOT NULL,
                    slot_date TEXT NOT NULL,
                    start_time TEXT NOT NULL,
                    end_time TEXT NOT NULL,
                    duration_minutes INTEGER NOT NULL DEFAULT 45,
                    mode TEXT NOT NULL DEFAULT 'Online',
                    location_or_link TEXT,
                    topic TEXT,
                    max_students INTEGER NOT NULL DEFAULT 1,
                    price_inr INTEGER NOT NULL DEFAULT 0,
                    is_recurring_weekly INTEGER NOT NULL DEFAULT 0,
                    is_blocked INTEGER NOT NULL DEFAULT 0,
                    status TEXT NOT NULL DEFAULT 'AVAILABLE',
                    held_until TEXT,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (mentor_id) REFERENCES mentors(id) ON DELETE CASCADE
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_slots_mentor_date ON mentor_availability_slots(mentor_id, slot_date)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentor_bookings (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    slot_id INTEGER NOT NULL,
                    mentor_id INTEGER NOT NULL,
                    student_id INTEGER NOT NULL,
                    student_goal TEXT NOT NULL,
                    booking_status TEXT NOT NULL DEFAULT 'CONFIRMED',
                    price_inr INTEGER NOT NULL DEFAULT 0,
                    cancellation_reason TEXT,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (slot_id) REFERENCES mentor_availability_slots(id),
                    FOREIGN KEY (mentor_id) REFERENCES mentors(id),
                    FOREIGN KEY (student_id) REFERENCES users(id)
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_bookings_student ON mentor_bookings(student_id, booking_status)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS payment_methods_masked (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    method_type TEXT NOT NULL,
                    masked_label TEXT NOT NULL,
                    provider_hint TEXT,
                    is_default INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS payments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    booking_id INTEGER NOT NULL,
                    student_id INTEGER NOT NULL,
                    mentor_id INTEGER NOT NULL,
                    amount_inr INTEGER NOT NULL,
                    currency TEXT NOT NULL DEFAULT 'INR',
                    method TEXT NOT NULL,
                    status TEXT NOT NULL,
                    transaction_id TEXT NOT NULL UNIQUE,
                    refund_status TEXT NOT NULL DEFAULT 'NONE',
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (booking_id) REFERENCES mentor_bookings(id),
                    FOREIGN KEY (student_id) REFERENCES users(id),
                    FOREIGN KEY (mentor_id) REFERENCES mentors(id)
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_payments_txn ON payments(transaction_id)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS mentor_reviews (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    booking_id INTEGER NOT NULL UNIQUE,
                    mentor_id INTEGER NOT NULL,
                    student_id INTEGER NOT NULL,
                    rating INTEGER NOT NULL,
                    tags TEXT,
                    review_text TEXT NOT NULL,
                    is_anonymous INTEGER NOT NULL DEFAULT 0,
                    is_demo INTEGER NOT NULL DEFAULT 0,
                    is_hidden INTEGER NOT NULL DEFAULT 0,
                    mentor_reply TEXT,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (booking_id) REFERENCES mentor_bookings(id),
                    FOREIGN KEY (mentor_id) REFERENCES mentors(id),
                    FOREIGN KEY (student_id) REFERENCES users(id)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS review_reports (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    review_id INTEGER NOT NULL,
                    reporter_id INTEGER NOT NULL,
                    reason TEXT NOT NULL,
                    status TEXT NOT NULL DEFAULT 'OPEN',
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (review_id) REFERENCES mentor_reviews(id),
                    FOREIGN KEY (reporter_id) REFERENCES users(id)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS audit_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    actor_user_id INTEGER,
                    action TEXT NOT NULL,
                    target_type TEXT,
                    target_id TEXT,
                    details TEXT,
                    created_at TEXT NOT NULL
                )
            """);

            // Live Opportunity Engine columns & tables
            ensureColumn(conn, "opportunities", "external_id", "TEXT");
            ensureColumn(conn, "opportunities", "source_name", "TEXT DEFAULT 'Jodaan Curated Demo'");
            ensureColumn(conn, "opportunities", "apply_url", "TEXT");
            ensureColumn(conn, "opportunities", "mode", "TEXT DEFAULT 'UNKNOWN'");
            ensureColumn(conn, "opportunities", "stipend_min", "REAL DEFAULT 0");
            ensureColumn(conn, "opportunities", "stipend_max", "REAL DEFAULT 0");
            ensureColumn(conn, "opportunities", "currency", "TEXT DEFAULT 'INR'");
            ensureColumn(conn, "opportunities", "salary_text", "TEXT");
            ensureColumn(conn, "opportunities", "prize_text", "TEXT");
            ensureColumn(conn, "opportunities", "posted_at", "TEXT");
            ensureColumn(conn, "opportunities", "start_at", "TEXT");
            ensureColumn(conn, "opportunities", "end_at", "TEXT");
            ensureColumn(conn, "opportunities", "exp_min_years", "INTEGER DEFAULT 0");
            ensureColumn(conn, "opportunities", "exp_max_years", "INTEGER DEFAULT 0");
            ensureColumn(conn, "opportunities", "employment_type", "TEXT");
            ensureColumn(conn, "opportunities", "poster_image_url", "TEXT");
            ensureColumn(conn, "opportunities", "logo_image_url", "TEXT");
            ensureColumn(conn, "opportunities", "image_attribution", "TEXT");
            ensureColumn(conn, "opportunities", "raw_payload_hash", "TEXT");
            ensureColumn(conn, "opportunities", "first_seen_at", "TEXT");
            ensureColumn(conn, "opportunities", "last_seen_at", "TEXT");
            ensureColumn(conn, "opportunities", "last_fetched_at", "TEXT");
            ensureColumn(conn, "opportunities", "status", "TEXT DEFAULT 'ACTIVE'");
            ensureColumn(conn, "opportunities", "is_live", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(conn, "opportunities", "also_found_on", "TEXT");

            st.execute("CREATE INDEX IF NOT EXISTS idx_opp_source_ext ON opportunities(source_name, external_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_opp_deadline_type_status ON opportunities(deadline, type, status)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_opp_org ON opportunities(organization)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_opp_title ON opportunities(title)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS source_sync_runs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    source_name TEXT NOT NULL,
                    started_at TEXT NOT NULL,
                    finished_at TEXT,
                    fetched_count INTEGER NOT NULL DEFAULT 0,
                    inserted_count INTEGER NOT NULL DEFAULT 0,
                    updated_count INTEGER NOT NULL DEFAULT 0,
                    duplicate_count INTEGER NOT NULL DEFAULT 0,
                    expired_count INTEGER NOT NULL DEFAULT 0,
                    status TEXT NOT NULL,
                    error_message TEXT
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunity_sources_link (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    primary_opportunity_id INTEGER NOT NULL,
                    source_name TEXT NOT NULL,
                    external_id TEXT,
                    source_url TEXT NOT NULL,
                    attribution TEXT,
                    linked_at TEXT NOT NULL,
                    UNIQUE (primary_opportunity_id, source_name, source_url),
                    FOREIGN KEY (primary_opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS opportunity_eligibility (
                    opportunity_id INTEGER PRIMARY KEY,
                    eligible_branches TEXT NOT NULL DEFAULT 'UNKNOWN',
                    eligible_years TEXT NOT NULL DEFAULT 'UNKNOWN',
                    graduation_years TEXT NOT NULL DEFAULT 'UNKNOWN',
                    degree TEXT NOT NULL DEFAULT 'UNKNOWN',
                    min_cgpa REAL,
                    required_skills TEXT,
                    preferred_skills TEXT,
                    experience_text TEXT DEFAULT 'UNKNOWN',
                    location_requirement TEXT DEFAULT 'UNKNOWN',
                    remote_eligibility TEXT DEFAULT 'UNKNOWN',
                    team_size TEXT DEFAULT 'UNKNOWN',
                    documents_required TEXT DEFAULT 'UNKNOWN',
                    fee_required TEXT DEFAULT '0',
                    confidence_score REAL NOT NULL DEFAULT 0,
                    extraction_method TEXT NOT NULL DEFAULT 'RULE',
                    manual_override INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS eligibility_evidence (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    opportunity_id INTEGER NOT NULL,
                    field_name TEXT NOT NULL,
                    extracted_value TEXT NOT NULL,
                    confidence REAL NOT NULL DEFAULT 0,
                    evidence_snippet TEXT,
                    method TEXT NOT NULL DEFAULT 'RULE',
                    FOREIGN KEY (opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS company_watchlist (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    company_name TEXT NOT NULL,
                    ats_type TEXT NOT NULL,
                    board_token TEXT NOT NULL,
                    careers_url TEXT NOT NULL,
                    categories TEXT,
                    last_synced_at TEXT,
                    is_active INTEGER NOT NULL DEFAULT 1,
                    UNIQUE (ats_type, board_token)
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS permitted_feeds (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    feed_name TEXT NOT NULL,
                    feed_url TEXT NOT NULL UNIQUE,
                    feed_format TEXT NOT NULL,
                    owner_name TEXT,
                    permission_note TEXT NOT NULL,
                    attribution TEXT NOT NULL,
                    refresh_hours INTEGER NOT NULL DEFAULT 12,
                    last_synced_at TEXT,
                    is_active INTEGER NOT NULL DEFAULT 1
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS student_opportunity_feedback (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id INTEGER NOT NULL,
                    opportunity_id INTEGER NOT NULL,
                    action TEXT NOT NULL,
                    feature_snapshot TEXT,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
                    FOREIGN KEY (opportunity_id) REFERENCES opportunities(id) ON DELETE CASCADE
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_feedback_student ON student_opportunity_feedback(student_id, opportunity_id)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS ml_predictions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id INTEGER NOT NULL,
                    opportunity_id INTEGER NOT NULL,
                    priority_class TEXT NOT NULL,
                    priority_score INTEGER NOT NULL,
                    eligibility_status TEXT NOT NULL,
                    reasons_json TEXT,
                    predicted_at TEXT NOT NULL,
                    UNIQUE (student_id, opportunity_id)
                )
            """);

            // Avsar Simulator: Persistent Learning Plans & Milestones (additive, idempotent)
            st.execute("""
                CREATE TABLE IF NOT EXISTS learning_plans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    skill_name TEXT NOT NULL,
                    start_date TEXT NOT NULL,
                    target_date TEXT NOT NULL,
                    status TEXT NOT NULL DEFAULT 'ACTIVE',
                    related_opportunities_count INTEGER NOT NULL DEFAULT 0,
                    notes TEXT,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_learning_plans_user_status ON learning_plans(user_id, status)");

            st.execute("""
                CREATE TABLE IF NOT EXISTS learning_milestones (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    plan_id INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    due_date TEXT,
                    completed INTEGER NOT NULL DEFAULT 0,
                    sort_order INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (plan_id) REFERENCES learning_plans(id) ON DELETE CASCADE
                )
            """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_learning_milestones_plan ON learning_milestones(plan_id, sort_order)");

            // Role-Based Profile extensions
            ensureColumn(conn, "student_profiles", "headline", "TEXT");
            ensureColumn(conn, "student_profiles", "admission_year", "INTEGER DEFAULT 2024");
            ensureColumn(conn, "student_profiles", "graduation_year", "INTEGER DEFAULT 2028");
            ensureColumn(conn, "student_profiles", "cgpa", "REAL");
            ensureColumn(conn, "student_profiles", "percentage_10", "REAL");
            ensureColumn(conn, "student_profiles", "percentage_12", "REAL");
            ensureColumn(conn, "student_profiles", "status_badge", "TEXT DEFAULT 'Looking for Internship'");
            ensureColumn(conn, "student_profiles", "preferred_roles", "TEXT DEFAULT 'Backend, AI/ML'");
            ensureColumn(conn, "student_profiles", "preferred_mode", "TEXT DEFAULT 'Remote / Hybrid'");
            ensureColumn(conn, "student_profiles", "github_url", "TEXT");
            ensureColumn(conn, "student_profiles", "linkedin_url", "TEXT");
            ensureColumn(conn, "student_profiles", "portfolio_url", "TEXT");
            ensureColumn(conn, "student_profiles", "leetcode_url", "TEXT");
            ensureColumn(conn, "student_profiles", "resume_path", "TEXT");
            ensureColumn(conn, "student_profiles", "resume_updated_at", "TEXT");
            ensureColumn(conn, "student_profiles", "photo_path", "TEXT");
            ensureColumn(conn, "student_profiles", "cover_theme", "TEXT DEFAULT 'CRIMSON'");
            ensureColumn(conn, "student_profiles", "privacy_visibility", "TEXT DEFAULT 'PUBLIC'");
            ensureColumn(conn, "student_profiles", "share_cgpa", "INTEGER DEFAULT 0");
            ensureColumn(conn, "student_profiles", "show_mobile", "INTEGER DEFAULT 0");

            ensureColumn(conn, "mentor_profiles", "photo_path", "TEXT");
            ensureColumn(conn, "mentor_profiles", "cover_theme", "TEXT DEFAULT 'AMBER'");
            ensureColumn(conn, "mentor_profiles", "status_badge", "TEXT DEFAULT 'Available for Mentorship'");
            ensureColumn(conn, "mentor_profiles", "linkedin_url", "TEXT");
            ensureColumn(conn, "mentor_profiles", "scholar_url", "TEXT");
            ensureColumn(conn, "mentor_profiles", "portfolio_url", "TEXT");
            ensureColumn(conn, "mentor_profiles", "education", "TEXT");
            ensureColumn(conn, "mentor_profiles", "prep_instructions", "TEXT");
            ensureColumn(conn, "mentor_profiles", "branches_mentored", "TEXT DEFAULT 'CSE, IT, ECE'");
            ensureColumn(conn, "mentor_profiles", "levels_mentored", "TEXT DEFAULT '1st, 2nd, 3rd, 4th Year'");
            ensureColumn(conn, "mentor_profiles", "is_dual_role", "INTEGER DEFAULT 0");

            st.execute("""
                CREATE TABLE IF NOT EXISTS student_goals (
                    user_id INTEGER PRIMARY KEY,
                    career_goal TEXT,
                    preferred_roles TEXT,
                    preferred_mode TEXT,
                    preferred_cities TEXT,
                    updated_at TEXT,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS profile_privacy_settings (
                    user_id INTEGER PRIMARY KEY,
                    visibility TEXT NOT NULL DEFAULT 'PUBLIC',
                    show_mobile INTEGER NOT NULL DEFAULT 0,
                    share_cgpa INTEGER NOT NULL DEFAULT 0,
                    updated_at TEXT,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                )
            """);
        }
    }

    private static void ensureColumn(Connection conn, String table, String column, String definition) throws SQLException {
        boolean found = false;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    found = true;
                    break;
                }
            }
        }
        if (!found) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            }
        }
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return input;
        }
    }

    private static void seedDemoData(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        try {
            // 1. Colleges
            int gecJamui = insertCollege(conn, "Government Engineering College, Jamui", "Jamui", "Government");
            int bceBhagalpur = insertCollege(conn, "Bhagalpur College of Engineering", "Bhagalpur", "Government");
            int gceGaya = insertCollege(conn, "Gaya College of Engineering", "Gaya", "Government");
            int mitMuzaffarpur = insertCollege(conn, "Muzaffarpur Institute of Technology", "Muzaffarpur", "Government");
            int gecVaishali = insertCollege(conn, "Government Engineering College, Vaishali", "Vaishali", "Government");
            int nceNalanda = insertCollege(conn, "Nalanda College of Engineering", "Nalanda", "Government");

            // 2. Skills
            Map<String, Integer> sk = new HashMap<>();
            String[][] skillList = {
                {"Java", "Programming"}, {"DSA", "Core CS"}, {"React", "Frontend"},
                {"Node.js", "Backend"}, {"GenAI", "AI/ML"}, {"Python", "Programming"},
                {"Machine Learning", "AI/ML"}, {"Spring Boot", "Backend"}, {"SQL", "Database"},
                {"UI Design", "Design"}, {"Figma", "Design"}, {"Android", "Mobile"},
                {"Cloud Computing", "Cloud"}, {"Embedded Systems", "Hardware"}, {"IoT", "Hardware"},
                {"AutoCAD", "CAD/Core"}, {"MATLAB", "Simulation"}, {"Cybersecurity", "Security"},
                {"Git", "Tools"}, {"Communication", "Soft Skill"}
            };
            for (String[] s : skillList) {
                sk.put(s[0], insertSkill(conn, s[0], s[1]));
            }

            // 3. Users (Rahul + 12 students + 6 mentors + 1 admin)
            String demoPass = sha256("demo123");
            int rahulId = insertUser(conn, "Rahul Kumar", "rahul@gecjamui.ac.in", demoPass, "STUDENT", gecJamui);
            insertProfile(conn, rahulId, "CSE", 2, "Paid AI/ML or backend internship", "Hinglish", "Jamui",
                    "2nd year CSE student at GEC Jamui building Java, React & GenAI projects. Looking for a mentor and hackathon UI teammate.");
            addSkill(conn, rahulId, sk.get("Java"), "HAVE", "Advanced");
            addSkill(conn, rahulId, sk.get("DSA"), "HAVE", "Intermediate");
            addSkill(conn, rahulId, sk.get("React"), "HAVE", "Intermediate");
            addSkill(conn, rahulId, sk.get("Node.js"), "HAVE", "Intermediate");
            addSkill(conn, rahulId, sk.get("GenAI"), "HAVE", "Beginner");
            addSkill(conn, rahulId, sk.get("UI Design"), "NEED", "Beginner");
            addSkill(conn, rahulId, sk.get("Spring Boot"), "NEED", "Beginner");
            addSkill(conn, rahulId, sk.get("Java"), "OFFER", "Advanced");
            addSkill(conn, rahulId, sk.get("React"), "OFFER", "Intermediate");

            // Admin user
            int adminId = insertUser(conn, "Dr. Arvind Sinha", "admin@jodaan.bihar.edu", demoPass, "ADMIN", bceBhagalpur);

            // 12 more students across colleges & branches
            int ananyaId = insertUser(conn, "Ananya Kumari", "ananya@bcebhagalpur.ac.in", demoPass, "STUDENT", bceBhagalpur);
            insertProfile(conn, ananyaId, "CSE", 2, "Hackathon & frontend product design", "Hinglish", "Bhagalpur",
                    "UI/UX & Figma designer looking for strong Java/Backend teammates for Smart India Hackathon.");
            addSkill(conn, ananyaId, sk.get("UI Design"), "HAVE", "Advanced");
            addSkill(conn, ananyaId, sk.get("Figma"), "HAVE", "Advanced");
            addSkill(conn, ananyaId, sk.get("React"), "HAVE", "Beginner");
            addSkill(conn, ananyaId, sk.get("Java"), "NEED", "Beginner");
            addSkill(conn, ananyaId, sk.get("Node.js"), "NEED", "Beginner");
            addSkill(conn, ananyaId, sk.get("UI Design"), "OFFER", "Advanced");
            addSkill(conn, ananyaId, sk.get("Figma"), "OFFER", "Advanced");

            int vikashId = insertUser(conn, "Vikash Raj", "vikash@mitmuzaffarpur.ac.in", demoPass, "STUDENT", mitMuzaffarpur);
            insertProfile(conn, vikashId, "ECE", 3, "Embedded & IoT summer internship", "Hindi", "Muzaffarpur",
                    "ECE 3rd year working on smart agriculture sensors.");
            addSkill(conn, vikashId, sk.get("IoT"), "HAVE", "Intermediate");
            addSkill(conn, vikashId, sk.get("Embedded Systems"), "HAVE", "Intermediate");
            addSkill(conn, vikashId, sk.get("Python"), "NEED", "Beginner");
            addSkill(conn, vikashId, sk.get("IoT"), "OFFER", "Intermediate");

            int priyaId = insertUser(conn, "Priya Sharma", "priya@gcegaya.ac.in", demoPass, "STUDENT", gceGaya);
            insertProfile(conn, priyaId, "CSE", 3, "Backend & cloud internship", "English", "Gaya",
                    "Exploring Spring Boot microservices and AWS/Cloud.");
            addSkill(conn, priyaId, sk.get("Java"), "HAVE", "Intermediate");
            addSkill(conn, priyaId, sk.get("Spring Boot"), "HAVE", "Intermediate");
            addSkill(conn, priyaId, sk.get("SQL"), "HAVE", "Intermediate");
            addSkill(conn, priyaId, sk.get("Cloud Computing"), "NEED", "Beginner");
            addSkill(conn, priyaId, sk.get("Spring Boot"), "OFFER", "Intermediate");

            int amanId = insertUser(conn, "Aman Verma", "aman@ncenalanda.ac.in", demoPass, "STUDENT", nceNalanda);
            insertProfile(conn, amanId, "ME", 2, "Core CAD & robotics competition", "Hinglish", "Nalanda",
                    "Mechanical student interested in robotics and AutoCAD.");
            addSkill(conn, amanId, sk.get("AutoCAD"), "HAVE", "Intermediate");
            addSkill(conn, amanId, sk.get("MATLAB"), "HAVE", "Beginner");
            addSkill(conn, amanId, sk.get("Python"), "NEED", "Beginner");
            addSkill(conn, amanId, sk.get("AutoCAD"), "OFFER", "Intermediate");

            int snehaId = insertUser(conn, "Sneha Gupta", "sneha@gecvaishali.ac.in", demoPass, "STUDENT", gecVaishali);
            insertProfile(conn, snehaId, "CSE", 2, "AI/ML research internship", "Hinglish", "Vaishali",
                    "Python & ML enthusiast preparing for research programs.");
            addSkill(conn, snehaId, sk.get("Python"), "HAVE", "Intermediate");
            addSkill(conn, snehaId, sk.get("Machine Learning"), "HAVE", "Intermediate");
            addSkill(conn, snehaId, sk.get("UI Design"), "NEED", "Beginner");
            addSkill(conn, snehaId, sk.get("Python"), "OFFER", "Intermediate");

            int rohitId = insertUser(conn, "Rohit Singh", "rohit@gecjamui.ac.in", demoPass, "STUDENT", gecJamui);
            insertProfile(conn, rohitId, "EE", 3, "Gate & power systems research", "Hindi", "Jamui",
                    "Electrical 3rd year student.");
            addSkill(conn, rohitId, sk.get("MATLAB"), "HAVE", "Intermediate");
            addSkill(conn, rohitId, sk.get("DSA"), "NEED", "Beginner");

            int kiranId = insertUser(conn, "Kiran Kumari", "kiran@bcebhagalpur.ac.in", demoPass, "STUDENT", bceBhagalpur);
            insertProfile(conn, kiranId, "IT", 2, "Android app & hackathon", "Hinglish", "Bhagalpur",
                    "Building mobile apps for local Bihar services.");
            addSkill(conn, kiranId, sk.get("Android"), "HAVE", "Intermediate");
            addSkill(conn, kiranId, sk.get("Java"), "HAVE", "Intermediate");
            addSkill(conn, kiranId, sk.get("UI Design"), "NEED", "Beginner");
            addSkill(conn, kiranId, sk.get("Android"), "OFFER", "Intermediate");

            int deepakId = insertUser(conn, "Deepak Kumar", "deepak@gcegaya.ac.in", demoPass, "STUDENT", gceGaya);
            insertProfile(conn, deepakId, "CE", 3, "Smart city & GIS workshop", "Hindi", "Gaya",
                    "Civil engineering student interested in smart infrastructure.");
            addSkill(conn, deepakId, sk.get("AutoCAD"), "HAVE", "Intermediate");
            addSkill(conn, deepakId, sk.get("Communication"), "NEED", "Beginner");

            int nidhiId = insertUser(conn, "Nidhi Jha", "nidhi@mitmuzaffarpur.ac.in", demoPass, "STUDENT", mitMuzaffarpur);
            insertProfile(conn, nidhiId, "CSE", 4, "Full-stack placement & GenAI", "English", "Muzaffarpur",
                    "Final year CSE student mentoring juniors in DSA.");
            addSkill(conn, nidhiId, sk.get("DSA"), "HAVE", "Advanced");
            addSkill(conn, nidhiId, sk.get("React"), "HAVE", "Advanced");
            addSkill(conn, nidhiId, sk.get("Cloud Computing"), "NEED", "Intermediate");

            int saurabhId = insertUser(conn, "Saurabh Tiwari", "saurabh@ncenalanda.ac.in", demoPass, "STUDENT", nceNalanda);
            insertProfile(conn, saurabhId, "CSE", 1, "Learn Java and Git for first hackathon", "Hinglish", "Nalanda",
                    "First year CSE student eager to join a hackathon team.");
            addSkill(conn, saurabhId, sk.get("Git"), "HAVE", "Beginner");
            addSkill(conn, saurabhId, sk.get("Java"), "NEED", "Beginner");
            addSkill(conn, saurabhId, sk.get("DSA"), "NEED", "Beginner");

            int poojaId = insertUser(conn, "Pooja Yadav", "pooja@gecvaishali.ac.in", demoPass, "STUDENT", gecVaishali);
            insertProfile(conn, poojaId, "ECE", 2, "Cybersecurity & networking internship", "Hinglish", "Vaishali",
                    "Interested in ethical hacking and network security.");
            addSkill(conn, poojaId, sk.get("Cybersecurity"), "HAVE", "Intermediate");
            addSkill(conn, poojaId, sk.get("Python"), "HAVE", "Beginner");
            addSkill(conn, poojaId, sk.get("Cloud Computing"), "NEED", "Beginner");

            int harshId = insertUser(conn, "Harsh Vardhan", "harsh@gecjamui.ac.in", demoPass, "STUDENT", gecJamui);
            insertProfile(conn, harshId, "CSE", 3, "Paid AI/ML or backend internship", "Hinglish", "Jamui",
                    "Working on NLP and backend APIs.");
            addSkill(conn, harshId, sk.get("Python"), "HAVE", "Intermediate");
            addSkill(conn, harshId, sk.get("SQL"), "HAVE", "Intermediate");
            addSkill(conn, harshId, sk.get("GenAI"), "NEED", "Beginner");

            // 4. 6 Mentors (Seniors, Alumni, Faculty)
            int m1 = insertUser(conn, "Er. Aditya Narayan", "aditya.alumni@bcebhagalpur.ac.in", demoPass, "MENTOR", bceBhagalpur);
            insertProfile(conn, m1, "CSE", 4, "Mentor students in AI/ML & backend internships", "Hinglish", "Bhagalpur",
                    "BCE Alumni, SDE-2 at Bengaluru. Mentored 15+ Bihar students to paid internships.");
            insertMentor(conn, m1, "AI/ML, GenAI & Java Backend Internships", 5, 4, 4.9);
            addSkill(conn, m1, sk.get("Java"), "HAVE", "Expert");
            addSkill(conn, m1, sk.get("GenAI"), "HAVE", "Expert");
            addSkill(conn, m1, sk.get("DSA"), "HAVE", "Expert");
            addSkill(conn, m1, sk.get("Spring Boot"), "HAVE", "Expert");

            int m2 = insertUser(conn, "Prof. Meenakshi Verma", "meenakshi@mitmuzaffarpur.ac.in", demoPass, "MENTOR", mitMuzaffarpur);
            insertProfile(conn, m2, "CSE", 4, "Guide research papers and govt fellowships", "English", "Muzaffarpur",
                    "Assistant Professor (CSE) at MIT Muzaffarpur. Research mentor for AI & Data Science.");
            insertMentor(conn, m2, "Research Internships, AI/ML & Academic Writing", 9, 3, 4.8);
            addSkill(conn, m2, sk.get("Machine Learning"), "HAVE", "Expert");
            addSkill(conn, m2, sk.get("Python"), "HAVE", "Expert");
            addSkill(conn, m2, sk.get("GenAI"), "HAVE", "Advanced");

            int m3 = insertUser(conn, "Rishabh Anand", "rishabh.senior@gecjamui.ac.in", demoPass, "MENTOR", gecJamui);
            insertProfile(conn, m3, "CSE", 4, "Help 2nd year juniors crack hackathons", "Hinglish", "Jamui",
                    "Final year CSE at GEC Jamui, SIH Winner & Full-Stack intern.");
            insertMentor(conn, m3, "Hackathons, React, Node.js & DSA Prep", 2, 5, 4.7);
            addSkill(conn, m3, sk.get("React"), "HAVE", "Expert");
            addSkill(conn, m3, sk.get("Node.js"), "HAVE", "Expert");
            addSkill(conn, m3, sk.get("DSA"), "HAVE", "Advanced");

            int m4 = insertUser(conn, "Dr. Sanjay Prasad", "sanjay@gcegaya.ac.in", demoPass, "MENTOR", gceGaya);
            insertProfile(conn, m4, "ECE", 4, "Mentor IoT and hardware prototyping", "Hindi", "Gaya",
                    "Faculty Coordinator for Innovation Cell at GCE Gaya.");
            insertMentor(conn, m4, "IoT, Embedded Systems & Patent Filing", 11, 3, 4.6);
            addSkill(conn, m4, sk.get("IoT"), "HAVE", "Expert");
            addSkill(conn, m4, sk.get("Embedded Systems"), "HAVE", "Expert");

            int m5 = insertUser(conn, "Shreya Mishra", "shreya.alumni@ncenalanda.ac.in", demoPass, "MENTOR", nceNalanda);
            insertProfile(conn, m5, "CSE", 4, "UI/UX & Product Design mentorship", "Hinglish", "Nalanda",
                    "NCE Alumni, Product Designer. Helps engineering teams build clean UI.");
            insertMentor(conn, m5, "UI Design, Figma & Product Pitching", 4, 4, 4.8);
            addSkill(conn, m5, sk.get("UI Design"), "HAVE", "Expert");
            addSkill(conn, m5, sk.get("Figma"), "HAVE", "Expert");

            int m6 = insertUser(conn, "Manish Ranjan", "manish@gecvaishali.ac.in", demoPass, "MENTOR", gecVaishali);
            insertProfile(conn, m6, "IT", 4, "Cloud, Cybersecurity & Open Source", "English", "Vaishali",
                    "GSoC Contributor & Cloud Engineer.");
            insertMentor(conn, m6, "Cloud Computing, Git & Open Source", 4, 3, 4.7);
            addSkill(conn, m6, sk.get("Cloud Computing"), "HAVE", "Expert");
            addSkill(conn, m6, sk.get("Cybersecurity"), "HAVE", "Advanced");
            addSkill(conn, m6, sk.get("Git"), "HAVE", "Expert");

            // 5. Opportunities (16 realistic demo opportunities including 2 clearly marked scam demos)
            LocalDate today = LocalDate.now();

            int o1 = insertOpp(conn, "[DEMO] GenAI & Java Backend Summer Internship", "BharatTech Labs, Patna", "Internship",
                    "6-week paid internship building AI-powered student tools with Java, React, Node.js, and GenAI APIs. Stipend Rs 12,000/month.",
                    "Paid AI & Backend internship in Patna/Remote. Strong match if you know Java, React, and GenAI.",
                    "CSE,IT", 2, 4, today.plusDays(4).toString(), "Patna / Remote", true, 0,
                    "careers@bharattechlabs.in", "https://example.edu/demo/genai-intern", adminId);
            linkOppSkills(conn, o1, sk, "Java", "DSA", "React", "GenAI");

            int o2 = insertOpp(conn, "[DEMO] Backend Java & Node.js Developer Intern", "Mithila FinTech Pvt Ltd", "Internship",
                    "Work on REST APIs, SQL databases, and scalable backend services. Stipend Rs 10,000/month.",
                    "Great opportunity to learn backend development with a monthly stipend. Requires Java, Node.js, and SQL.",
                    "CSE,IT,ECE", 2, 4, today.plusDays(6).toString(), "Remote", true, 0,
                    "hr@mithilafintech.in", "https://example.edu/demo/backend-intern", adminId);
            linkOppSkills(conn, o2, sk, "Java", "Node.js", "SQL", "Git");

            int o3 = insertOpp(conn, "[DEMO] Bihar Smart Innovation Hackathon 2026", "DST Bihar & BCE Bhagalpur", "Hackathon",
                    "36-hour state-level inter-college hackathon solving agriculture, education, and civic problems. Prize pool Rs 1,50,000.",
                    "Statewide hackathon for Bihar engineering students. Team up with a Java/React developer and UI designer to apply.",
                    "ALL", 1, 4, today.plusDays(5).toString(), "Bhagalpur", false, 0,
                    "hackathon@bcebhagalpur.ac.in", "https://example.edu/demo/bihar-hackathon", adminId);
            linkOppSkills(conn, o3, sk, "React", "Java", "UI Design", "GenAI");

            int o4 = insertOpp(conn, "[DEMO] AICTE Pragati & Saksham Merit Scholarship", "AICTE / Govt of India", "Scholarship",
                    "Annual financial support of Rs 50,000 for eligible engineering students from Bihar technical institutions.",
                    "Government scholarship offering Rs 50,000/year for tuition and study expenses. Keep your income and bonafide certificates ready.",
                    "ALL", 1, 3, today.plusDays(12).toString(), "Online", true, 0,
                    "scholarship@aicte-india.org", "https://example.edu/demo/aicte-scholarship", adminId);
            linkOppSkills(conn, o4, sk, "Communication");

            int o5 = insertOpp(conn, "[DEMO] IIT Patna Summer Research Fellowship", "IIT Patna (CSE Dept)", "Research",
                    "8-week mentored research program in Machine Learning, NLP, and GenAI under IIT Patna faculty.",
                    "8-week faculty-mentored research fellowship at IIT Patna. Requires Python and Machine Learning fundamentals.",
                    "CSE,IT,ECE", 2, 3, today.plusDays(15).toString(), "Patna", false, 0,
                    "srf@iitp.ac.in", "https://example.edu/demo/iitp-research", adminId);
            linkOppSkills(conn, o5, sk, "Python", "Machine Learning", "GenAI");

            int o6 = insertOpp(conn, "[DEMO] Magadh CodeSprint Competitive Challenge", "GCE Gaya Coding Club", "Competition",
                    "Online DSA and problem-solving contest across Bihar engineering colleges. Top 10 get mentorship & goodies.",
                    "Free online competitive programming contest to test your DSA and Java problem-solving speed.",
                    "ALL", 1, 4, today.plusDays(3).toString(), "Online", true, 0,
                    "coding@gcegaya.ac.in", "https://example.edu/demo/codesprint", adminId);
            linkOppSkills(conn, o6, sk, "DSA", "Java");

            int o7 = insertOpp(conn, "[DEMO] Hands-on GenAI & RAG Bootcamp", "MIT Muzaffarpur Innovation Cell", "Workshop",
                    "2-day intensive workshop on building LLM apps, prompt engineering, and vector search.",
                    "2-day practical bootcamp on building LLM and RAG applications. Includes a free completion certificate.",
                    "CSE,IT,ECE", 1, 4, today.plusDays(9).toString(), "Muzaffarpur", false, 0,
                    "iic@mitmuzaffarpur.ac.in", "https://example.edu/demo/genai-bootcamp", adminId);
            linkOppSkills(conn, o7, sk, "GenAI", "Python", "Git");

            int o8 = insertOpp(conn, "[DEMO] Bihar Student Credit & Startup Seed Scheme", "Startup Bihar Cell", "Govt Scheme",
                    "Up to Rs 10 Lakh interest-free seed fund for student-led tech prototypes in Bihar colleges.",
                    "Bihar government seed funding program for student teams with an early tech prototype.",
                    "ALL", 2, 4, today.plusDays(20).toString(), "Patna / Online", true, 0,
                    "startup@bihar.gov.in", "https://example.edu/demo/startup-bihar", adminId);
            linkOppSkills(conn, o8, sk, "Communication", "UI Design");

            int o9 = insertOpp(conn, "[DEMO] IoT & Smart Krishi Hardware Internship", "Nalanda AgriTech Hub", "Internship",
                    "Build soil moisture and weather monitoring nodes using ESP32 and cloud dashboards.",
                    "Hardware and IoT internship for ECE/EE students with an Rs 8,000/month stipend.",
                    "ECE,EE,ME", 2, 4, today.plusDays(14).toString(), "Nalanda", false, 0,
                    "interns@nalandaagri.in", "https://example.edu/demo/iot-intern", adminId);
            linkOppSkills(conn, o9, sk, "IoT", "Embedded Systems", "Python");

            int o10 = insertOpp(conn, "[DEMO] Cloud & DevOps Foundation Cohort", "NPTEL / NASSCOM FutureSkills", "Workshop",
                    "4-week guided cloud computing and Docker/Git cohort with verified skill badge.",
                    "Free 4-week guided online cohort to learn Cloud Computing and Git with a verified badge.",
                    "CSE,IT,ECE", 2, 4, today.plusDays(18).toString(), "Online", true, 0,
                    "support@futureskills.in", "https://example.edu/demo/cloud-cohort", adminId);
            linkOppSkills(conn, o10, sk, "Cloud Computing", "Git");

            int o11 = insertOpp(conn, "[DEMO] Full-Stack React + Spring Boot Apprenticeship", "Patna Digital Services", "Internship",
                    "Build citizen service portals using React frontend and Java Spring Boot backend.",
                    "Hands-on apprenticeship building citizen service portals with React and Java Spring Boot.",
                    "CSE,IT", 2, 4, today.plusDays(11).toString(), "Patna", false, 0,
                    "tech@patnadigital.in", "https://example.edu/demo/fullstack", adminId);
            linkOppSkills(conn, o11, sk, "React", "Java", "Spring Boot", "SQL");

            int o12 = insertOpp(conn, "[DEMO] National Cyber Suraksha Ideathon", "CERT-In & Academia", "Hackathon",
                    "Solve real-world phishing, OTP fraud, and campus network security challenges.",
                    "National cybersecurity ideathon focused on phishing, OTP fraud, and network defense.",
                    "CSE,IT,ECE", 1, 4, today.plusDays(22).toString(), "Online", true, 0,
                    "ideathon@cybersuraksha.in", "https://example.edu/demo/cyber-ideathon", adminId);
            linkOppSkills(conn, o12, sk, "Cybersecurity", "Python");

            int o13 = insertOpp(conn, "[DEMO] UI/UX Designathon for Bharat", "Design4Bihar Community", "Competition",
                    "Design accessible mobile-first interfaces for rural Bihar education and health.",
                    "Portfolio-building designathon for UI/UX and Figma creators solving local Bihar challenges.",
                    "ALL", 1, 4, today.plusDays(16).toString(), "Online", true, 0,
                    "hello@design4bihar.org", "https://example.edu/demo/designathon", adminId);
            linkOppSkills(conn, o13, sk, "UI Design", "Figma");

            int o14 = insertOpp(conn, "[DEMO] Smart CAD & EV Mobility Workshop", "BCE Mechanical Society", "Workshop",
                    "3-day hands-on AutoCAD and MATLAB simulation workshop for EV chassis design.",
                    "3-day hands-on AutoCAD and MATLAB workshop for Mechanical and Electrical students.",
                    "ME,EE,CE", 2, 4, today.plusDays(19).toString(), "Bhagalpur", false, 0,
                    "mech@bcebhagalpur.ac.in", "https://example.edu/demo/ev-workshop", adminId);
            linkOppSkills(conn, o14, sk, "AutoCAD", "MATLAB");

            // 2 Clearly Fake / Scam Demo Opportunities (for Scam Shield testing & awareness)
            int o15 = insertOpp(conn, "[SCAM DEMO] Guaranteed Google/MNC Internship - Pay Rs 1,570", "FastTrack Career Hub (Unverified)", "Internship",
                    "Guaranteed MNC internship with Rs 45,000 stipend! Pay Rs 1,570 registration and training enrolment fee today via UPI to confirm your seat immediately.",
                    "WARNING: Demo scam listing demanding an Rs 1,570 enrolment fee. Test this in Scam Shield.",
                    "ALL", 1, 4, today.plusDays(2).toString(), "Remote", true, 1570,
                    "fasttrack.hr99@gmail.com", "http://unverified-demo-scam.example", adminId);
            linkOppSkills(conn, o15, sk, "Java", "Python");

            int o16 = insertOpp(conn, "[SCAM DEMO] Urgent Work From Home Internship - Share OTP", "QuickEarn India", "Internship",
                    "Earn Rs 60,000 per month from home with no interview! Send bank details, OTP verification, and Rs 2,500 refundable security deposit urgently.",
                    "WARNING: Demo scam listing demanding an OTP and refundable security deposit.",
                    "ALL", 1, 4, today.plusDays(1).toString(), "Remote", true, 2500,
                    "quickearn.jobs@yahoo.com", "http://unverified-otp-scam.example", adminId);
            linkOppSkills(conn, o16, sk, "Communication");

            // 6. Resources (10+ across colleges)
            int r1 = insertResource(conn, bceBhagalpur, "Dr. R. K. Verma — GenAI & LLM Guest Session", "Faculty Session",
                    "2-hour interactive faculty expert session on building GenAI apps for Bihar college students.", 40,
                    today.plusDays(3).toString(), today.plusDays(30).toString(), "AVAILABLE");
            int r2 = insertResource(conn, mitMuzaffarpur, "NVIDIA GPU & Deep Learning Lab Seats", "Lab Equipment",
                    "10 remote/on-campus lab workstation seats with RTX GPUs for student ML projects.", 10,
                    today.plusDays(1).toString(), today.plusDays(45).toString(), "AVAILABLE");
            int r3 = insertResource(conn, gceGaya, "IoT & ESP32 Robotics Prototyping Kit", "Lab Equipment",
                    "Borrow sensor kits, Arduino/ESP32 boards, and multimeters for inter-college hackathons.", 8,
                    today.plusDays(2).toString(), today.plusDays(25).toString(), "AVAILABLE");
            int r4 = insertResource(conn, nceNalanda, "NCE Seminar Hall (150 Seats, Projector)", "Seminar Hall",
                    "Available for inter-college coding contests, orientation, and tech talks.", 1,
                    today.plusDays(5).toString(), today.plusDays(60).toString(), "AVAILABLE");
            int r5 = insertResource(conn, gecJamui, "DSA & System Design Prep Book Bundle", "Library Books",
                    "15 reference books (CLRS, Cracking the Coding Interview, Designing Data-Intensive Apps).", 15,
                    today.plusDays(1).toString(), today.plusDays(40).toString(), "AVAILABLE");
            int r6 = insertResource(conn, gecVaishali, "Figma & UI/UX Bootcamp Workshop Seats", "Workshop Seats",
                    "20 reserved seats for partner college students in weekend UI/UX design workshop.", 20,
                    today.plusDays(4).toString(), today.plusDays(20).toString(), "AVAILABLE");
            int r7 = insertResource(conn, bceBhagalpur, "AWS Academy Cloud Sandbox Access", "Online Course Access",
                    "Cloud sandbox credits and guided lab access for 25 students across Bihar colleges.", 25,
                    today.plusDays(1).toString(), today.plusDays(90).toString(), "AVAILABLE");
            int r8 = insertResource(conn, mitMuzaffarpur, "Prof. Meenakshi — Research Paper Review Clinic", "Faculty Session",
                    "1-on-1 guidance on IEEE/Scopus paper writing and IIT fellowship SOP review.", 12,
                    today.plusDays(2).toString(), today.plusDays(35).toString(), "AVAILABLE");
            int r9 = insertResource(conn, gceGaya, "GATE & Competitive Coding Video Library", "Online Course Access",
                    "Shared institutional access to recorded DSA, OS, DBMS, and aptitude lectures.", 50,
                    today.plusDays(1).toString(), today.plusDays(120).toString(), "AVAILABLE");
            int r10 = insertResource(conn, nceNalanda, "3D Printer & CAD Fabrication Slot", "Lab Equipment",
                    "Prototype enclosure printing slots for hardware hackathon teams.", 5,
                    today.plusDays(3).toString(), today.plusDays(30).toString(), "AVAILABLE");

            // 7. Sample Applications (for Rahul & Admin LineChart)
            insertApplication(conn, rahulId, o6, "APPLIED", today.minusDays(2).toString());
            insertApplication(conn, rahulId, o3, "SAVED", today.minusDays(1).toString());
            insertApplication(conn, ananyaId, o3, "APPLIED", today.minusDays(4).toString());
            insertApplication(conn, ananyaId, o13, "APPLIED", today.minusDays(3).toString());
            insertApplication(conn, priyaId, o2, "APPLIED", today.minusDays(5).toString());
            insertApplication(conn, snehaId, o5, "APPLIED", today.minusDays(3).toString());
            insertApplication(conn, vikashId, o9, "APPLIED", today.minusDays(1).toString());
            insertApplication(conn, kiranId, o1, "APPLIED", today.toString());

            // 8. Sample Match Requests
            insertMatchRequest(conn, rahulId, m1, "Mentor Guidance",
                    "Hello Sir, I am a 2nd-year CSE student at GEC Jamui looking for a roadmap to a paid AI/ML internship.",
                    "PENDING", today.minusDays(1).toString());
            insertMatchRequest(conn, ananyaId, rahulId, "Hackathon Teammate",
                    "Hi Rahul, I saw your Java & React skills. Let's team up for Bihar Smart Innovation Hackathon!",
                    "PENDING", today.toString());

            // 9. Sample Resource Requests
            insertResourceRequest(conn, r2, rahulId, "Need GPU lab access for GenAI RAG project demo",
                    today.plusDays(5).toString(), "PENDING", today.minusDays(1).toString());
            insertResourceRequest(conn, r6, ananyaId, "Attending UI/UX bootcamp with GEC Jamui team",
                    today.plusDays(7).toString(), "APPROVED", today.minusDays(2).toString());

            // 10. Achievements
            insertAchievement(conn, rahulId, "Smart Bihar Ideathon — Top 10 Finalist", "Hackathon",
                    "DST Bihar", today.minusDays(45).toString(), "https://example.edu/proof/rahul-ideathon", true);
            insertAchievement(conn, rahulId, "Jodaan Prototype — Inter-College Opportunity Engine", "Project",
                    "GEC Jamui CSE Club", today.minusDays(10).toString(), "https://github.com/rahul/jodaan-demo", true);
            insertAchievement(conn, rahulId, "250+ DSA Problems Solved (Java)", "Coding",
                    "LeetCode / CodeStudio", today.minusDays(5).toString(), "https://example.edu/proof/dsa-250", false);
            insertAchievement(conn, ananyaId, "Design4Bihar UI Challenge Winner", "Hackathon",
                    "BCE Bhagalpur", today.minusDays(20).toString(), "https://example.edu/proof/ananya-ui", true);
            insertAchievement(conn, priyaId, "Spring Boot Microservices Certificate", "Certificate",
                    "NPTEL", today.minusDays(30).toString(), "https://example.edu/proof/priya-nptel", true);
            insertAchievement(conn, vikashId, "Smart Krishi IoT Sensor Node", "Project",
                    "MIT Muzaffarpur", today.minusDays(15).toString(), "https://example.edu/proof/vikash-iot", true);

            // 11. Notifications
            insertNotification(conn, rahulId, "New 90%+ Match Found",
                    "GenAI & Java Backend Summer Internship deadline is in 4 days.", false, today.toString());
            insertNotification(conn, rahulId, "Teammate Invite",
                    "Ananya Kumari (UI Design, BCE Bhagalpur) sent you a hackathon team request.", false, today.toString());
            insertNotification(conn, rahulId, "Scam Alert",
                    "Never pay Rs 1,570 or share an OTP for any internship.", false, today.minusDays(1).toString());

            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
        seedOpportunitySourcesAndImports(conn);
        seedTrustGateDemoData(conn);
        seedLiveEngineConfig(conn);
    }

    /** Add the extra catalog to seeded installations without changing dates, status or saved listings. */
    private static void ensureDemoOpportunities(Connection conn) throws SQLException {
        int adminId = findUserIdByEmail(conn, "admin@jodaan.bihar.edu");
        if (adminId < 0) return;
        String base = "https://example.edu/demo/";
        Set<String> existing = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT source_url FROM opportunities
                WHERE created_by = ? AND is_live = 0 AND source_name = 'Jodaan Curated Demo'
                  AND title LIKE '[DEMO] %' AND source_url LIKE ?
                """)) {
            ps.setInt(1, adminId);
            ps.setString(2, base + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) existing.add(rs.getString(1));
            }
        }
        if (existing.isEmpty()) return;

        List<String[]> rows;
        try {
            rows = CsvReader.readFromResource("/com/rahul/jodaan/data/demo_opportunities.csv");
        } catch (IOException e) {
            throw new SQLException("Could not read the demo opportunities", e);
        }
        Map<String, Integer> skills = new HashMap<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name FROM skills")) {
            while (rs.next()) skills.put(rs.getString("name"), rs.getInt("id"));
        }
        LocalDate today = LocalDate.now();
        conn.setAutoCommit(false);
        try {
            for (int i = 1; i < rows.size(); i++) {
                String[] row = rows.get(i);
                if (row.length != 9) throw new SQLException("Invalid demo opportunity at line " + (i + 1));
                String url = base + row[0];
                if (!existing.add(url)) continue;
                String type = row[1], title = row[2], organization = row[3], location = row[4];
                String deadline = today.plusDays(Integer.parseInt(row[5])).toString();
                String summary = row[6], description = row[7];
                int id = insertOpp(conn, "[DEMO] " + title, organization, type, description, summary,
                        "All Branches", 1, 4, deadline, location, "Remote".equals(location), 0, null, url, adminId);
                linkOppSkills(conn, id, skills, row[8].split("\\|"));
            }
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    private static void seedOpportunitySourcesAndImports(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        try {
            LocalDate today = LocalDate.now();
            String now = today.toString();

            // 23 Trusted Opportunity Sources across 4 categories
            int unstop = insertSource(conn, "Unstop", "Hackathons & Competitions", "College hackathons, case competitions, and hiring challenges",
                    "https://unstop.com", "CSV import", "High", "Hackathon, Competition, Internship", now, 2,
                    "Popular among Indian engineering students for national hackathons.");
            int devpost = insertSource(conn, "Devpost", "Hackathons & Competitions", "Global and MLH student hackathons",
                    "https://devpost.com", "JSON import", "High", "Hackathon", now, 1,
                    "Great for building international project portfolios.");
            int devfolio = insertSource(conn, "Devfolio", "Hackathons & Competitions", "Indian developer & Web3/AI hackathons",
                    "https://devfolio.co", "CSV import", "High", "Hackathon", now, 1,
                    "Widely used by Indian college hackathon organizers.");
            insertSource(conn, "HackerEarth", "Hackathons & Competitions", "Coding challenges and developer hiring contests",
                    "https://www.hackerearth.com", "Link only", "High", "Competition, Hackathon", null, 0,
                    "Check coding challenges directly on the official portal.");
            insertSource(conn, "HackerRank", "Hackathons & Competitions", "DSA practice, certifications, and coding contests",
                    "https://www.hackerrank.com", "Link only", "High", "Competition", null, 0,
                    "Verify your Java, SQL, and Problem Solving badges.");
            insertSource(conn, "MLH", "Hackathons & Competitions", "Major League Hacking weekend student events",
                    "https://mlh.io", "Link only", "High", "Hackathon", null, 0,
                    "Beginner-friendly global student hackathon league.");
            insertSource(conn, "Kaggle Competitions", "Hackathons & Competitions", "Data science and Machine Learning competitions",
                    "https://www.kaggle.com/competitions", "Link only", "High", "Competition, Research", null, 0,
                    "Best platform for AI/ML notebooks and datasets.");

            int internshala = insertSource(conn, "Internshala", "Internships", "Verified student internships across India",
                    "https://internshala.com", "CSV import", "Medium", "Internship", now, 1,
                    "Filter out unpaid roles and verify company profiles carefully.");
            int aicteIntern = insertSource(conn, "AICTE National Internship Portal", "Internships", "Government-approved engineering internships",
                    "https://internship.aicte-india.org", "CSV import", "High", "Internship", now, 1,
                    "Official AICTE portal — zero fees and recognized for college credits.");
            int pmIntern = insertSource(conn, "PM Internship Scheme", "Internships", "Top corporate internships under Govt of India scheme",
                    "https://pminternship.mca.gov.in", "Link only", "High", "Internship", null, 0,
                    "Apply only through the official .gov.in portal.");
            insertSource(conn, "Wellfound", "Internships", "Startup internships and early-stage product roles",
                    "https://wellfound.com", "Link only", "Medium", "Internship, Job", null, 0,
                    "Strong for React, Node.js, and GenAI startup roles.");
            insertSource(conn, "LinkedIn Jobs", "Internships", "Industry internships and alumni referrals",
                    "https://www.linkedin.com/jobs", "Link only", "Medium", "Internship, Job", null, 0,
                    "Always verify recruiter domain before sharing personal details.");
            insertSource(conn, "Company career pages", "Internships", "Direct applications to engineering teams",
                    "https://careers.google.com", "Manual entry", "High", "Internship, Job", null, 0,
                    "Highest trust — apply directly on company websites.");

            insertSource(conn, "Naukri Campus", "Jobs & Fresher Roles", "Fresher software and core engineering drives",
                    "https://www.naukri.com/campus", "Link only", "Medium", "Job, Internship", null, 0,
                    "Useful for off-campus fresher drives; beware third-party calls.");
            insertSource(conn, "Indeed India", "Jobs & Fresher Roles", "Entry-level tech and regional Bihar roles",
                    "https://in.indeed.com", "Link only", "Medium", "Job", null, 0,
                    "Cross-check company email domain before interviews.");
            insertSource(conn, "Foundit", "Jobs & Fresher Roles", "Graduate engineering trainee listings",
                    "https://www.foundit.in", "Link only", "Medium", "Job", null, 0,
                    "Verify job postings directly on the employer website.");
            insertSource(conn, "Cutshort", "Jobs & Fresher Roles", "Tech startup hiring for Java, React, and AI",
                    "https://cutshort.io", "Link only", "Medium", "Job, Internship", null, 0,
                    "Skill-first matching for product startups.");
            insertSource(conn, "Instahyre", "Jobs & Fresher Roles", "Curated product engineering roles",
                    "https://www.instahyre.com", "Link only", "Medium", "Job", null, 0,
                    "Best for final-year students with strong DSA profiles.");
            insertSource(conn, "National Career Service", "Jobs & Fresher Roles", "Ministry of Labour & Employment job portal",
                    "https://www.ncs.gov.in", "Link only", "High", "Job, Workshop", null, 0,
                    "Official Government of India career portal.");

            int nsp = insertSource(conn, "National Scholarship Portal", "Scholarships & Govt", "Central and state merit scholarships",
                    "https://scholarships.gov.in", "CSV import", "High", "Scholarship", now, 1,
                    "Keep bonafide certificate and income proof ready.");
            insertSource(conn, "MyGov", "Scholarships & Govt", "National innovation challenges and student quizzes",
                    "https://www.mygov.in", "Link only", "High", "Competition, Govt Scheme", null, 0,
                    "Official Government of India citizen engagement portal.");
            insertSource(conn, "AICTE", "Scholarships & Govt", "Pragati, Saksham, and Swanath technical schemes",
                    "https://www.aicte-india.org", "Link only", "High", "Scholarship, Workshop", null, 0,
                    "Official technical education scholarships for Bihar students.");
            int biharGov = insertSource(conn, "Bihar government student schemes", "Scholarships & Govt", "Student Credit Card, Startup Bihar, and DST grants",
                    "https://state.bihar.gov.in", "Manual entry", "High", "Govt Scheme, Scholarship", now, 1,
                    "State-level support for Bihar college students.");

            // Sample Imported Opportunities (clearly demo snapshots, including duplicate pair Unstop + Devfolio)
            String dupKey = "bihar smart innovation hackathon 2026|dst bihar bce bhagalpur|" + today.plusDays(5);
            insertImportedOpp(conn, unstop, "UN-2026-01", "Bihar Smart Innovation Hackathon 2026", "DST Bihar & BCE Bhagalpur",
                    "Hackathon", "36-hour state-level inter-college hackathon solving Bihar civic and agri challenges.",
                    "React, Java, UI Design, GenAI", "ALL", 1, 4, "Bhagalpur", false, 150000, 0,
                    today.plusDays(5).toString(), now, 420, "https://unstop.com/demo/bihar-hackathon", now, dupKey, true, "Unstop, Devfolio");
            insertImportedOpp(conn, devfolio, "DF-2026-09", "Bihar Smart Innovation Hackathon 2026", "DST Bihar & BCE Bhagalpur",
                    "Hackathon", "Duplicate snapshot imported from Devfolio to demonstrate cross-platform deduplication.",
                    "React, Java, UI Design, GenAI", "ALL", 1, 4, "Bhagalpur", false, 150000, 0,
                    today.plusDays(5).toString(), now, 310, "https://devfolio.co/demo/bihar-hackathon", now, dupKey, false, "Unstop, Devfolio");

            insertImportedOpp(conn, unstop, "UN-2026-02", "CodeBharat GenAI Challenge", "Unstop Community",
                    "Competition", "Build practical LLM and RAG prototypes for Indian regional languages.",
                    "GenAI, Python, Java", "CSE,IT,ECE", 1, 4, "Online", true, 50000, 0,
                    today.plusDays(7).toString(), now, 890, "https://unstop.com/demo/codebharat", now,
                    "codebharat genai challenge|unstop community|" + today.plusDays(7), true, "Unstop");

            insertImportedOpp(conn, devpost, "DP-2026-04", "Global AI for Education Hack", "Devpost & EdTech Labs",
                    "Hackathon", "Online weekend hackathon building accessible study tools.",
                    "React, Node.js, GenAI", "ALL", 1, 4, "Online", true, 75000, 0,
                    today.plusDays(10).toString(), now, 650, "https://devpost.com/demo/ai-edu", now,
                    "global ai for education hack|devpost edtech labs|" + today.plusDays(10), true, "Devpost");

            insertImportedOpp(conn, aicteIntern, "AICTE-101", "Patna Smart City Backend Intern", "Patna Digital Cell",
                    "Internship", "6-week AICTE-verified Java & SQL internship on citizen service portals.",
                    "Java, Spring Boot, SQL", "CSE,IT", 2, 4, "Patna", false, 10000, 0,
                    today.plusDays(6).toString(), now, 180, "https://internship.aicte-india.org/demo/patna", now,
                    "patna smart city backend intern|patna digital cell|" + today.plusDays(6), true, "AICTE National Internship Portal");

            insertImportedOpp(conn, internshala, "IS-309", "React & Node.js Product Intern", "Mithila Tech Solutions",
                    "Internship", "Remote full-stack internship building student analytics dashboards.",
                    "React, Node.js, Git", "CSE,IT,ECE", 2, 4, "Remote", true, 12000, 0,
                    today.plusDays(8).toString(), now, 240, "https://internshala.com/demo/mithila", now,
                    "react node js product intern|mithila tech solutions|" + today.plusDays(8), true, "Internshala");

            insertImportedOpp(conn, nsp, "NSP-2026", "Central Sector Engineering Merit Scholarship", "National Scholarship Portal",
                    "Scholarship", "Annual financial scholarship for meritorious Bihar engineering undergraduates.",
                    "Communication", "ALL", 1, 3, "Online", true, 50000, 0,
                    today.plusDays(14).toString(), now, 1200, "https://scholarships.gov.in/demo/merit", now,
                    "central sector engineering merit scholarship|national scholarship portal|" + today.plusDays(14), true, "National Scholarship Portal");

            insertImportedOpp(conn, biharGov, "BR-SEED-26", "Startup Bihar Student Prototype Grant", "Department of Industries, Bihar",
                    "Govt Scheme", "Seed support up to Rs 10 Lakh for student prototypes built in Bihar colleges.",
                    "Java, UI Design, Communication", "ALL", 2, 4, "Patna", false, 100000, 0,
                    today.plusDays(21).toString(), now, 95, "https://state.bihar.gov.in/demo/seed", now,
                    "startup bihar student prototype grant|department of industries bihar|" + today.plusDays(21), true, "Bihar government student schemes");

            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    private static int insertSource(Connection conn, String name, String category, String bestFor, String url,
                                    String accessMethod, String trustLevel, String typicalTypes,
                                    String lastImportedAt, int importedCount, String notes) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO opportunity_sources(name, category, best_for, official_url, access_method, trust_level, typical_types, last_imported_at, imported_count, notes) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, category);
            ps.setString(3, bestFor);
            ps.setString(4, url);
            ps.setString(5, accessMethod);
            ps.setString(6, trustLevel);
            ps.setString(7, typicalTypes);
            ps.setString(8, lastImportedAt);
            ps.setInt(9, importedCount);
            ps.setString(10, notes);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void insertImportedOpp(Connection conn, int sourceId, String extId, String title, String org,
                                          String type, String desc, String skills, String branches,
                                          int minY, int maxY, String loc, boolean remote, double stipend, double fee,
                                          String deadline, String posted, int applicants, String url, String importedAt,
                                          String dupGroup, boolean primary, String alsoFoundOn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO imported_opportunities(source_id, external_id, title, organization, type, description, skills, " +
                        "eligible_branches, min_year, max_year, location, is_remote, stipend_amount, fee_amount, deadline, " +
                        "posted_date, applicants_count, source_url, imported_at, duplicate_group_id, is_primary, also_found_on) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, sourceId);
            ps.setString(2, extId);
            ps.setString(3, title);
            ps.setString(4, org);
            ps.setString(5, type);
            ps.setString(6, desc);
            ps.setString(7, skills);
            ps.setString(8, branches);
            ps.setInt(9, minY);
            ps.setInt(10, maxY);
            ps.setString(11, loc);
            ps.setInt(12, remote ? 1 : 0);
            ps.setDouble(13, stipend);
            ps.setDouble(14, fee);
            ps.setString(15, deadline);
            ps.setString(16, posted);
            ps.setInt(17, applicants);
            ps.setString(18, url);
            ps.setString(19, importedAt);
            ps.setString(20, dupGroup);
            ps.setInt(21, primary ? 1 : 0);
            ps.setString(22, alsoFoundOn);
            ps.executeUpdate();
        }
    }

    private static void ensureStudentRosterEntry(Connection conn, String collegeName, String regNo,
                                                 String fullName, String email, String branch, int year, String section) throws SQLException {
        int collegeId = -1;
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM colleges WHERE LOWER(name) = LOWER(?) LIMIT 1")) {
            ps.setString(1, collegeName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) collegeId = rs.getInt(1);
            }
        }
        if (collegeId <= 0) return;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM student_roster WHERE college_id = ? AND registration_number = ? LIMIT 1")) {
            ps.setInt(1, collegeId);
            ps.setString(2, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return;
            }
        }
        insertRoster(conn, collegeId, regNo, fullName, email, branch, year, section, "", "ACTIVE",
                java.time.LocalDate.now().toString());
    }

    private static void ensureAll38BeuColleges(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM colleges")) {
            if (rs.next() && rs.getInt(1) >= 38) return;
        }
        java.util.List<String> beuColleges = com.rahul.jodaan.util.CollegeMarquee.loadColleges();
        for (String name : beuColleges) {
            boolean exists = false;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id FROM colleges WHERE LOWER(name) = LOWER(?) OR (LOWER(name) LIKE 'nalanda college of engineering%' AND LOWER(?) LIKE 'nalanda college of engineering%')")) {
                ps.setString(1, name);
                ps.setString(2, name);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) exists = true;
                }
            }
            if (!exists) {
                insertCollege(conn, name, inferDistrict(name), "Government");
            }
        }
    }

    private static String inferDistrict(String collegeName) {
        int comma = collegeName.lastIndexOf(',');
        if (comma >= 0 && comma + 1 < collegeName.length()) {
            return collegeName.substring(comma + 1).trim();
        }
        String[] parts = collegeName.split("\\s+");
        return parts.length > 0 ? parts[0] : "Bihar";
    }

    private static int insertCollege(Connection conn, String name, String district, String type) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO colleges(name, district, type) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, district);
            ps.setString(3, type);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int insertSkill(Connection conn, String name, String category) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO skills(name, category) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, category);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int insertUser(Connection conn, String name, String email, String passHash, String role, int collegeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users(name, email, password_hash, role, college_id) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, passHash);
            ps.setString(4, role);
            ps.setInt(5, collegeId);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void insertProfile(Connection conn, int userId, String branch, int year, String goal,
                                      String language, String district, String bio) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO student_profiles(user_id, branch, year, goal, language, district, bio) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, branch);
            ps.setInt(3, year);
            ps.setString(4, goal);
            ps.setString(5, language);
            ps.setString(6, district);
            ps.setString(7, bio);
            ps.executeUpdate();
        }
    }

    private static void addSkill(Connection conn, int userId, int skillId, String type, String proficiency) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO user_skills(user_id, skill_id, skill_type, proficiency) VALUES (?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setInt(2, skillId);
            ps.setString(3, type);
            ps.setString(4, proficiency);
            ps.executeUpdate();
        }
    }

    private static int insertOpp(Connection conn, String title, String org, String type, String desc,
                                 String hinglish, String branches, int minYear, int maxYear,
                                 String deadline, String location, boolean remote, double fee,
                                 String email, String url, int createdBy) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO opportunities(title, organization, type, description, hinglish_summary, " +
                        "eligible_branches, min_year, max_year, deadline, location, is_remote, fee_amount, " +
                        "contact_email, source_url, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, org);
            ps.setString(3, type);
            ps.setString(4, desc);
            ps.setString(5, hinglish);
            ps.setString(6, branches);
            ps.setInt(7, minYear);
            ps.setInt(8, maxYear);
            ps.setString(9, deadline);
            ps.setString(10, location);
            ps.setInt(11, remote ? 1 : 0);
            ps.setDouble(12, fee);
            ps.setString(13, email);
            ps.setString(14, url);
            ps.setInt(15, createdBy);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void linkOppSkills(Connection conn, int oppId, Map<String, Integer> sk, String... skillNames) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO opportunity_skills(opportunity_id, skill_id, importance) VALUES (?, ?, ?)")) {
            for (String s : skillNames) {
                Integer id = sk.get(s);
                if (id != null) {
                    ps.setInt(1, oppId);
                    ps.setInt(2, id);
                    ps.setString(3, "REQUIRED");
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private static void insertMentor(Connection conn, int userId, String expertise, int expYears, int slots, double rating) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO mentors(user_id, expertise, experience_years, available_slots, rating) VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, expertise);
            ps.setInt(3, expYears);
            ps.setInt(4, slots);
            ps.setDouble(5, rating);
            ps.executeUpdate();
        }
    }

    private static int insertResource(Connection conn, int collegeId, String title, String category,
                                      String desc, int qty, String from, String to, String status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO resources(college_id, title, category, description, quantity, available_from, available_to, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, collegeId);
            ps.setString(2, title);
            ps.setString(3, category);
            ps.setString(4, desc);
            ps.setInt(5, qty);
            ps.setString(6, from);
            ps.setString(7, to);
            ps.setString(8, status);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void insertApplication(Connection conn, int userId, int oppId, String status, String date) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO applications(user_id, opportunity_id, status, applied_at) VALUES (?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setInt(2, oppId);
            ps.setString(3, status);
            ps.setString(4, date);
            ps.executeUpdate();
        }
    }

    private static void insertMatchRequest(Connection conn, int senderId, int receiverId, String purpose,
                                           String message, String status, String createdAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO match_requests(sender_id, receiver_id, purpose, message, status, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, senderId);
            ps.setInt(2, receiverId);
            ps.setString(3, purpose);
            ps.setString(4, message);
            ps.setString(5, status);
            ps.setString(6, createdAt);
            ps.executeUpdate();
        }
    }

    private static void insertResourceRequest(Connection conn, int resId, int reqId, String purpose,
                                              String date, String status, String createdAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO resource_requests(resource_id, requester_id, purpose, requested_date, status, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, resId);
            ps.setInt(2, reqId);
            ps.setString(3, purpose);
            ps.setString(4, date);
            ps.setString(5, status);
            ps.setString(6, createdAt);
            ps.executeUpdate();
        }
    }

    private static void insertAchievement(Connection conn, int userId, String title, String type,
                                          String org, String date, String proofUrl, boolean verified) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO achievements(user_id, title, type, organization, achievement_date, proof_url, verified) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, title);
            ps.setString(3, type);
            ps.setString(4, org);
            ps.setString(5, date);
            ps.setString(6, proofUrl);
            ps.setInt(7, verified ? 1 : 0);
            ps.executeUpdate();
        }
    }

    private static void insertNotification(Connection conn, int userId, String title, String message,
                                           boolean isRead, String createdAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO notifications(user_id, title, message, is_read, created_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, title);
            ps.setString(3, message);
            ps.setInt(4, isRead ? 1 : 0);
            ps.setString(5, createdAt);
            ps.executeUpdate();
        }
    }

    private static void seedTrustGateDemoData(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        try {
            String today = LocalDate.now().toString();
            String nowTs = LocalDateTime.now().withNano(0).toString();

            // 1. Update Rahul's account with registration number & verified status
            int gecJamui = findCollegeIdByName(conn, "Government Engineering College, Jamui");
            int bceBhagalpur = findCollegeIdByName(conn, "Bhagalpur College of Engineering");
            int mitMuzaffarpur = findCollegeIdByName(conn, "Muzaffarpur Institute of Technology");
            int rahulId = findUserIdByEmail(conn, "rahul@gecjamui.ac.in");
            if (rahulId > 0) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET registration_number = ?, verification_status = 'VERIFIED_STUDENT', is_active = 1 WHERE id = ?")) {
                    ps.setString(1, "22105126001");
                    ps.setInt(2, rahulId);
                    ps.executeUpdate();
                }
            }

            // 2. Official Student Roster (Demo BEU Roster)
            insertRoster(conn, gecJamui, "22105126001", "Rahul Kumar", "rahul@gecjamui.ac.in", "CSE", 2, "A", "9876543210", "ACTIVE", today);
            insertRoster(conn, gecJamui, "25155133021", "Rahul Kumar", "rahul.25155133021@gecjamui.ac.in", "CSE", 1, "A", "9876543212", "ACTIVE", today);
            insertRoster(conn, gecJamui, "22105126045", "Sneha Singh", "sneha.singh@gecjamui.ac.in", "CSE", 2, "A", "9876543211", "ACTIVE", today);
            insertRoster(conn, gecJamui, "22105126078", "Aman Kumar", "aman.kumar@gecjamui.ac.in", "ECE", 3, "B", "", "ACTIVE", today);
            insertRoster(conn, bceBhagalpur, "22101105012", "Ananya Kumari", "ananya@bcebhagalpur.ac.in", "CSE", 2, "A", "", "ACTIVE", today);
            insertRoster(conn, mitMuzaffarpur, "22103105019", "Vikash Raj", "vikash@mitmuzaffarpur.ac.in", "ECE", 3, "A", "", "ACTIVE", today);
            insertRoster(conn, gecJamui, "22105126099", "Inactive Test Student", "inactive@gecjamui.ac.in", "ME", 1, "A", "", "INACTIVE", today);

            // 3. Mentor Profiles (link existing mentors)
            int m1Id = findMentorIdByEmail(conn, "aditya.alumni@bcebhagalpur.ac.in");
            int u1Id = findUserIdByEmail(conn, "aditya.alumni@bcebhagalpur.ac.in");
            if (u1Id > 0) {
                insertMentorProfile(conn, u1Id, "Verified Alumni Mentor", "APPROVED", "CSE", "SDE-2 (Alumni)", "BCE Bhagalpur • Bengaluru",
                        "SDE-2 guiding Bihar students into Java Backend & GenAI internships",
                        "BCE Bhagalpur alumnus with 5+ years of backend & GenAI engineering experience. Helps students with DSA, Spring Boot projects, and interview prep.",
                        "Java,GenAI,DSA,Internship guidance,Resume", "Hinglish,English,Hindi",
                        "Mentored 15+ BEU students to paid internships; Speaker at BEU TechFest", "30,45,60", 299, true, 4.9, 1, 15);
            }

            int m2Id = findMentorIdByEmail(conn, "meenakshi@mitmuzaffarpur.ac.in");
            int u2Id = findUserIdByEmail(conn, "meenakshi@mitmuzaffarpur.ac.in");
            if (u2Id > 0) {
                insertMentorProfile(conn, u2Id, "Verified Faculty Mentor", "APPROVED", "CSE", "Assistant Professor", "MIT Muzaffarpur",
                        "Faculty advisor for AI/ML research papers & AICTE fellowships",
                        "Assistant Professor in CSE guiding undergraduate students on ML research, IEEE/Scopus papers, and government fellowships.",
                        "GenAI,Research,Higher studies,Internship guidance", "English,Hindi",
                        "Published 18+ research papers; DST SERB Project Investigator", "30,45", 0, false, 4.8, 0, 12);
            }

            int m3Id = findMentorIdByEmail(conn, "rishabh.senior@gecjamui.ac.in");
            int u3Id = findUserIdByEmail(conn, "rishabh.senior@gecjamui.ac.in");
            if (u3Id > 0) {
                insertMentorProfile(conn, u3Id, "Senior Student Mentor", "APPROVED", "CSE", "4th Year Senior • SIH Winner", "GEC Jamui",
                        "SIH Winner helping juniors win hackathons & build full-stack projects",
                        "Final year CSE student at GEC Jamui. Cracked full-stack internship and Smart India Hackathon.",
                        "Hackathon,DSA,React,Node.js", "Hinglish,Hindi,English",
                        "Smart India Hackathon Winner; GDSC Lead GEC Jamui", "30,45", 0, false, 4.7, 0, 8);
            }

            int m5Id = findMentorIdByEmail(conn, "shreya.alumni@ncenalanda.ac.in");
            int u5Id = findUserIdByEmail(conn, "shreya.alumni@ncenalanda.ac.in");
            if (u5Id > 0) {
                insertMentorProfile(conn, u5Id, "Verified Industry Mentor", "APPROVED", "Design", "Senior Product Designer", "NCE Nalanda • FinTech",
                        "Product Designer mentoring UI/UX, portfolio reviews & hackathon pitch decks",
                        "Helps engineering teams design clean interfaces and present winning hackathon demos.",
                        "UI/UX,Hackathon,Resume,Internship guidance", "Hinglish,English",
                        "Designed products for 2M+ users; Design4Bihar Judge", "30,45,60", 499, true, 4.9, 0, 10);
            }

            // 4. Pending Faculty Approval Request (for Admin Mentor Approvals demo)
            int pendingProfId = findUserIdByEmail(conn, "rajesh.mishra@gecjamui.ac.in");
            if (pendingProfId <= 0) {
                pendingProfId = insertUser(conn, "Prof. Rajesh Mishra", "rajesh.mishra@gecjamui.ac.in", sha256("demo123"), "MENTOR", gecJamui);
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET verification_status = 'PENDING_APPROVAL' WHERE id = ?")) {
                    ps.setInt(1, pendingProfId);
                    ps.executeUpdate();
                }
                insertMentorProfile(conn, pendingProfId, "Verified Faculty Mentor", "PENDING_APPROVAL", "ECE", "Assistant Professor", "GEC Jamui",
                        "Embedded Systems & VLSI Faculty Mentor",
                        "Teaching ECE core & IoT lab at GEC Jamui.",
                        "IoT,Embedded Systems,Higher studies", "Hindi,English",
                        "10 years teaching experience", "30,45", 0, false, 4.5, 0, 0);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mentor_approval_requests(user_id, mentor_type, college_email, employee_id, department, designation, proof_details, status, created_at) " +
                        "VALUES (?, 'Verified Faculty Mentor', 'rajesh.mishra@gecjamui.ac.in', 'EMP-GECJ-108', 'ECE', 'Assistant Professor', 'Official GEC Jamui faculty ID verified via college domain', 'PENDING_APPROVAL', ?)")) {
                    ps.setInt(1, pendingProfId);
                    ps.setString(2, nowTs);
                    ps.executeUpdate();
                }
            }

            // 5. Availability slots for next 7 days
            int slot1 = -1;
            if (m2Id > 0) {
                slot1 = insertSlot(conn, m2Id, LocalDate.now().minusDays(2).toString(), "16:00", "16:45", 45, "Online", "https://meet.jodaan.demo/faculty-ai", "GenAI & Research Guidance", 1, 0, "BOOKED", nowTs);
                insertSlot(conn, m2Id, LocalDate.now().plusDays(1).toString(), "17:00", "17:45", 45, "Online", "https://meet.jodaan.demo/faculty-ai", "AICTE Research & Fellowships", 1, 0, "AVAILABLE", nowTs);
                insertSlot(conn, m2Id, LocalDate.now().plusDays(3).toString(), "16:00", "16:45", 45, "Offline", "CSE Seminar Room, MIT Muzaffarpur", "Paper Writing Review", 1, 0, "AVAILABLE", nowTs);
            }
            if (m1Id > 0) {
                insertSlot(conn, m1Id, LocalDate.now().plusDays(1).toString(), "19:00", "19:45", 45, "Online", "https://meet.jodaan.demo/aditya-java", "Java Backend & Spring Boot Roadmap", 1, 299, "AVAILABLE", nowTs);
                insertSlot(conn, m1Id, LocalDate.now().plusDays(2).toString(), "20:00", "20:45", 45, "Online", "https://meet.jodaan.demo/aditya-dsa", "DSA Mock Interview + Resume", 1, 299, "AVAILABLE", nowTs);
            }
            if (m3Id > 0) {
                insertSlot(conn, m3Id, LocalDate.now().plusDays(1).toString(), "18:00", "18:30", 30, "Online", "https://meet.jodaan.demo/rishabh-sih", "Hackathon Team & Idea Pitch", 1, 0, "AVAILABLE", nowTs);
                insertSlot(conn, m3Id, LocalDate.now().plusDays(4).toString(), "18:30", "19:15", 45, "Hybrid", "GEC Jamui Innovation Lab / Meet", "React + Node.js Sprint", 1, 0, "AVAILABLE", nowTs);
            }
            if (m5Id > 0) {
                insertSlot(conn, m5Id, LocalDate.now().plusDays(2).toString(), "18:00", "18:45", 45, "Online", "https://meet.jodaan.demo/shreya-ui", "Portfolio & UI/UX Case Study Review", 1, 499, "AVAILABLE", nowTs);
            }

            // 6. Completed booking + Demo Review + Masked Payment Methods for Rahul
            if (rahulId > 0 && m2Id > 0 && slot1 > 0) {
                int completedBookingId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mentor_bookings(slot_id, mentor_id, student_id, student_goal, booking_status, price_inr, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Need roadmap for GenAI research paper and summer fellowship.', 'COMPLETED', 0, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, slot1);
                    ps.setInt(2, m2Id);
                    ps.setInt(3, rahulId);
                    ps.setString(4, nowTs);
                    ps.setString(5, nowTs);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        completedBookingId = rs.getInt(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO mentor_reviews(booking_id, mentor_id, student_id, rating, tags, review_text, is_anonymous, is_demo, is_hidden, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 5, 'Helpful guidance,Clear explanation', '[DEMO REVIEW] Very clear guidance on structuring my first GenAI literature review and fellowship SOP.', 0, 1, 0, ?, ?)")) {
                    ps.setInt(1, completedBookingId);
                    ps.setInt(2, m2Id);
                    ps.setInt(3, rahulId);
                    ps.setString(4, nowTs);
                    ps.setString(5, nowTs);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO payment_methods_masked(user_id, method_type, masked_label, provider_hint, is_default, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setInt(1, rahulId);
                    ps.setString(2, "UPI");
                    ps.setString(3, "rah***@okaxis");
                    ps.setString(4, "UPI App (Demo)");
                    ps.setInt(5, 1);
                    ps.setString(6, nowTs);
                    ps.executeUpdate();

                    ps.setInt(1, rahulId);
                    ps.setString(2, "CARD");
                    ps.setString(3, "Visa •••• 4242");
                    ps.setString(4, "Demo Debit Card");
                    ps.setInt(5, 0);
                    ps.setString(6, nowTs);
                    ps.executeUpdate();
                }
            }

            // 7. Initial Audit Log
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO audit_logs(actor_user_id, action, target_type, target_id, details, created_at) VALUES (?, 'SEED_TRUST_GATE', 'SYSTEM', 'INIT', 'Initialized demo roster, mentor profiles, slots, and masked payment methods', ?)")) {
                ps.setInt(1, rahulId > 0 ? rahulId : 1);
                ps.setString(2, nowTs);
                ps.executeUpdate();
            }

            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    private static int findCollegeIdByName(Connection conn, String name) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM colleges WHERE name = ? LIMIT 1")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 1;
            }
        }
    }

    private static int findUserIdByEmail(Connection conn, String email) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM users WHERE email = ? LIMIT 1")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    private static int findMentorIdByEmail(Connection conn, String email) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT m.id FROM mentors m JOIN users u ON m.user_id = u.id WHERE u.email = ? LIMIT 1")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    private static void insertRoster(Connection conn, int collegeId, String regNo, String name, String email,
                                     String branch, int year, String section, String mobile, String status, String createdAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO student_roster(college_id, registration_number, full_name, college_email, branch, year, section, mobile_optional, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, collegeId);
            ps.setString(2, regNo);
            ps.setString(3, name);
            ps.setString(4, email);
            ps.setString(5, branch);
            ps.setInt(6, year);
            ps.setString(7, section);
            ps.setString(8, mobile);
            ps.setString(9, status);
            ps.setString(10, createdAt);
            ps.executeUpdate();
        }
    }

    private static void insertMentorProfile(Connection conn, int userId, String type, String verifiedStatus, String dept,
                                            String designation, String companyOrCollege, String headline, String bio,
                                            String topics, String langs, String achievements, String durations,
                                            int priceInr, boolean allowPaid, double avgRating, int totalReviews, int completed) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO mentor_profiles(user_id, mentor_type, verified_status, department, designation, company_or_college, headline, bio, topics, languages, achievements, session_durations, price_inr, allow_paid, avg_rating, total_reviews, completed_sessions) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, userId);
            ps.setString(2, type);
            ps.setString(3, verifiedStatus);
            ps.setString(4, dept);
            ps.setString(5, designation);
            ps.setString(6, companyOrCollege);
            ps.setString(7, headline);
            ps.setString(8, bio);
            ps.setString(9, topics);
            ps.setString(10, langs);
            ps.setString(11, achievements);
            ps.setString(12, durations);
            ps.setInt(13, priceInr);
            ps.setInt(14, allowPaid ? 1 : 0);
            ps.setDouble(15, avgRating);
            ps.setInt(16, totalReviews);
            ps.setInt(17, completed);
            ps.executeUpdate();
        }
    }

    private static void ensureUpcomingMentorSlots(Connection conn) throws SQLException {
        String today = LocalDate.now().toString();
        String nowTs = LocalDateTime.now().toString();
        String mentorSql = """
                SELECT m.id, m.expertise,
                       COALESCE(mp.price_inr, 0) AS price_inr,
                       COALESCE(mp.topics, m.expertise) AS topics
                FROM mentors m
                LEFT JOIN mentor_profiles mp ON mp.user_id = m.user_id
                WHERE mp.verified_status IS NULL OR mp.verified_status = 'APPROVED'
                """;
        java.util.List<Object[]> mentorsToSeed = new java.util.ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(mentorSql)) {
            while (rs.next()) {
                int mentorId = rs.getInt("id");
                int price = rs.getInt("price_inr");
                String topics = rs.getString("topics");
                String expertise = rs.getString("expertise");
                try (PreparedStatement chk = conn.prepareStatement(
                        "SELECT COUNT(*) FROM mentor_availability_slots WHERE mentor_id = ? AND status = 'AVAILABLE' AND slot_date >= ?")) {
                    chk.setInt(1, mentorId);
                    chk.setString(2, today);
                    try (ResultSet crs = chk.executeQuery()) {
                        if (crs.next() && crs.getInt(1) == 0) {
                            mentorsToSeed.add(new Object[]{mentorId, price, topics != null && !topics.isBlank() ? topics : expertise});
                        }
                    }
                }
            }
        }
        for (Object[] row : mentorsToSeed) {
            int mentorId = (int) row[0];
            int price = (int) row[1];
            String topic = (String) row[2];
            if (topic != null && topic.contains(",")) {
                topic = topic.split(",")[0].trim() + " Guidance";
            } else if (topic == null || topic.isBlank()) {
                topic = "Career & Project Mentorship";
            }
            insertSlot(conn, mentorId, LocalDate.now().plusDays(1).toString(), "18:00", "18:45", 45,
                    "Online", "https://meet.jodaan.demo/session-" + mentorId, topic, 1, price, "AVAILABLE", nowTs);
            insertSlot(conn, mentorId, LocalDate.now().plusDays(2).toString(), "19:00", "19:45", 45,
                    "Online", "https://meet.jodaan.demo/session-" + mentorId, "Resume & Interview Prep", 1, price, "AVAILABLE", nowTs);
            insertSlot(conn, mentorId, LocalDate.now().plusDays(4).toString(), "17:00", "17:45", 45,
                    "Hybrid", "Campus Innovation Room / Online", topic + " (Q&A)", 1, price, "AVAILABLE", nowTs);
        }
    }

    private static int insertSlot(Connection conn, int mentorId, String date, String start, String end, int dur,
                                  String mode, String locOrLink, String topic, int maxStudents, int priceInr,
                                  String status, String createdAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO mentor_availability_slots(mentor_id, slot_date, start_time, end_time, duration_minutes, mode, location_or_link, topic, max_students, price_inr, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, mentorId);
            ps.setString(2, date);
            ps.setString(3, start);
            ps.setString(4, end);
            ps.setInt(5, dur);
            ps.setString(6, mode);
            ps.setString(7, locOrLink);
            ps.setString(8, topic);
            ps.setInt(9, maxStudents);
            ps.setInt(10, priceInr);
            ps.setString(11, status);
            ps.setString(12, createdAt);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void seedLiveEngineConfig(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO company_watchlist(company_name, ats_type, board_token, careers_url, categories, is_active) VALUES (?, ?, ?, ?, ?, 1)")) {
            ps.setString(1, "GitLab");
            ps.setString(2, "GREENHOUSE");
            ps.setString(3, "gitlab");
            ps.setString(4, "https://about.gitlab.com/jobs/");
            ps.setString(5, "Engineering, Backend, Internship, Remote");
            ps.executeUpdate();

            ps.setString(1, "Wikimedia Foundation");
            ps.setString(2, "GREENHOUSE");
            ps.setString(3, "wikimedia");
            ps.setString(4, "https://wikimediafoundation.org/about/jobs/");
            ps.setString(5, "Engineering, Data, AI/ML, Remote");
            ps.executeUpdate();
        }

        // Seed Rahul's rich Student Profile & Rishabh Anand's Dual-Role Senior Student Mentor flag
        int rahulId = findUserIdByEmail(conn, "rahul@gecjamui.ac.in");
        if (rahulId > 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE student_profiles SET headline = 'B.Tech CSE Student | Java Backend & GenAI Developer', " +
                    "admission_year = 2024, graduation_year = 2028, cgpa = 8.4, status_badge = 'Looking for Internship', " +
                    "preferred_roles = 'Backend, GenAI, Full-Stack', preferred_mode = 'Remote / Hybrid', " +
                    "github_url = 'https://github.com/rahul-gecjamui', linkedin_url = 'https://linkedin.com/in/rahul-kumar-beu' " +
                    "WHERE user_id = ?")) {
                ps.setInt(1, rahulId);
                ps.executeUpdate();
            }
        }
        int rishabhId = findUserIdByEmail(conn, "rishabh.senior@gecjamui.ac.in");
        if (rishabhId > 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE mentor_profiles SET is_dual_role = 1 WHERE user_id = ?")) {
                ps.setInt(1, rishabhId);
                ps.executeUpdate();
            }
        }
    }
}
