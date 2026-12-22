package com.rahul.jodaan.service;

import com.rahul.jodaan.model.OpportunitySource;

import java.util.List;

public class CsvSourceConnector implements SourceConnector {
    @Override
    public String getConnectorType() { return "CSV_IMPORT"; }

    @Override
    public boolean isAvailable(OpportunitySource source, SourceAuthConfig authConfig) {
        return true;
    }

    @Override
    public String getStatusMessage(OpportunitySource source, SourceAuthConfig authConfig) {
        return "Import only (CSV template supported)";
    }

    @Override
    public List<String> getSupportedFormats() { return List.of("csv"); }
}
