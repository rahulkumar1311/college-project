package com.rahul.jodaan.model;

public class CompanyWatchlistItem {
    private int id;
    private String companyName;
    private String atsType; // GREENHOUSE, LEVER, ASHBY
    private String boardToken;
    private String careersUrl;
    private String categories;
    private String lastSyncedAt;
    private boolean active = true;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getAtsType() { return atsType; }
    public void setAtsType(String atsType) { this.atsType = atsType; }
    public String getBoardToken() { return boardToken; }
    public void setBoardToken(String boardToken) { this.boardToken = boardToken; }
    public String getCareersUrl() { return careersUrl; }
    public void setCareersUrl(String careersUrl) { this.careersUrl = careersUrl; }
    public String getCategories() { return categories; }
    public void setCategories(String categories) { this.categories = categories; }
    public String getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(String lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
