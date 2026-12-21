package com.rahul.jodaan.model;

public class StudentRosterEntry {
    private int id;
    private int collegeId;
    private String collegeName;
    private String registrationNumber;
    private String fullName;
    private String collegeEmail;
    private String branch;
    private int year;
    private String section;
    private String mobileOptional;
    private String status; // ACTIVE, INACTIVE
    private String createdAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getCollegeId() { return collegeId; }
    public void setCollegeId(int collegeId) { this.collegeId = collegeId; }
    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }
    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getCollegeEmail() { return collegeEmail; }
    public void setCollegeEmail(String collegeEmail) { this.collegeEmail = collegeEmail; }
    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public String getMobileOptional() { return mobileOptional; }
    public void setMobileOptional(String mobileOptional) { this.mobileOptional = mobileOptional; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
