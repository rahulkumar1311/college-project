package com.rahul.jodaan.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rahul.jodaan.model.Opportunity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Codeforces Public Contest API connector (https://codeforces.com/api/contest.list?gym=false).
 * Collects upcoming competitive programming contests as COMPETITION opportunities.
 */
public class CodeforcesContestConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://codeforces.com/api/contest.list?gym=false";

    @Override public String sourceName() { return "Codeforces"; }
    @Override public String accessMethod() { return "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 6 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via Codeforces Public API (codeforces.com)"; }
    @Override public boolean isConfigured() { return true; }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(ENDPOINT));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonObject root = JsonParser.parseString(rawPayload).getAsJsonObject();
        if (!"OK".equalsIgnoreCase(root.has("status") ? root.get("status").getAsString() : "")) {
            return list;
        }
        JsonArray result = root.getAsJsonArray("result");
        int count = 0;
        for (JsonElement el : result) {
            JsonObject c = el.getAsJsonObject();
            String phase = c.has("phase") ? c.get("phase").getAsString() : "";
            if (!"BEFORE".equalsIgnoreCase(phase)) continue;
            if (count >= 12) break;

            int id = c.get("id").getAsInt();
            String name = c.get("name").getAsString().trim();
            long startSec = c.has("startTimeSeconds") ? c.get("startTimeSeconds").getAsLong() : Instant.now().plusSeconds(86400 * 3L).getEpochSecond();
            int durSec = c.has("durationSeconds") ? c.get("durationSeconds").getAsInt() : 7200;
            LocalDate startDate = Instant.ofEpochSecond(startSec).atZone(ZoneId.of("Asia/Kolkata")).toLocalDate();

            String url = "https://codeforces.com/contest/" + id;
            Opportunity opp = new Opportunity();
            opp.setExternalId("cf-" + id);
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(name);
            opp.setOrganization("Codeforces");
            opp.setType("Competition");
            opp.setDescription("Upcoming rated competitive programming contest on Codeforces. Duration: "
                    + (durSec / 60) + " minutes. Skills: DSA, C++, Java, Python, Algorithms.");
            opp.setHinglishSummary("Upcoming Codeforces coding contest (" + (durSec / 60) + " min) — great for DSA & placement prep.");
            opp.setLocation("Online");
            opp.setRemote(true);
            opp.setMode("ONLINE");
            opp.setStartAt(startDate.toString());
            opp.setDeadline(startDate.toString());
            opp.setPostedAt(LocalDate.now().toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setRequiredSkills(List.of("DSA", "Java", "C++", "Python"));
            opp.setPrizeText("Global Rating & Ranking");
            opp.setStipendOrPrize("Rating & Certificates");
            opp.setLive(true);
            opp.setStatus("ACTIVE");
            list.add(opp);
            count++;
        }
        return list;
    }
}
