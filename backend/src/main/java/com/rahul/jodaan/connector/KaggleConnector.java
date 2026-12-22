package com.rahul.jodaan.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.service.SourceAuthConfig;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Kaggle Competitions API connector (disabled until KAGGLE_USERNAME & KAGGLE_KEY are configured).
 */
public class KaggleConnector implements OpportunitySourceConnector {

    private final SourceAuthConfig authConfig;

    public KaggleConnector(SourceAuthConfig authConfig) {
        this.authConfig = authConfig;
    }

    @Override public String sourceName() { return "Kaggle Competitions"; }
    @Override public String accessMethod() { return "API_KEY"; }
    @Override public String rateLimitPolicy() { return "API-key gated; max 1 sync per 12 hours"; }
    @Override public String attributionText() { return "via Kaggle Competitions API (kaggle.com)"; }

    @Override
    public boolean isConfigured() {
        return authConfig != null && authConfig.hasKey("KAGGLE_USERNAME") && authConfig.hasKey("KAGGLE_KEY");
    }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        if (!isConfigured()) {
            throw new IllegalStateException("Kaggle API credentials not configured (KAGGLE_USERNAME / KAGGLE_KEY).");
        }
        String creds = authConfig.getKey("KAGGLE_USERNAME") + ":" + authConfig.getKey("KAGGLE_KEY");
        String authHeader = "Basic " + Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://www.kaggle.com/api/v1/competitions/list?sortBy=latestDeadline"))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", authHeader)
                .GET().build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Kaggle API HTTP " + resp.statusCode());
        }
        return parseRawPayload(resp.body());
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) {
        List<Opportunity> list = new ArrayList<>();
        JsonArray arr = JsonParser.parseString(rawPayload).getAsJsonArray();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String url = str(o, "url");
            if (title.isEmpty() || url.isEmpty()) continue;

            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "ref"));
            opp.setSourceName(sourceName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(str(o, "organizationName").isEmpty() ? "Kaggle" : str(o, "organizationName"));
            opp.setType("Competition");
            opp.setDescription(str(o, "description"));
            opp.setHinglishSummary("Kaggle ML/Data Science competition: " + title);
            opp.setLocation("Online");
            opp.setRemote(true);
            opp.setMode("ONLINE");
            String dl = str(o, "deadline");
            opp.setDeadline(dl.length() >= 10 ? dl.substring(0, 10) : LocalDate.now().plusDays(30).toString());
            opp.setPostedAt(LocalDate.now().toString());
            opp.setPrizeText(str(o, "reward"));
            opp.setStipendOrPrize(str(o, "reward").isEmpty() ? "Kaggle Medals / Prizes" : str(o, "reward"));
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setRequiredSkills(List.of("Python", "Machine Learning", "GenAI"));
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
