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
 * RemoteOK Public API connector (https://remoteok.com/api).
 * Credits RemoteOK and links back to original listing URL.
 */
public class RemoteOkConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://remoteok.com/api";

    @Override public String sourceName() { return "RemoteOK"; }
    @Override public String accessMethod() { return "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 12 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via RemoteOK (remoteok.com) — Remote Tech Jobs"; }
    @Override public boolean isConfigured() { return true; }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(ENDPOINT));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonArray arr = JsonParser.parseString(rawPayload).getAsJsonArray();
        int count = 0;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("position") || !o.has("company")) continue; // skip legal notice element[0]
            if (count >= 20) break;

            String title = str(o, "position");
            String org = str(o, "company");
            String url = str(o, "url");
            if (title.isEmpty() || org.isEmpty() || url.isEmpty()) continue;
            if (!url.startsWith("http")) url = "https://remoteok.com" + url;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(org);
            opp.setType(title.toLowerCase(Locale.ROOT).contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "description")));
            opp.setHinglishSummary(org + " is hiring for " + title + " (RemoteOK).");
            opp.setLocation(str(o, "location").isEmpty() ? "Remote" : str(o, "location"));
            opp.setRemote(true);
            opp.setMode("REMOTE");
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(21).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setStipendOrPrize("Remote Tech Role");
            String logo = str(o, "company_logo");
            if (logo.startsWith("http")) {
                opp.setLogoImageUrl(logo);
                opp.setImageAttribution(attributionText());
            }
            opp.setLive(true);
            opp.setStatus("ACTIVE");
            list.add(opp);
            count++;
        }
        return list;
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
