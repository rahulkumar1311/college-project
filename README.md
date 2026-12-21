# Jodaan — *"Sahi student. Sahi avsar. Sahi jod."*

**Jodaan** is a pure-Java desktop application (JavaFX + SQLite + Manual Naive Bayes ML) built for Bihar engineering college students to discover relevant opportunities, avoid internship scams, find mentors and hackathon teammates across colleges, share inter-college resources, and maintain verified achievement portfolios.

---

## 1. Problem Statement
Students in many Bihar engineering colleges (such as GEC Jamui, BCE Bhagalpur, GCE Gaya, MIT Muzaffarpur, GEC Vaishali, and NCE Nalanda) do not lack talent—they lack:
- Timely, filtered opportunity discovery with clear eligibility
- Experienced mentors and complementary hackathon teammates across campuses
- Access to shared labs, faculty sessions, and workshop seats
- Awareness against fake internships that demand registration fees or OTPs

## 2. Research Insight: Opportunity Ecosystem Gap
Rather than building another generic college ERP or attendance tracker, Jodaan models the **opportunity ecosystem** as a connected graph of **Students ↔ Skills ↔ Opportunities ↔ Mentors ↔ College Resources**. By surfacing explainable match scores and skill gaps, students know *why* an opportunity fits and *what* to learn next.

## 3. Solution & Core Modules
1. The **Dashboard** highlights open opportunities, match scores, deadlines and recommended mentors.
2. **Opportunities** lets students search by skill, title, organization or location, filter by eligibility and track saved listings and applications.
3. **Scam Shield**: Hybrid fraud risk analyzer combining **Indian scam heuristics** (₹1,570 enrolment fees, security deposits, OTP/bank requests, personal Gmail/Yahoo contacts, urgency pressure) with a **manual Java Multinomial Naive Bayes classifier**.
4. **Mentor & Team Graph**: Adjacency-list graph matching students with alumni/faculty mentors and complementary teammates (e.g., Java/React developer ↔ UI/Figma designer).
5. **Inter-College Resource Exchange**: Request faculty sessions, GPU labs, IoT kits, books, and seminar halls across colleges with a persistent Approve/Reject workflow.
6. **Proof Portfolio**: Track verified/unverified achievements and export Student Summaries or NAAC/NBA-style College Evidence Reports to `.txt`.
7. **Admin Gap Dashboard**: JavaFX `BarChart`, `PieChart`, and `LineChart` visualizations with data-driven Hinglish insights.
8. **Profile & Settings**: Edit branch, year, career goal, language, and `HAVE` / `NEED` / `OFFER` skills with instant recalculation and demo data reset.

## 4. Tech Stack
- **Language**: Java 25
- **UI**: JavaFX 25, FXML, JavaFX CSS, JavaFX Canvas & Charts
- **Build**: Maven
- **Database**: SQLite via `sqlite-jdbc` + `PreparedStatement`
- **Testing**: JUnit Jupiter

## 5. Java Concepts Used (Viva-Friendly)
- **OOP**: Encapsulation, clean MVC separation (`model`, `repository`, `service`, `controller`, `util`)
- **Collections**: `ArrayList`, `HashMap`, `HashSet` (skill intersection), `PriorityQueue` (nearest deadlines), `Comparator` (ranking)
- **Graph Structure**: Adjacency list (`Map<Integer, List<GraphEdge>>`) in `MentorMatchingService`
- **JDBC**: `PreparedStatement` for SQL-injection-safe queries and transactions
- **File I/O**: CSV parsing (`CsvReader`) and `.txt` portfolio export
- **JavaFX**: `AnimationTimer`, `Timeline`, `FadeTransition`, `BarChart`, `PieChart`, `LineChart`

## 6. Database Schema
15 normalized SQLite tables in `data/jodaan.db` (auto-created and seeded on first launch). See [docs/ER_DIAGRAM.md](docs/ER_DIAGRAM.md) for the full Mermaid ER diagram.

## 7. Matching Algorithm Explanation
Each opportunity score (0–100) is transparently computed as:
- **Skill Match (40%)**: `HashSet` intersection of student `HAVE` skills vs. required skills
- **Branch & Year Eligibility (25%)**: Exact check against `eligible_branches` and `min_year..max_year`
- **Goal Relevance (20%)**: Keyword alignment between student career goal and opportunity domain
- **Deadline Urgency (10%)**: Higher priority for upcoming deadlines within 7 days
- **Language / Location Preference (5%)**: Remote or accessible Bihar location

