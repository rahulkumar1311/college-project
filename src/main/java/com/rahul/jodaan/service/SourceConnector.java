package com.rahul.jodaan.service;

import com.rahul.jodaan.model.OpportunitySource;

import java.util.List;

/**
 * Abstraction for permitted opportunity data connectors.
 * Supports local CSV/JSON imports, permitted public feeds, and optional API-key endpoints.
 */
public interface SourceConnector {
    String getConnectorType();
    boolean isAvailable(OpportunitySource source, SourceAuthConfig authConfig);
    String getStatusMessage(OpportunitySource source, SourceAuthConfig authConfig);
    List<String> getSupportedFormats();
}
