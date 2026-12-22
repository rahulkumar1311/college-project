package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a mentor (senior, alumni, or faculty expert) in the Jodaan graph.
 */
public class Mentor {
    private int id;
    private int userId;
    private String name;
    private String email;
    private String collegeName;
    private String branch;
    private String language;
    private String expertise;
    private int experienceYears;
    private int availableSlots;
    private double rating;
    private List<String> skills = new ArrayList<>();
    private String mentorType = "Verified Mentor";
    private String verifiedStatus = "APPROVED";
    private String department;
    private String designation;
    private String companyOrCollege;
    private String headline;
    private String bio;
    private String topics;
    private String achievements;
    private String sessionDurations = "30,45,60";
    private int priceInr;
    private boolean allowPaid;
    private int totalReviews;
    private int completedSessions;
    private String photoPath;
    private String coverTheme = "AMBER";
    private String statusBadge = "Available for Mentorship";
    private String linkedinUrl;
    private String scholarUrl;
    private String portfolioUrl;
    private String education;
    private String prepInstructions;
    private String branchesMentored = "CSE, IT, ECE";
    private String levelsMentored = "1st, 2nd, 3rd, 4th Year";
    private boolean dualRole;

    public Mentor() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }

    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getExpertise() { return expertise; }
    public void setExpertise(String expertise) { this.expertise = expertise; }

    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }

    public int getAvailableSlots() { return availableSlots; }
    public void setAvailableSlots(int availableSlots) { this.availableSlots = availableSlots; }

    public double getRating() { return rating; }
    public void setRating(double rating) { this.rating = rating; }

    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }

    public String getMentorType() { return mentorType; }
    public void setMentorType(String mentorType) { this.mentorType = mentorType; }

    public String getVerifiedStatus() { return verifiedStatus; }
    public void setVerifiedStatus(String verifiedStatus) { this.verifiedStatus = verifiedStatus; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }

    public String getCompanyOrCollege() { return companyOrCollege; }
    public void setCompanyOrCollege(String companyOrCollege) { this.companyOrCollege = companyOrCollege; }

    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getTopics() { return topics; }
    public void setTopics(String topics) { this.topics = topics; }

    public String getAchievements() { return achievements; }
    public void setAchievements(String achievements) { this.achievements = achievements; }

    public String getSessionDurations() { return sessionDurations; }
    public void setSessionDurations(String sessionDurations) { this.sessionDurations = sessionDurations; }

    public int getPriceInr() { return priceInr; }
    public void setPriceInr(int priceInr) { this.priceInr = priceInr; }

    public boolean isAllowPaid() { return allowPaid; }
    public void setAllowPaid(boolean allowPaid) { this.allowPaid = allowPaid; }

    public int getTotalReviews() { return totalReviews; }
    public void setTotalReviews(int totalReviews) { this.totalReviews = totalReviews; }

    public int getCompletedSessions() { return completedSessions; }
    public void setCompletedSessions(int completedSessions) { this.completedSessions = completedSessions; }

    public String getPriceDisplay() {
        return priceInr <= 0 ? "Free" : ("₹" + priceInr + " / 45 min");
    }

    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }

    public String getCoverTheme() { return coverTheme; }
    public void setCoverTheme(String coverTheme) { this.coverTheme = coverTheme; }

    public String getStatusBadge() { return statusBadge; }
    public void setStatusBadge(String statusBadge) { this.statusBadge = statusBadge; }

    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }

    public String getScholarUrl() { return scholarUrl; }
    public void setScholarUrl(String scholarUrl) { this.scholarUrl = scholarUrl; }

    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }

    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }

    public String getPrepInstructions() { return prepInstructions; }
    public void setPrepInstructions(String prepInstructions) { this.prepInstructions = prepInstructions; }

    public String getBranchesMentored() { return branchesMentored; }
    public void setBranchesMentored(String branchesMentored) { this.branchesMentored = branchesMentored; }

    public String getLevelsMentored() { return levelsMentored; }
    public void setLevelsMentored(String levelsMentored) { this.levelsMentored = levelsMentored; }

    public boolean isDualRole() { return dualRole; }
    public void setDualRole(boolean dualRole) { this.dualRole = dualRole; }
}
