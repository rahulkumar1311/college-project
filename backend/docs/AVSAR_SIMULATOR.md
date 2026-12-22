# Avsar Simulator — Feature & Viva Guide

**"Learn one skill, unlock new opportunities."**

## 1. Feature Overview
The **Avsar Simulator** is an interactive, offline-ready career simulation engine inside the Jodaan JavaFX desktop application. It answers:

> *"If I learn a particular skill by a chosen date, how many additional eligible and trusted opportunities could match my skill profile?"*

Key capabilities:
- **Single & Multiple Skill Simulation** (up to 5 hypothetical skills without altering the student's real `HAVE` skills).
- **Best Next Skill** (top 5 recommendations with newly matched counts, partial improvements, earliest deadline, mentor count, and college resource count).
- **Best Two-Skill Combination** (identifies skill pairs that unlock opportunities neither skill covers alone).
- **Target Date Simulation** (`DatePicker` + `7 / 15 / 30 / 60 Days` quick filters; excludes deadlines earlier than the target date from both sides and flags unknown deadlines separately).
- **Visual Analytics** (JavaFX horizontal `BarChart`, Before vs After `BarChart`, `Canvas` coverage progress ring, combination comparison, and deadline distribution chart).
- **Persistent Learning Plans** (saved to SQLite with milestones, completion %, pause/resume, delete confirmation, and optional profile-update prompt upon completion).

## 2. Architecture
- **Models (`model/`):** `SimulationResult`, `SkillRecommendation`, `SkillCombination`, `LearningPlan`, `LearningMilestone`
- **Repository (`repository/`):** `LearningPlanRepository` (PreparedStatements, foreign keys, transactions, strict `user_id` ownership)
- **Services (`service/`):** `AvsarSimulatorService`, `SkillRecommendationService`, `LearningPlanService`
- **Controller & UI:** `AvsarSimulatorController`, `AvsarSimulator.fxml`, `avsar-simulator.css`
- **Dashboard Shortcut:** `"Discover Your Next Skill"` banner with active learning plan status.

## 3. Database Changes (Additive & Idempotent)
Two tables were added in `DatabaseManager.createTables(...)` (and included in `resetDemoData()`):
- `learning_plans` (`id`, `user_id` FK, `skill_name`, `start_date`, `target_date`, `status`, `related_opportunities_count`, `notes`, `created_at`, `updated_at`) — indexed on `(user_id, status)`.
- `learning_milestones` (`id`, `plan_id` FK ON DELETE CASCADE, `title`, `due_date`, `completed`, `sort_order`) — indexed on `(plan_id, sort_order)`.

## 4. Algorithm & Complexity
For each deduplicated, eligible, trusted, deadline-feasible opportunity:
```text
MissingSkills   = RequiredSkills - CurrentSkills
FutureSkills    = CurrentSkills UNION SimulatedSkills
RemainingSkills = RequiredSkills - FutureSkills
```
An opportunity is **newly skill-matched** if and only if `MissingSkills` is non-empty, `RemainingSkills` is empty, mandatory eligibility (branch & year) is satisfied, trust checks pass (not blocked / not high scam risk), and the deadline is compatible with the target date.

For two-skill pairs `(A, B)`, precomputed `MissingExactlyOne` and `MissingExactlyTwo` buckets yield:
```text
PairGain(A, B) = SingleGain(A) + SingleGain(B) + OpportunitiesMissingExactlyBoth(A, B)
```
- **Time Complexity:** `O(N · r + K log K + C² log C)` where `N` = eligible opportunities, `r` = average required skills per opportunity, `K` = unique missing skills, and `C ≤ 12` candidate skills for pair ranking.
- **Space Complexity:** `O(N + K)`.

## 5. Two-Minute Demo Flow
1. Log in as a student and click **Open Simulator** on the Dashboard *"Discover Your Next Skill"* banner (or **More → Avsar Simulator**).
2. Point out the read-only **Current Skills** vs **Hypothetical Skills** chips.
3. Click **Simulate Skill** on the top recommended skill (e.g., SQL) — show KPI cards, charts, and newly matched opportunities updating asynchronously.
4. Click **Simulate Both** on the top two-skill combination — highlight the combination-only benefit.
5. Change the target date filter (`7 Days` / `60 Days`) to demonstrate excluded vs. unknown deadlines.
6. Click **Create Learning Plan**, toggle a milestone complete, pause/resume, and restart to show SQLite persistence.

## 6. Ten Viva Questions & Answers
1. **Why use `HashSet` for skill comparison?** `HashSet` provides `O(1)` average-time membership checks and makes set differences (`Required - Current`, `Required - Future`) concise and exact.
2. **How do you prevent double counting a pair of skills?** By partitioning missing opportunities into `MissingExactlyOne` and `MissingExactlyTwo`, `PairGain(A, B)` counts each opportunity in exactly one term.
3. **Why use `PriorityQueue`?** It retrieves the earliest upcoming deadline for each recommended skill in `O(1)` peek time without sorting the entire list every time.
4. **Does the simulator modify the student's real profile?** Never. It creates an in-memory copy of `StudentProfile` solely for projected scoring.
5. **How are stale UI results prevented when a user clicks quickly?** Each run increments an `AtomicLong` sequence number; a background `Task` discards its result if a newer request has started.
6. **What happens to opportunities with unknown deadlines?** They are flagged separately in `unknownDeadlineOpportunities` rather than silently dropped or assumed eligible.
7. **How does Scam Shield integrate?** Opportunities with upfront fees, `[SCAM DEMO]` labels, or `HIGH` Scam Shield risk are marked untrusted and excluded from positive match gains.
8. **How is student data isolation enforced for learning plans?** Every query and mutation in `LearningPlanRepository` filters by the authenticated `user_id`.
9. **Does completing a learning plan automatically add a verified achievement?** No. It only asks the student if they want to add the skill to their profile's `HAVE` skills.
10. **What is the difference between a newly matched and a partial improvement opportunity?** Newly matched means remaining missing skills dropped to zero; partial means at least one skill was covered, but other required skills still remain.
