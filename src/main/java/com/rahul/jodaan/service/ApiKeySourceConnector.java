package com.rahul.jodaan.service;

import com.rahul.jodaan.model.OpportunitySource;

import java.util.List;

/**
 * Placeholder connector for permitted APIs requiring an API key.
 * Activates only when both the API key and permitted endpoint are configured;
 * otherwise safely reports "API key not configured" and falls back to CSV/JSON import.
 */
public class ApiKeySourceConnector implements SourceConnector {
    @Override
    public String getConnectorType() { return "API_KEY"; }

    @Override
    public boolean isAvailable(OpportunitySource source, SourceAuthConfig authConfig) {
        if (source == null || authConfig == null) return false;
        return "Connected".equals(authConfig.getConnectionStatus(source.getName(), "API_KEY"));
    }

    @Override
    public String getStatusMessage(OpportunitySource source, SourceAuthConfig authConfig) {
        if (isAvailable(source, authConfig)) {
            return "Connected (Permitted API key configured)";
        }
        return "API key not configured — use CSV/JSON import or demo snapshot";
    }

    @Override
    public List<String> getSupportedFormats() { return List.of("json", "csv"); }
}
