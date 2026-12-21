package com.rahul.jodaan.service;

import com.rahul.jodaan.model.OpportunitySource;

import java.util.List;

public class PublicFeedSourceConnector implements SourceConnector {
    @Override
    public String getConnectorType() { return "PUBLIC_FEED"; }

    @Override
    public boolean isAvailable(OpportunitySource source, SourceAuthConfig authConfig) {
        return source != null && source.getOfficialUrl() != null && !source.getOfficialUrl().isBlank();
    }

    @Override
    public String getStatusMessage(OpportunitySource source, SourceAuthConfig authConfig) {
        return isAvailable(source, authConfig) ? "Connected (Public feed / CSV fallback)" : "Link only";
    }

    @Override
    public List<String> getSupportedFormats() { return List.of("rss", "json", "csv"); }
}
