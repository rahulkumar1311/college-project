package com.rahul.jodaan.connector;

import com.rahul.jodaan.model.Opportunity;

import java.util.List;

/**
 * Contract for permitted live opportunity source connectors
 * (public APIs, RSS feeds, company ATS boards, and API-key endpoints).
 */
public interface OpportunitySourceConnector {
    String sourceName();
    String accessMethod(); // PUBLIC_API, RSS_FEED, API_KEY, ATS_PUBLIC_BOARD
    String rateLimitPolicy();
    String attributionText();
    boolean isConfigured();
    List<Opportunity> fetchOpportunities() throws Exception;
    List<Opportunity> parseRawPayload(String rawPayload) throws Exception;
}
