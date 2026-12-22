package com.rahul.jodaan.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.service.SourceAuthConfig;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adzuna India Jobs API connector (disabled until ADZUNA_APP_ID & ADZUNA_APP_KEY are configured).
 */
public class AdzunaConnector implements OpportunitySourceConnector {

    private final SourceAuthConfig authConfig;

    public AdzunaConnector(SourceAuthConfig authConfig) {
        this.authConfig = authConfig;
    }

    @Override public String sourceName() { return "Adzuna India"; }
    @Override public String accessMethod() { return "API_KEY"; }
    @Override public String rateLimitPolicy() { return "API-key gated; max 1 sync per 12 hours"; }
    @Override public String attributionText() { return "Jobs by Adzuna (adzuna.in)"; }

    @Override
    public boolean isConfigured() {
        return authConfig != null && authConfig.hasKey("ADZUNA_APP_ID") && authConfig.hasKey("ADZUNA_APP_KEY");
    }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        if (!isConfigured()) {
            throw new IllegalStateException("Adzuna API keys not configured (ADZUNA_APP_ID / ADZUNA_APP_KEY).");
        }
        String appId = URLEncoder.encode(authConfig.getKey("ADZUNA_APP_ID"), StandardCharsets.UTF_8);
        String appKey = URLEncoder.encode(authConfig.getKey("ADZUNA_APP_KEY"), StandardCharsets.UTF_8);
        String url = "https://api.adzuna.com/v1/api/jobs/in/search/1?app_id=" + appId + "&app_key=" + appKey
                + "&results_per_page=20&what=software%20intern%20fresher&content-type=application/json";
        return parseRawPayload(HttpFetchUtil.get(url));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonObject root = JsonParser.parseString(rawPayload).getAsJsonObject();
        JsonArray results = root.has("results") ? root.getAsJsonArray("results") : new JsonArray();
        for (JsonElement el : results) {
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String url = str(o, "redirect_url");
            String org = o.has("company") && o.get("company").isJsonObject()
                    ? str(o.getAsJsonObject("company"), "display_name") : "Hiring Company";
            String loc = o.has("location") && o.get("location").isJsonObject()
                    ? str(o.getAsJsonObject("location"), "display_name") : "India";
            if (title.isEmpty() || url.isEmpty()) continue;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(org.isEmpty() ? "India Tech Employer" : org);
            opp.setType(title.toLowerCase(Locale.ROOT).contains("intern") ? "Internship" : "Job");
            opp.setDescription(str(o, "description"));
            opp.setHinglishSummary(org + " posted " + title + " in " + loc + " (via Adzuna).");
            opp.setLocation(loc);
            opp.setRemote(loc.toLowerCase(Locale.ROOT).contains("remote"));
            opp.setMode(opp.isRemote() ? "REMOTE" : "ONSITE");
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(21).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setLive(true);
            opp.setStatus("ACTIVE");
            list.add(opp);
        }
        return list;
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
