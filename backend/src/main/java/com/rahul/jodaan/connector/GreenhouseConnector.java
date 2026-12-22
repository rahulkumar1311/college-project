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
 * Greenhouse Public Job Board API connector:
 * https://boards-api.greenhouse.io/v1/boards/{boardToken}/jobs?content=true
 */
public class GreenhouseConnector implements OpportunitySourceConnector {

    private final String companyName;
    private final String boardToken;

    public GreenhouseConnector(String companyName, String boardToken) {
        this.companyName = companyName;
        this.boardToken = boardToken;
    }

    @Override public String sourceName() { return companyName + " (Greenhouse)"; }
    @Override public String accessMethod() { return "ATS_PUBLIC_BOARD"; }
    @Override public String rateLimitPolicy() { return "Configured public board; max 1 sync per 12 hours"; }
    @Override public String attributionText() { return "Company Careers via Greenhouse Public Board"; }
    @Override public boolean isConfigured() { return boardToken != null && !boardToken.isBlank(); }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        String url = "https://boards-api.greenhouse.io/v1/boards/" + boardToken.trim() + "/jobs?content=true";
        return parseRawPayload(HttpFetchUtil.get(url));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonObject root = JsonParser.parseString(rawPayload).getAsJsonObject();
        JsonArray jobs = root.has("jobs") ? root.getAsJsonArray("jobs") : new JsonArray();
        int count = 0;
        for (JsonElement el : jobs) {
            if (count >= 15) break;
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String url = str(o, "absolute_url");
            if (title.isEmpty() || url.isEmpty()) continue;

            String lower = title.toLowerCase(Locale.ROOT);
            if (!isStudentOrTechRelevant(lower)) continue;

            String loc = o.has("location") && o.get("location").isJsonObject()
                    ? str(o.getAsJsonObject("location"), "name") : "Remote / Global";

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName("Company Careers (" + companyName + ")");
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(companyName);
            opp.setType(lower.contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "content")));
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

    private boolean isStudentOrTechRelevant(String lower) {
        return lower.contains("intern") || lower.contains("fresher") || lower.contains("junior")
                || lower.contains("engineer") || lower.contains("developer") || lower.contains("software")
                || lower.contains("backend") || lower.contains("frontend") || lower.contains("data")
                || lower.contains("ai") || lower.contains("ml");
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
