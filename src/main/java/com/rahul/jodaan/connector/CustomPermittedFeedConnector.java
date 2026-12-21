package com.rahul.jodaan.connector;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.PermittedFeed;
import com.rahul.jodaan.util.HtmlSanitizer;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Fetches an Admin-approved custom RSS or JSON feed (only after rights confirmation).
 */
public class CustomPermittedFeedConnector implements OpportunitySourceConnector {

    private final PermittedFeed feed;

    public CustomPermittedFeedConnector(PermittedFeed feed) {
        this.feed = feed;
    }

    @Override public String sourceName() { return feed.getFeedName(); }
    @Override public String accessMethod() { return "RSS".equalsIgnoreCase(feed.getFeedFormat()) ? "RSS_FEED" : "PUBLIC_API"; }
    @Override public String rateLimitPolicy() { return "Every " + feed.getRefreshHours() + " hours (admin-configured)"; }
    @Override public String attributionText() { return feed.getAttribution(); }
    @Override public boolean isConfigured() { return feed.isActive() && feed.getFeedUrl() != null && feed.getFeedUrl().startsWith("http"); }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(feed.getFeedUrl()));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) throws Exception {
        if ("RSS".equalsIgnoreCase(feed.getFeedFormat())) {
            return parseRss(rawPayload);
        }
        return parseJson(rawPayload);
    }

    private List<Opportunity> parseRss(String xml) throws Exception {
        List<Opportunity> list = new ArrayList<>();
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        NodeList items = doc.getElementsByTagName("item");
        for (int i = 0; i < Math.min(20, items.getLength()); i++) {
            Element item = (Element) items.item(i);
            String title = tag(item, "title");
            String link = tag(item, "link");
            if (title.isEmpty() || link.isEmpty()) continue;
            Opportunity opp = new Opportunity();
            opp.setExternalId(tag(item, "guid").isEmpty() ? link : tag(item, "guid"));
            opp.setSourceName(feed.getFeedName());
            opp.setSourceUrl(link);
            opp.setApplyUrl(link);
            opp.setTitle(title);
            opp.setOrganization(feed.getOwnerName() != null && !feed.getOwnerName().isBlank() ? feed.getOwnerName() : feed.getFeedName());
            opp.setType("Job");
            opp.setDescription(HtmlSanitizer.toPlainText(tag(item, "description")));
            opp.setHinglishSummary(title + " (" + feed.getAttribution() + ")");
            opp.setLocation("Online / Check Source");
            opp.setMode("UNKNOWN");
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

    private List<Opportunity> parseJson(String json) {
        List<Opportunity> list = new ArrayList<>();
        JsonElement root = JsonParser.parseString(json);
        JsonArray arr = root.isJsonArray() ? root.getAsJsonArray()
                : (root.getAsJsonObject().has("items") ? root.getAsJsonObject().getAsJsonArray("items") : new JsonArray());
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String title = str(o, "title");
            String url = str(o, "url").isEmpty() ? str(o, "source_url") : str(o, "url");
            if (title.isEmpty() || url.isEmpty()) continue;
            Opportunity opp = new Opportunity();
            opp.setExternalId(str(o, "id").isEmpty() ? url : str(o, "id"));
            opp.setSourceName(feed.getFeedName());
            opp.setSourceUrl(url);
            opp.setApplyUrl(url);
            opp.setTitle(title);
            opp.setOrganization(str(o, "organization").isEmpty() ? feed.getFeedName() : str(o, "organization"));
            opp.setType(str(o, "type").isEmpty() ? "Job" : str(o, "type"));
            opp.setDescription(HtmlSanitizer.toPlainText(str(o, "description")));
            opp.setHinglishSummary(title + " (" + feed.getAttribution() + ")");
            opp.setLocation(str(o, "location").isEmpty() ? "Online" : str(o, "location"));
            opp.setMode("UNKNOWN");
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

    private String tag(Element el, String name) {
        NodeList nl = el.getElementsByTagName(name);
        return (nl.getLength() > 0 && nl.item(0) != null) ? nl.item(0).getTextContent().trim() : "";
    }

    private String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString().trim() : "";
    }
}
