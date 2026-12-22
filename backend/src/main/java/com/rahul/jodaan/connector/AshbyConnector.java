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
 * Ashby Public Job Board API connector:
 * https://api.ashbyhq.com/posting-api/job-board/{slug}
 */
public class AshbyConnector implements OpportunitySourceConnector {

    private final String companyName;
    private final String boardSlug;

    public AshbyConnector(String companyName, String boardSlug) {
        this.companyName = companyName;
        this.boardSlug = boardSlug;
    }

    @Override public String sourceName() { return companyName + " (Ashby)"; }
    @Override public String accessMethod() { return "ATS_PUBLIC_BOARD"; }
    @Override public String rateLimitPolicy() { return "Configured public board; max 1 sync per 12 hours"; }
    @Override public String attributionText() { return "Company Careers via Ashby Public Job Board"; }
    @Override public boolean isConfigured() { return boardSlug != null && !boardSlug.isBlank(); }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        String url = "https://api.ashbyhq.com/posting-api/job-board/" + boardSlug.trim();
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
            String url = str(o, "jobUrl").isEmpty() ? str(o, "applyUrl") : str(o, "jobUrl");
            if (title.isEmpty() || url.isEmpty()) continue;

            String lower = title.toLowerCase(Locale.ROOT);
            if (!(lower.contains("intern") || lower.contains("engineer") || lower.contains("developer")
                    || lower.contains("software") || lower.contains("data") || lower.contains("ai") || lower.contains("junior"))) {
                continue;
            }

            String loc = str(o, "location");
            boolean remote = o.has("isRemote") && !o.get("isRemote").isJsonNull() && o.get("isRemote").getAsBoolean();

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id"));
            opp.setSourceName("Company Careers (" + companyName + ")");
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(companyName);
            opp.setType(lower.contains("intern") ? "Internship" : "Job");
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "descriptionPlain").isEmpty() ? str(o, "descriptionHtml") : str(o, "descriptionPlain")));
            opp.setHinglishSummary(companyName + " official careers listing: " + title + ".");
            opp.setLocation(loc.isEmpty() ? (remote ? "Remote" : "Global") : loc);
            opp.setRemote(remote);
            opp.setMode(remote ? "REMOTE" : "ONSITE");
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
