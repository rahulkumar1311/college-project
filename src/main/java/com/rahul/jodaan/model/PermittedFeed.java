package com.rahul.jodaan.model;

public class PermittedFeed {
    private int id;
    private String feedName;
    private String feedUrl;
    private String feedFormat; // RSS, JSON
    private String ownerName;
    private String permissionNote;
    private String attribution;
    private int refreshHours = 12;
    private String lastSyncedAt;
    private boolean active = true;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getFeedName() { return feedName; }
    public void setFeedName(String feedName) { this.feedName = feedName; }
    public String getFeedUrl() { return feedUrl; }
    public void setFeedUrl(String feedUrl) { this.feedUrl = feedUrl; }
    public String getFeedFormat() { return feedFormat; }
    public void setFeedFormat(String feedFormat) { this.feedFormat = feedFormat; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getPermissionNote() { return permissionNote; }
    public void setPermissionNote(String permissionNote) { this.permissionNote = permissionNote; }
    public String getAttribution() { return attribution; }
    public void setAttribution(String attribution) { this.attribution = attribution; }
    public int getRefreshHours() { return refreshHours; }
    public void setRefreshHours(int refreshHours) { this.refreshHours = refreshHours; }
    public String getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(String lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
