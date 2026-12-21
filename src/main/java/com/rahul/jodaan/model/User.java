package com.rahul.jodaan.model;

/**
 * Represents a user account (Student, Mentor, or Admin) in Jodaan.
 */
public class User {
    private int id;
    private String name;
    private String email;
    private String passwordHash;
    private String role; // STUDENT, MENTOR, ADMIN, GUEST
    private int collegeId;
    private String collegeName;
    private String registrationNumber;
    private String verificationStatus = "VERIFIED_STUDENT"; // VERIFIED_STUDENT, PENDING_APPROVAL, VERIFIED_MENTOR, SUSPENDED, DEACTIVATED, GUEST
    private boolean active = true;
    private String passwordSalt;

    public User() {}

    public User(int id, String name, String email, String passwordHash, String role, int collegeId) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.collegeId = collegeId;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public int getCollegeId() { return collegeId; }
    public void setCollegeId(int collegeId) { this.collegeId = collegeId; }

    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }

    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public String getPasswordSalt() { return passwordSalt; }
    public void setPasswordSalt(String passwordSalt) { this.passwordSalt = passwordSalt; }

    public boolean isGuest() { return "GUEST".equalsIgnoreCase(role) || "GUEST".equalsIgnoreCase(verificationStatus); }

    public boolean isVerifiedStudent() {
        return active && ("VERIFIED_STUDENT".equalsIgnoreCase(verificationStatus) || "SENIOR_MENTOR".equalsIgnoreCase(verificationStatus));
    }

    public String getInitials() {
        if (name == null || name.isBlank()) return "JD";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }
}
