package com.rahul.jodaan.model;

public class MentorReview {
    private int id;
    private int bookingId;
    private int mentorId;
    private int studentId;
    private String studentDisplayName;
    private String branchYearLabel;
    private int rating;
    private String tags;
    private String reviewText;
    private boolean anonymous;
    private boolean demo;
    private boolean hidden;
    private String mentorReply;
    private String createdAt;
    private String updatedAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getBookingId() { return bookingId; }
    public void setBookingId(int bookingId) { this.bookingId = bookingId; }
    public int getMentorId() { return mentorId; }
    public void setMentorId(int mentorId) { this.mentorId = mentorId; }
    public int getStudentId() { return studentId; }
    public void setStudentId(int studentId) { this.studentId = studentId; }
    public String getStudentDisplayName() { return studentDisplayName; }
    public void setStudentDisplayName(String studentDisplayName) { this.studentDisplayName = studentDisplayName; }
    public String getBranchYearLabel() { return branchYearLabel; }
    public void setBranchYearLabel(String branchYearLabel) { this.branchYearLabel = branchYearLabel; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getReviewText() { return reviewText; }
    public void setReviewText(String reviewText) { this.reviewText = reviewText; }
    public boolean isAnonymous() { return anonymous; }
    public void setAnonymous(boolean anonymous) { this.anonymous = anonymous; }
    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }
    public String getMentorReply() { return mentorReply; }
    public void setMentorReply(String mentorReply) { this.mentorReply = mentorReply; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