## 8. Naive Bayes Classifier Explanation
Implemented manually in `NaiveBayesClassifier.java` without any external ML library:
1. **Text Preprocessing (`TextPreprocessor`)**: Lowercasing, URL normalization, punctuation removal, tokenization, and English/Hinglish stop-word removal.
2. **Training**: Counts word frequencies per class (`REAL` vs `FAKE`) on an 80/20 seeded split (`seed = 42`).
3. **Laplace Smoothing**: `(count(word, class) + 1) / (totalWords(class) + |V|)` prevents zero probabilities for unseen words.
4. **Log Probabilities**: Sums `Math.log(...)` and applies log-sum-exp normalization to prevent floating-point underflow.

## 9. How to Run
```bash
mvn clean javafx:run
```
Run the service and database tests with Maven.
```bash
mvn test
```
To include the JavaFX checks, use a desktop session. The tests use a temporary database. The preview flag saves 1024 × 620 and 1280 × 800 screenshots and dashboard row previews at widths of 1024, 1280 and 1920 pixels under `target/ui-check/`.
```bash
mvn test "-Dtest=*Tests,DesktopUiIT" "-Djodaan.preview=true"
```
Build the JAR with Maven.
```bash
mvn clean package
```

## 10. 2-Minute Demo Flow
1. Choose **Student demo** to sign in as Rahul from GEC Jamui. To explore the mentor tools instead, choose **Mentor demo** to open Er. Aditya Narayan’s profile and manage sessions. Both buttons are available in simulated OTP mode.
2. On the **Dashboard**, browse the featured listings and save one that interests you. The ring around **Pause** shows when the next listing will appear. Hover over the banner to pause it temporarily, or use the arrow buttons to change listings.
3. Press **Ctrl+K** to search **Opportunities**. Filter by saved status and open **Details** to see why the listing matches. **Mark as applied** only updates your local tracker. Submit actual applications through the provider.
4. Choose **More → Scam Shield** and compare **Try ₹1,570 scam demo** with **Try low-risk demo**.
5. Open **Mentors** to filter by goal, language or price, then view a mentor’s availability.
6. Visit **Resources** to request a resource or **Portfolio** to review achievements.

Mentors sign in to their profile and session tools. Only administrators can open **Admin insights** and manage opportunity sources.

Select **Profile and settings → Settings → Reduce motion** to turn off the opening animation, photo movement, animated switches, tab transitions and automatic slides for the current session. You can still browse featured listings manually.

## 11. Screenshots
Watch the [sign-in and dashboard animation preview](docs/screenshots/JodaanMotion.png) in a browser that supports animated PNG. The sign-in form is ready to use while the photo appears.

The dashboard pairs each curated demo opportunity with a [topic-specific photograph](docs/OPPORTUNITY_PHOTOS.md) stored locally. Each row shows as many cards as the window can fit. Use the arrows for more listings or **View all** to browse the category.

[Sign-in](docs/screenshots/Login1280.png) · [Dashboard](docs/screenshots/Dashboard1280.png) · [Opportunity rows](docs/screenshots/DashboardRows1280.png) · [Opportunities](docs/screenshots/Opportunities1280.png) · [Mentors](docs/screenshots/Mentors1280.png) · [Scam Shield](docs/screenshots/ScamShield1280.png)

## 12. Future Scope & Limitations
- **Limitations**: Uses local SQLite demo data (`[DEMO]` / `[SCAM DEMO]`); Scam Shield is an advisory tool and not 100% accurate; Naive Bayes metrics depend on the dataset size (bundled demo CSV vs. optional `data/fake_job_postings.csv`).
- **Future Scope**: College email OTP verification, REST API backend sync, and larger Indian scam corpus.

