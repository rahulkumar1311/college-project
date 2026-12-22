package com.rahul.jodaan.model;

public class SourceSyncRun {
    private int id;
    private String sourceName;
    private String startedAt;
    private String finishedAt;
    private int fetchedCount;
    private int insertedCount;
    private int updatedCount;
    private int duplicateCount;
    private int expiredCount;
    private String status; // SUCCESS, FAILED, SKIPPED_FRESH
    private String errorMessage;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getStartedAt() { return startedAt; }
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }
    public String getFinishedAt() { return finishedAt; }
    public void setFinishedAt(String finishedAt) { this.finishedAt = finishedAt; }
    public int getFetchedCount() { return fetchedCount; }
    public void setFetchedCount(int fetchedCount) { this.fetchedCount = fetchedCount; }
    public int getInsertedCount() { return insertedCount; }
    public void setInsertedCount(int insertedCount) { this.insertedCount = insertedCount; }
    public int getUpdatedCount() { return updatedCount; }
    public void setUpdatedCount(int updatedCount) { this.updatedCount = updatedCount; }
    public int getDuplicateCount() { return duplicateCount; }
    public void setDuplicateCount(int duplicateCount) { this.duplicateCount = duplicateCount; }
    public int getExpiredCount() { return expiredCount; }
    public void setExpiredCount(int expiredCount) { this.expiredCount = expiredCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
