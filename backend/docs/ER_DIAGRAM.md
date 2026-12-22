# Jodaan — Entity Relationship Diagram

```mermaid
erDiagram
    COLLEGES ||--o{ USERS : hosts
    COLLEGES ||--o{ RESOURCES : owns
    USERS ||--o| STUDENT_PROFILES : has
    USERS ||--o| MENTORS : registers_as
    USERS ||--o{ USER_SKILLS : possesses
    SKILLS ||--o{ USER_SKILLS : mapped_in
    USERS ||--o{ OPPORTUNITIES : creates
    OPPORTUNITIES ||--o{ OPPORTUNITY_SKILLS : requires
    SKILLS ||--o{ OPPORTUNITY_SKILLS : required_by
    USERS ||--o{ APPLICATIONS : submits
    OPPORTUNITIES ||--o{ APPLICATIONS : receives
    USERS ||--o{ MATCH_REQUESTS : sends_or_receives
    RESOURCES ||--o{ RESOURCE_REQUESTS : requested_via
    USERS ||--o{ RESOURCE_REQUESTS : requests
    USERS ||--o{ ACHIEVEMENTS : earns
    USERS ||--o{ SCAM_CHECKS : runs
    USERS ||--o{ NOTIFICATIONS : receives

    COLLEGES {
        int id PK
        string name
        string district
        string type
    }
    USERS {
        int id PK
        string name
        string email UK
        string password_hash
        string role
        int college_id FK
    }
    STUDENT_PROFILES {
        int user_id PK,FK
        string branch
        int year
        string goal
        string language
        string district
        string bio
    }
    SKILLS {
        int id PK
        string name UK
        string category
    }
    USER_SKILLS {
        int user_id PK,FK
        int skill_id PK,FK
        string skill_type PK
        string proficiency
    }
    OPPORTUNITIES {
        int id PK
        string title
        string organization
        string type
        string eligible_branches
        int min_year
        int max_year
        string deadline
        real fee_amount
        int created_by FK
    }
    OPPORTUNITY_SKILLS {
        int opportunity_id PK,FK
        int skill_id PK,FK
        string importance
    }
    APPLICATIONS {
        int id PK
        int user_id FK
        int opportunity_id FK
        string status
        string applied_at
    }
    MENTORS {
        int id PK
        int user_id FK
        string expertise
        int experience_years
        int available_slots
        real rating
    }
    MATCH_REQUESTS {
        int id PK
        int sender_id FK
        int receiver_id FK
        string purpose
        string status
        string created_at
    }
    RESOURCES {
        int id PK
        int college_id FK
        string title
        string category
        int quantity
        string status
    }
    RESOURCE_REQUESTS {
        int id PK
        int resource_id FK
        int requester_id FK
        string purpose
        string requested_date
        string status
    }
    ACHIEVEMENTS {
        int id PK
        int user_id FK
        string title
        string type
        string organization
        int verified
    }
    LEARNING_PLANS {
        int id PK
        int user_id FK
        string skill_name
        string start_date
        string target_date
        string status
        int related_opportunities_count
        string created_at
        string updated_at
    }
    LEARNING_MILESTONES {
        int id PK
        int plan_id FK
        string title
        string due_date
        int completed
        int sort_order
    }
    USERS ||--o{ LEARNING_PLANS : owns
    LEARNING_PLANS ||--o{ LEARNING_MILESTONES : tracks
    SCAM_CHECKS {
        int id PK
        int user_id FK
        string input_text
        int risk_score
        string risk_level
    }
    NOTIFICATIONS {
        int id PK
        int user_id FK
        string title
        string message
        int is_read
    }
```
