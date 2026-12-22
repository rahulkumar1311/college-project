package com.rahul.jodaan.connector;

import com.rahul.jodaan.model.Opportunity;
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
import java.util.Locale;

/**
 * We Work Remotely public RSS feed connector (https://weworkremotely.com/remote-jobs.rss).
 */
public class WeWorkRemotelyRssConnector implements OpportunitySourceConnector {

    private static final String ENDPOINT = "https://weworkremotely.com/remote-jobs.rss";

    @Override public String sourceName() { return "We Work Remotely"; }
    @Override public String accessMethod() { return "RSS_FEED"; }
    @Override public String rateLimitPolicy() { return "Max 1 sync per 12 hours (cached in SQLite)"; }
    @Override public String attributionText() { return "via We Work Remotely RSS (weworkremotely.com)"; }
    @Override public boolean isConfigured() { return true; }

    @Override
    public List<Opportunity> fetchOpportunities() throws Exception {
        return parseRawPayload(HttpFetchUtil.get(ENDPOINT));
    }

    @Override
    public List<Opportunity> parseRawPayload(String rawPayload) throws Exception {
        List<Opportunity> list = new ArrayList<>();
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document doc = dbf.newDocumentBuilder()
                .parse(new ByteArrayInputStream(rawPayload.getBytes(StandardCharsets.UTF_8)));

        NodeList items = doc.getElementsByTagName("item");
        int limit = Math.min(20, items.getLength());
        for (int i = 0; i < limit; i++) {
            Element item = (Element) items.item(i);
            String rawTitle = tag(item, "title");
            String link = tag(item, "link");
            String guid = tag(item, "guid");
            String desc = HtmlSanitizer.toPlainText(tag(item, "description"));
            if (rawTitle.isEmpty() || link.isEmpty()) continue;

            String org = "Remote Team";
            String title = rawTitle;
            if (rawTitle.contains(":")) {
                String[] parts = rawTitle.split(":", 2);
                org = parts[0].trim();
                title = parts[1].trim();
            }

            Opportunity opp = new Opportunity();
            opp.setExternalId(guid.isEmpty() ? link : guid);
            opp.setSourceName(sourceName());
            opp.setSourceUrl(link);
            opp.setApplyUrl(link);
            opp.setTitle(title);
            opp.setOrganization(org);
            opp.setType(title.toLowerCase(Locale.ROOT).contains("intern") ? "Internship" : "Job");
            opp.setDescription(desc);
            opp.setHinglishSummary(org + " posted " + title + " on We Work Remotely.");
            opp.setLocation("Remote");
            opp.setRemote(true);
            opp.setMode("REMOTE");
            opp.setPostedAt(LocalDate.now().toString());
            opp.setDeadline(LocalDate.now().plusDays(21).toString());
            opp.setEligibleBranches("ALL");
            opp.setMinYear(1);
            opp.setMaxYear(4);
            opp.setStipendOrPrize("Remote Role");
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
}