## 13. 20 Viva Questions & Short Answers
1. **What is Jodaan?** An intelligent opportunity, mentor, and resource-matching desktop app for Bihar college students.
2. **Why JavaFX instead of Swing?** JavaFX supports FXML, CSS styling, modern charts, and smooth `Canvas`/`AnimationTimer` graphics.
3. **Which architecture did you follow?** Clean MVC: FXML Views, Controllers (UI), Services (logic), Repositories (SQLite JDBC).
4. **How do you prevent SQL injection?** Every query with parameters uses `PreparedStatement` with `?` placeholders.
5. **Why SQLite?** Lightweight, zero-server embedded relational database ideal for desktop apps.
6. **How does `OpportunityMatchingService` score opportunities?** Weighted formula: 40% skills, 25% branch/year eligibility, 20% goal, 10% deadline, 5% location.
7. **Why use `HashSet` for skill matching?** `HashSet.contains()` gives $O(1)$ average lookup time.
8. **Why use `PriorityQueue` for deadlines?** It orders opportunities by nearest deadline efficiently in $O(\log n)$ per insertion/poll.
9. **What is Naive Bayes?** A probabilistic classifier based on Bayes' theorem assuming conditional independence of words.
10. **Why use log probabilities in Naive Bayes?** Multiplying many small probabilities causes floating-point underflow; summing logs avoids it.
11. **What is Laplace smoothing?** Adding `1` to each word count so unseen words never produce a `0` probability.
12. **What is the difference between Precision and Recall?** Precision = accuracy of positive (FAKE) predictions; Recall = fraction of actual FAKEs caught.
13. **How does Scam Shield combine ML and rules?** It runs Indian fraud rules (fees, OTP, Gmail, urgency) alongside the Naive Bayes fake probability, capped at 0–100.
14. **How does the Mentor & Team Graph work?** It uses an adjacency list (`Map<Integer, List<GraphEdge>>`) linking students to mentors and complementary peers.
15. **What is complementary teammate matching?** Matching what Student A `NEED`s (e.g., UI Design) with what Student B `OFFER`s, and vice versa.
16. **How is state persisted across restarts?** All applications, scam checks, requests, skills, and achievements are stored in `data/jodaan.db`.
17. **How does navigation adapt to a smaller window?** JavaFX property bindings move the Hackathons and Internships shortcuts into the More menu when space is limited.
18. **How is NAAC/NBA evidence generated?** `PortfolioService` aggregates verified records, hackathons, internships, and branch-wise counts into a `.txt` report.
19. **What happens when you click Reset Demo Data?** `DatabaseManager.resetDemoData()` clears all 15 tables and re-inserts the fresh seed data.
20. **Can Scam Shield guarantee 100% fraud detection?** No, it is an educational advisory tool; students must always verify via official college/company portals.
Jodaan/
│
├── website/                                    ← FRONTEND (Web — Deployed on Vercel)
│   ├── index.html                              ← Responsive landing page + Scam Shield demo
│   └── assets/                                 ← Screenshots + Jodaan-Project-Summary.pdf
│
├── src/main/resources/com/rahul/jodaan/        ← FRONTEND ASSETS (JavaFX Desktop)
│   ├── view/                                   ← 11 FXML UI screens (Login, Dashboard, Profile...)
│   ├── css/                                    ← 4 stylesheets (jodaan, dashboard, login, opportunities)
│   ├── images/                                 ← 32 local PNG posters, hero banners & logo tiles
│   └── data/                                   ← beu_colleges.txt + ML training CSV files
│
├── src/main/java/com/rahul/jodaan/
│   ├── MainApp.java                            ← App entry point (starts DB + loads Login UI)
│   │
│   ├── controller/                             ← FRONTEND ↔ BACKEND BRIDGE (11 controllers)
│   │   └── Handles button clicks, navigation, and updates UI from services
│   │
│   ├── service/                                ← BACKEND CORE (34 services)
│   │   └── Auth, Trust Gate, AvsarRank ML, Scam Shield, Mentor Booking,
│   │       Eligibility Extractor, Live Sync, Image Cache, Portfolio, Analytics
│   │
│   ├── connector/                              ← BACKEND EXTERNAL FEEDS (14 connectors)
│   │   └── Remotive, Arbeitnow, RemoteOK, Jobicy, WWR RSS, Codeforces,
│   │       Greenhouse, Lever, Ashby, Adzuna, Kaggle, Custom Feeds
│   │
│   ├── model/                                  ← SHARED DATA OBJECTS (31 models)
│   │   └── User, StudentProfile, Mentor, Opportunity, ScamResult, Booking, etc.
│   │
│   ├── util/                                   ← BACKEND & UI HELPERS (17 files)
│   │   └── AnimationUtil, PasswordHasher, DateFormatter, CsvReader, Modals
│   │
│   └── repository/                             ← DATABASE LAYER (10 DAOs)
│       └── DatabaseManager + PreparedStatement queries for all 41 SQLite tables
│
├── data/                                       ← DATABASE STORAGE (Local, gitignored)
│   └── jodaan.db                               ← Embedded SQLite database
│
├── config/                                     ← API KEY TEMPLATES (.example files)
├── src/test/                                   ← TESTS (71 JUnit 5 tests across 9 files)
├── docs/                                       ← ER diagram, photo notes & screenshots
└── pom.xml                                     ← Maven build & dependency config