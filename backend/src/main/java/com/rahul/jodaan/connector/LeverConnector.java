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
 * Lever Public Postings API connector:
 * https://api.lever.co/v0/postings/{companySlug}?mode=json
 */
public class LeverConnector implements OpportunitySourceConnector {

    private final String companyName;
    private final String companySlug;

    public LeverConnector(String companyName, String companySlug) {
        this.companyName = companyName;
        this.companySlug = companySlug;
    }

    @Override public String sourceName() { return companyName + " (Lever)"; }
    @Override public String accessMethod() { return "ATS_PUBLIC_BOARD"; }
    @Override public String rateLimitPolicy() { return "Configured public board; max 1 sync per 12 hours"; }
    @Override public String attributionText() { return "Company Careers via Lever Public Postings"; }
    @Override public boolean isConfigured() { return companySlug != null && !companySlug.isBlank(); }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        String url = "https://api.lever.co/v0/postings/" + companySlug.trim() + "?mode=json";
        return parseRawPayload(HttpFetchUtil.get(url));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonArray arr = JsonParser.parseString(rawPayload).getAsJsonArray();
        int count = 0;
        for (JsonElement el : arr) {
            if (count >= 15) break;
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "text");
            String url = str(o, "hostedUrl");
            if (title.isEmpty() || url.isEmpty()) continue;

            String lower = title.toLowerCase(Locale.ROOT);
            if (!(lower.contains("intern") || lower.contains("engineer") || lower.contains("developer")
                    || lower.contains("software") || lower.contains("data") || lower.contains("ai") || lower.contains("junior"))) {
                continue;
            }

            String loc = o.has("categories") && o.get("categories").isJsonObject()
                    ? str(o.getAsJsonObject("categories"), "location") : "Remote / Global";

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName("Company Careers (" + companyName + ")");
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(companyName);
            opp.setType(lower.contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "descriptionPlain").isEmpty() ? str(o, "description") : str(o, "descriptionPlain")));
            opp.setHinglishSummary(companyName + " official careers listing: " + title + ".");
            opp.setLocation(loc.isEmpty() ? "Remote" : loc);
            opp.setRemote(loc.toLowerCase(Locale.ROOT).contains("remote"));
            opp.setMode(opp.isRemote() ? "REMOTE" : "ONSITE");
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(25).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setStipendOrPrize("Official Company Careers");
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
