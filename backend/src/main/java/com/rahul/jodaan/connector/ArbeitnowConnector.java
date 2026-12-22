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
 * Arbeitnow Public Job Board API connector (https://www.arbeitnow.com/api/job-board-api).
 */
public class ArbeitnowConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://www.arbeitnow.com/api/job-board-api";

    @Override public String sourceName() { return "Arbeitnow"; }
    @Override public String accessMethod() { return "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 6 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via Arbeitnow (arbeitnow.com) — Public Job Board API"; }
    @Override public boolean isConfigured() { return true; }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(ENDPOINT));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonObject root = JsonParser.parseString(rawPayload).getAsJsonObject();
        JsonArray data = root.has("data") ? root.getAsJsonArray("data") : new JsonArray();
        int limit = 0;
        for (JsonElement el : data) {
            if (limit >= 25) break;
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String org = str(o, "company_name");
            String url = str(o, "url");
            if (title.isEmpty() || org.isEmpty() || url.isEmpty()) continue;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "slug"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(org);
            String lower = title.toLowerCase(Locale.ROOT);
            opp.setType(lower.contains("intern") || lower.contains("working student") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "description")));
            opp.setHinglishSummary(org + " posted " + title + " on Arbeitnow.");
            boolean remote = o.has("remote") && !o.get("remote").isJsonNull() && o.get("remote").getAsBoolean();
            opp.setRemote(remote);
            opp.setMode(remote ? "REMOTE" : "ONSITE");
            String loc = str(o, "location");
            opp.setLocation(loc.isEmpty() ? (remote ? "Remote" : "Europe / Global") : loc);
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(25).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setStipendOrPrize(remote ? "Remote Opportunity" : "Tech Role");
            opp.setLive(true);
            opp.setStatus("ACTIVE");
            list.add(opp);
            limit++;
        }
        return list;
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
