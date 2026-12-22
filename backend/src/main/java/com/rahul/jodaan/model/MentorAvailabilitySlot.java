package com.rahul.jodaan.model;

public class MentorAvailabilitySlot {
    private int id;
    private int mentorId;
    private String slotDate; // yyyy-MM-dd (Asia/Kolkata)
    private String startTime; // HH:mm
    private String endTime; // HH:mm
    private int durationMinutes;
    private String mode; // Online, Offline, Hybrid
    private String locationOrLink;
    private String topic;
    private int maxStudents = 1;
    private int priceInr;
    private boolean recurringWeekly;
    private boolean blocked;
    private String status; // AVAILABLE, HELD, BOOKED
    private String heldUntil;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getMentorId() { return mentorId; }
    public void setMentorId(int mentorId) { this.mentorId = mentorId; }
    public String getSlotDate() { return slotDate; }
    public void setSlotDate(String slotDate) { this.slotDate = slotDate; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getLocationOrLink() { return locationOrLink; }
    public void setLocationOrLink(String locationOrLink) { this.locationOrLink = locationOrLink; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public int getMaxStudents() { return maxStudents; }
    public void setMaxStudents(int maxStudents) { this.maxStudents = maxStudents; }
    public int getPriceInr() { return priceInr; }
    public void setPriceInr(int priceInr) { this.priceInr = priceInr; }
    public boolean isRecurringWeekly() { return recurringWeekly; }
    public void setRecurringWeekly(boolean recurringWeekly) { this.recurringWeekly = recurringWeekly; }
    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getHeldUntil() { return heldUntil; }
    public void setHeldUntil(String heldUntil) { this.heldUntil = heldUntil; }

    public String getDisplayTime() {
        return startTime + " - " + endTime + " IST (" + durationMinutes + " min)";
    }

    public String getPriceDisplay() {
        return priceInr <= 0 ? "Free" : ("₹" + priceInr);
    }
}
