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
 * Jobicy Public Remote Jobs API v2 connector (https://jobicy.com/api/v2/remote-jobs).
 */
public class JobicyConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://jobicy.com/api/v2/remote-jobs?count=20&industry=engineering";

    @Override public String sourceName() { return "Jobicy"; }
    @Override public String accessMethod() { return "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 6 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via Jobicy (jobicy.com) — Remote Jobs API"; }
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
            String title = HtmlSanitizer.toPlainText(str(o, "jobTitle"));
            String org = HtmlSanitizer.toPlainText(str(o, "companyName"));
            String url = str(o, "url");
            if (title.isEmpty() || org.isEmpty() || url.isEmpty()) continue;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(org);
            opp.setType(title.toLowerCase(Locale.ROOT).contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "jobDescription")));
            opp.setHinglishSummary(org + " posted " + title + " on Jobicy.");
            opp.setLocation(str(o, "jobGeo").isEmpty() ? "Remote" : str(o, "jobGeo"));
            opp.setRemote(true);
            opp.setMode("REMOTE");
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(20).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setStipendOrPrize("Remote Role");
            String logo = str(o, "companyLogo");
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
}
