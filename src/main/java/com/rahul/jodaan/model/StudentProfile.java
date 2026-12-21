package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Academic and career profile for a student user.
 */
public class StudentProfile {
    private int userId;
    private String branch;
    private int year;
    private String goal;
    private String language;
    private String district;
    private String bio;

    // Convenience fields loaded from joins
    private String userName;
    private String collegeName;
    private int collegeId;
    private List<String> haveSkills = new ArrayList<>();
    private List<String> needSkills = new ArrayList<>();
    private List<String> offerSkills = new ArrayList<>();
    private String headline;
    private int admissionYear = 2024;
    private int graduationYear = 2028;
    private Double cgpa;
    private Double percentage10;
    private Double percentage12;
    private String statusBadge = "Looking for Internship";
    private String preferredRoles = "Backend, AI/ML, Full-Stack";
    private String preferredMode = "Remote / Hybrid";
    private String githubUrl;
    private String linkedinUrl;
    private String portfolioUrl;
    private String leetcodeUrl;
    private String resumePath;
    private String resumeUpdatedAt;
    private String photoPath;
    private String coverTheme = "CRIMSON";
    private String privacyVisibility = "PUBLIC";
    private boolean shareCgpa;
    private boolean showMobile;

    public StudentProfile() {}

    public StudentProfile(int userId, String branch, int year, String goal, String language, String district, String bio) {
        this.userId = userId;
        this.branch = branch;
        this.year = year;
        this.goal = goal;
        this.language = language;
        this.district = district;
        this.bio = bio;
    }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }

    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }

    public String getGoal() { return goal; }
    public void setGoal(String goal) { this.goal = goal; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }

    public int getCollegeId() { return collegeId; }
    public void setCollegeId(int collegeId) { this.collegeId = collegeId; }

    public List<String> getHaveSkills() { return haveSkills; }
    public void setHaveSkills(List<String> haveSkills) { this.haveSkills = haveSkills; }

    public List<String> getNeedSkills() { return needSkills; }
    public void setNeedSkills(List<String> needSkills) { this.needSkills = needSkills; }

    public List<String> getOfferSkills() { return offerSkills; }
    public void setOfferSkills(List<String> offerSkills) { this.offerSkills = offerSkills; }

    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }

    public int getAdmissionYear() { return admissionYear; }
    public void setAdmissionYear(int admissionYear) { this.admissionYear = admissionYear; }

    public int getGraduationYear() { return graduationYear; }
    public void setGraduationYear(int graduationYear) { this.graduationYear = graduationYear; }

    public Double getCgpa() { return cgpa; }
    public void setCgpa(Double cgpa) { this.cgpa = cgpa; }

    public Double getPercentage10() { return percentage10; }
    public void setPercentage10(Double percentage10) { this.percentage10 = percentage10; }

    public Double getPercentage12() { return percentage12; }
    public void setPercentage12(Double percentage12) { this.percentage12 = percentage12; }

    public String getStatusBadge() { return statusBadge; }
    public void setStatusBadge(String statusBadge) { this.statusBadge = statusBadge; }

    public String getPreferredRoles() { return preferredRoles; }
    public void setPreferredRoles(String preferredRoles) { this.preferredRoles = preferredRoles; }

    public String getPreferredMode() { return preferredMode; }
    public void setPreferredMode(String preferredMode) { this.preferredMode = preferredMode; }

    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }

    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }

    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }

    public String getLeetcodeUrl() { return leetcodeUrl; }
    public void setLeetcodeUrl(String leetcodeUrl) { this.leetcodeUrl = leetcodeUrl; }

    public String getResumePath() { return resumePath; }
    public void setResumePath(String resumePath) { this.resumePath = resumePath; }

    public String getResumeUpdatedAt() { return resumeUpdatedAt; }
    public void setResumeUpdatedAt(String resumeUpdatedAt) { this.resumeUpdatedAt = resumeUpdatedAt; }

    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }

    public String getCoverTheme() { return coverTheme; }
    public void setCoverTheme(String coverTheme) { this.coverTheme = coverTheme; }

    public String getPrivacyVisibility() { return privacyVisibility; }
    public void setPrivacyVisibility(String privacyVisibility) { this.privacyVisibility = privacyVisibility; }

    public boolean isShareCgpa() { return shareCgpa; }
    public void setShareCgpa(boolean shareCgpa) { this.shareCgpa = shareCgpa; }

    public boolean isShowMobile() { return showMobile; }
    public void setShowMobile(boolean showMobile) { this.showMobile = showMobile; }
}
