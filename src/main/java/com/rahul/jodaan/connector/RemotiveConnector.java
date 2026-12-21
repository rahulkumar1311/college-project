package com.rahul.jodaan.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.util.HtmlSanitizer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Remotive Public Remote Jobs API connector (https://remotive.com/api/remote-jobs).
 * Respects attribution and link-back rules; caches results in SQLite.
 */
public class RemotiveConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://remotive.com/api/remote-jobs?category=software-dev&limit=20";

    @Override public String sourceName() { return "Remotive"; }
    @Override public String accessMethod() { return "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 6 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via Remotive (remotive.com) — Remote Tech Jobs API"; }
    @Override public boolean isConfigured() { return true; }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(ENDPOINT));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonObject root = JsonParser.parseString(rawPayload).getAsJsonObject();
        JsonArray jobs = root.has("jobs") ? root.getAsJsonArray("jobs") : new JsonArray();
        for (JsonElement el : jobs) {
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String org = str(o, "company_name");
            String url = str(o, "url");
            if (title.isEmpty() || org.isEmpty() || url.isEmpty()) continue;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(org);
            String lower = title.toLowerCase(Locale.ROOT);
            opp.setType(lower.contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "description")));
            opp.setHinglishSummary(org + " is hiring for " + title + " (Remote). Apply on Remotive.");
            opp.setLocation(str(o, "candidate_required_location").isEmpty() ? "Remote" : str(o, "candidate_required_location"));
            opp.setRemote(true);
            opp.setMode("REMOTE");
            opp.setSalaryText(str(o, "salary"));
            opp.setStipendOrPrize(opp.getSalaryText().isEmpty() ? "Remote Tech Role" : opp.getSalaryText());
            opp.setPostedAt(safeDate(str(o, "publication_date"), LocalDate.now().toString()));
            opp.setDeadline(LocalDate.now().plusDays(21).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setEmploymentType(str(o, "job_type"));
            String logo = str(o, "company_logo");
            if (logo.startsWith("http")) {
                opp.setLogoImageUrl(logo);
                opp.setImageAttribution(attributionText());
            }
            opp.setLive(true);
            opp.setStatus("ACTIVE");
            list.add(opp);
        }
        return list;
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }

    private String safeDate(String iso, String fallback) {
        return iso.length() >= 10 ? iso.substring(0, 10) : fallback;
    }
}
