package com.rahul.jodaan.model;

/**
 * Represents a trusted opportunity source platform (e.g., Unstop, Devfolio, AICTE).
 */
public class OpportunitySource {
    private int id;
    private String name;
    private String category; // Hackathons & Competitions, Internships, Jobs & Fresher Roles, Scholarships & Govt
    private String bestFor;
    private String officialUrl;
    private String accessMethod; // Public feed/API, CSV import, JSON import, Manual entry, Link only
    private String trustLevel;   // High, Medium, Verify carefully
    private String typicalTypes;
    private String lastImportedAt;
    private int importedCount;
    private String notes;

    public OpportunitySource() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getBestFor() { return bestFor; }
    public void setBestFor(String bestFor) { this.bestFor = bestFor; }

    public String getOfficialUrl() { return officialUrl; }
    public void setOfficialUrl(String officialUrl) { this.officialUrl = officialUrl; }

    public String getAccessMethod() { return accessMethod; }
    public void setAccessMethod(String accessMethod) { this.accessMethod = accessMethod; }

    public String getTrustLevel() { return trustLevel; }
    public void setTrustLevel(String trustLevel) { this.trustLevel = trustLevel; }

    public String getTypicalTypes() { return typicalTypes; }
    public void setTypicalTypes(String typicalTypes) { this.typicalTypes = typicalTypes; }

    public String getLastImportedAt() { return lastImportedAt; }
    public void setLastImportedAt(String lastImportedAt) { this.lastImportedAt = lastImportedAt; }

    public int getImportedCount() { return importedCount; }
    public void setImportedCount(int importedCount) { this.importedCount = importedCount; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    @Override
    public String toString() {
        return name + " (" + trustLevel + ")";
    }
}
