package com.rahul.jodaan.model;

/**
 * Represents a verified or unverified student achievement for the Proof Portfolio.
 */
public class Achievement {
    private int id;
    private int userId;
    private String userName;
    private String branch;
    private String title;
    private String type; // Hackathon, Project, Internship, Coding, Certificate, Workshop
    private String organization;
    private String achievementDate;
    private String proofUrl;
    private boolean verified;

    public Achievement() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getOrganization() { return organization; }
    public void setOrganization(String organization) { this.organization = organization; }

    public String getAchievementDate() { return achievementDate; }
    public void setAchievementDate(String achievementDate) { this.achievementDate = achievementDate; }

    public String getProofUrl() { return proofUrl; }
    public void setProofUrl(String proofUrl) { this.proofUrl = proofUrl; }

    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
}
