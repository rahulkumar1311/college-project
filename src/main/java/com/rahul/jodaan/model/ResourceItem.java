package com.rahul.jodaan.model;

/**
 * Represents a shareable inter-college resource (lab, faculty session, books, hall, etc.).
 */
public class ResourceItem {
    private int id;
    private int collegeId;
    private String collegeName;
    private String title;
    private String category;
    private String description;
    private int quantity;
    private String availableFrom;
    private String availableTo;
    private String status;

    public ResourceItem() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCollegeId() { return collegeId; }
    public void setCollegeId(int collegeId) { this.collegeId = collegeId; }

    public String getCollegeName() { return collegeName; }
    public void setCollegeName(String collegeName) { this.collegeName = collegeName; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getAvailableFrom() { return availableFrom; }
    public void setAvailableFrom(String availableFrom) { this.availableFrom = availableFrom; }

    public String getAvailableTo() { return availableTo; }
    public void setAvailableTo(String availableTo) { this.availableTo = availableTo; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
